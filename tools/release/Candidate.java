import org.w3c.dom.Element;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.StandardOpenOption.CREATE_NEW;

/** Source-file tool shared by the unsigned CI build and local signing. */
final class Candidate {

    private static final String GROUP = "cz.auderis.para";
    private static final List<String> MODULES = List.of("para-core", "para-test", "para-spring",
            "para-enum-processor", "para-gradle-plugins", "para-gradle-pki");
    private static final Map<String, String> MARKERS = Map.of(
            "integration-tests", "para-gradle-plugins", "pki", "para-gradle-pki", "pki-fixtures", "para-gradle-pki");
    private static final int LIMIT = 64 * 1024 * 1024;
    private static final String MANIFEST = "candidate.sha256";

    private final String version;
    private final String commit;
    private final Map<String, byte[]> payloads = new TreeMap<>();

    private Candidate(String version, String commit) {
        require(version.matches("(0|[1-9][0-9]*)(\\.(0|[1-9][0-9]*)){2}"), "Expected a release version X.Y.Z");
        require(commit.equals("local") || commit.matches("[0-9a-f]{40}"), "Expected a full commit ID");
        this.version = version;
        this.commit = commit;
        for (final String module : MODULES) {
            final String stem = stem(GROUP, module);
            for (final String suffix : List.of(".pom", ".jar", "-sources.jar", "-javadoc.jar", ".module")) {
                payloads.put(stem + suffix, null);
            }
        }
        for (final String plugin : MARKERS.keySet()) {
            final String id = GROUP + "." + plugin;
            payloads.put(stem(id, id + ".gradle.plugin") + ".pom", null);
        }
    }

    private String stem(String group, String artifact) {
        return group.replace('.', '/') + "/" + artifact + "/" + version + "/" + artifact + "-" + version;
    }

    static void main(String[] args) throws Exception {
        require(Runtime.version().feature() == 25, "Use JDK 25");
        final boolean freeze = args.length == 4 && "freeze".equals(args[0]);
        final boolean prepare = args.length == 7 && "prepare".equals(args[0]);
        if (!freeze && !prepare) {
            System.err.println("""
                    Usage:
                      java tools/release/Candidate.java freeze <directory> <version> <commit>
                      java tools/release/Candidate.java prepare <directory> <version> <commit> <candidate.zip> <candidate-sha256> <fingerprint>
                    """);
            System.exit(2);
        }
        final var candidate = new Candidate(args[2], args[3]);
        final Path directory = Path.of(args[1]);
        if (freeze) {
            candidate.freeze(directory);
        } else {
            candidate.prepare(directory, Path.of(args[4]), args[5], args[6]);
        }
    }

    private void freeze(Path directory) throws Exception {
        final Path repository = directory.resolve("repository");
        try (var files = Files.walk(repository)) {
            for (final Path file : files.filter(Files::isRegularFile).toList()) {
                final String path = repository.relativize(file).toString().replace('\\', '/');
                if (path.matches(".+\\.(md5|sha1|sha256|sha512)") || path.endsWith("/maven-metadata.xml")) {
                    continue;
                }
                require(!Files.isSymbolicLink(file) && payloads.containsKey(path), "Unexpected publication " + path);
                payloads.put(path, Files.readAllBytes(file));
            }
        }
        validate();
        final Path archive = directory.resolve("candidate.zip");
        try (var output = new ZipOutputStream(Files.newOutputStream(archive, CREATE_NEW))) {
            write(output, MANIFEST, manifest());
            for (final var entry : payloads.entrySet()) {
                write(output, entry.getKey(), entry.getValue());
            }
        }
        System.out.println("Candidate SHA-256 " + digest("SHA-256", Files.readAllBytes(archive)));
    }

    private byte[] manifest() throws Exception {
        final var lines = new StringBuilder("Para " + version + " " + commit + "\n");
        for (final var entry : payloads.entrySet()) {
            lines.append(digest("SHA-256", entry.getValue())).append("  ").append(entry.getKey()).append('\n');
        }
        return lines.toString().getBytes(UTF_8);
    }

    private void validate() throws Exception {
        for (final var entry : payloads.entrySet()) {
            final String path = entry.getKey();
            final byte[] data = entry.getValue();
            require(data != null && data.length > 0, "Missing or empty " + path);
            if (path.endsWith(".jar")) {
                validateJar(path, data);
            } else {
                require(!new String(data, UTF_8).contains("-SNAPSHOT"), "Snapshot reference in " + path);
                if (path.endsWith(".pom")) {
                    validatePom(path, data);
                }
            }
        }
        System.out.println("Validated " + payloads.size() + " payloads for " + version + " " + commit);
    }

    private static void validateJar(String path, byte[] data) throws IOException {
        boolean content = false;
        boolean license = false;
        try (var jar = new ZipInputStream(new ByteArrayInputStream(data))) {
            for (ZipEntry file; (file = jar.getNextEntry()) != null;) {
                final String name = file.getName();
                require(!name.matches("(?i).+\\.(p12|pfx|jks|key|pem|zip)"), "Unexpected fixture " + name);
                license |= name.equals("META-INF/LICENSE");
                if (path.endsWith("-sources.jar")) {
                    content |= name.endsWith(".java") || name.endsWith(".groovy");
                } else if (path.endsWith("-javadoc.jar")) {
                    content |= name.equals("index.html") && jar.read() >= 0;
                } else {
                    content |= name.endsWith(".class");
                }
            }
        }
        require(content && license, "Missing archive content or license in " + path);
    }

    private void validatePom(String path, byte[] data) throws Exception {
        final var factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        final Element pom = factory.newDocumentBuilder().parse(new ByteArrayInputStream(data)).getDocumentElement();
        final String group = field(pom, "groupId");
        final String artifact = field(pom, "artifactId");
        require(version.equals(field(pom, "version")) && path.equals(stem(group, artifact) + ".pom"), path);
        for (final String name : List.of("name", "description", "url", "licenses", "developers", "scm")) {
            field(pom, name);
        }
        if (!group.equals(GROUP)) {
            final String plugin = group.substring(GROUP.length() + 1);
            final var dependencies = pom.getElementsByTagName("dependency");
            require("pom".equals(field(pom, "packaging")) && dependencies.getLength() == 1, path);
            final Element dependency = (Element) dependencies.item(0);
            require(GROUP.equals(field(dependency, "groupId"))
                    && MARKERS.get(plugin).equals(field(dependency, "artifactId"))
                    && version.equals(field(dependency, "version")), "Wrong marker dependency in " + path);
        }
    }

    private static String field(Element parent, String name) {
        for (var node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (name.equals(node.getNodeName()) && !node.getTextContent().isBlank()) {
                return node.getTextContent().strip();
            }
        }
        throw new IllegalArgumentException("Missing POM field " + name);
    }

    private void prepare(Path directory, Path archive, String expectedHash, String fingerprint) throws Exception {
        require(fingerprint.matches("[0-9A-F]{40}"), "Specify the full uppercase signing key fingerprint");
        require(Files.size(archive) <= LIMIT, "Candidate too large");
        final byte[] bytes = Files.readAllBytes(archive);
        require(digest("SHA-256", bytes).equalsIgnoreCase(expectedHash), "Candidate digest mismatch");
        // Never extract names supplied by a downloaded ZIP onto the local file system.
        byte[] recorded = null;
        int remaining = LIMIT;
        try (var input = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            for (ZipEntry file; (file = input.getNextEntry()) != null;) {
                final String path = file.getName();
                final byte[] data = input.readNBytes(remaining + 1);
                remaining -= data.length;
                require(remaining >= 0, "Candidate exceeds expanded size limit");
                if (MANIFEST.equals(path) && recorded == null) {
                    recorded = data;
                } else {
                    require(payloads.containsKey(path) && payloads.put(path, data) == null, "Unexpected entry " + path);
                }
            }
        }
        validate();
        require(java.util.Arrays.equals(manifest(), recorded), "Manifest or commit mismatch");
        Files.createDirectory(directory);
        Files.write(directory.resolve(MANIFEST), recorded, CREATE_NEW);
        Files.writeString(directory.resolve("signer.txt"), fingerprint, CREATE_NEW);
        final var delivery = new StringBuilder();
        final Path bundle = directory.resolve("central.zip");
        try (var output = new ZipOutputStream(Files.newOutputStream(bundle, CREATE_NEW))) {
            for (final var entry : payloads.entrySet()) {
                final String name = entry.getKey();
                final byte[] payload = entry.getValue();
                final byte[] signature = sign(directory, payload, fingerprint);
                write(output, name, payload);
                write(output, name + ".asc", signature);
                for (final String algorithm : List.of("MD5", "SHA-1", "SHA-256", "SHA-512")) {
                    final String suffix = algorithm.toLowerCase(java.util.Locale.ROOT).replace("-", "");
                    write(output, name + "." + suffix, digest(algorithm, payload).getBytes(UTF_8));
                }
                delivery.append(digest("SHA-256", payload)).append("  ").append(name).append('\n');
                delivery.append(digest("SHA-256", signature)).append("  ").append(name).append(".asc\n");
            }
        }
        Files.writeString(directory.resolve("delivery.sha256"), delivery, CREATE_NEW);
        final String hash = digest("SHA-256", Files.readAllBytes(bundle));
        Files.writeString(directory.resolve("bundle.sha256"), hash, CREATE_NEW);
        System.out.println("Verified " + payloads.size() + " signatures. Bundle SHA-256 " + hash);
    }

    private static byte[] sign(Path directory, byte[] payload, String fingerprint) throws Exception {
        final Path file = directory.resolve("payload");
        final Path signature = directory.resolve("payload.asc");
        Files.write(file, payload, CREATE_NEW);
        try {
            final Process signing = new ProcessBuilder("gpg", "--no-options", "--batch", "--armor",
                    "--local-user", fingerprint + "!", "--detach-sign", file.toString()).inheritIO().start();
            require(signing.waitFor() == 0, "GPG signing failed");
            final Process check = new ProcessBuilder("gpg", "--no-options", "--batch", "--no-auto-key-retrieve",
                    "--status-fd", "1", "--verify", signature.toString(), file.toString())
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            final String status = new String(check.getInputStream().readAllBytes(), UTF_8);
            require(check.waitFor() == 0 && status.lines().anyMatch(
                    line -> line.startsWith("[GNUPG:] VALIDSIG " + fingerprint + " ")), "Invalid signer");
            return Files.readAllBytes(signature);
        } finally {
            Files.deleteIfExists(signature);
            Files.deleteIfExists(file);
        }
    }

    private static String digest(String algorithm, byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance(algorithm).digest(bytes));
    }

    private static void write(ZipOutputStream output, String name, byte[] bytes) throws IOException {
        final var entry = new ZipEntry(name);
        entry.setTimeLocal(java.time.LocalDateTime.of(2000, 1, 1, 0, 0));
        output.putNextEntry(entry);
        output.write(bytes);
        output.closeEntry();
    }

    private static void require(boolean valid, String message) {
        if (!valid) {
            throw new IllegalArgumentException(message);
        }
    }
}
