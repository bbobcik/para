package cz.auderis.para.pki;

import org.bouncycastle.operator.OperatorCreationException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.util.Base64;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Creates a ZIP archive of synthetic certificate chains for integration
 * tests. The archive is intended for use by the Para PKI Gradle plugin.
 *
 * <p>The UTF-8 YAML recipe consists of a public seed and a nonempty
 * sequence of unique identity names. For example:
 * <pre>{@code
 * seed: public-demo
 * identities: [localhost, client]
 * }</pre>
 *
 * <p>Each name is a lowercase DNS label beginning with a letter.
 * The names {@code root}, {@code intermediate} and {@code trust} are
 * reserved. Each identity is stored in a PKCS#12 file under its own name,
 * with its private key and the certificate chain from leaf to root.
 * The archive also contains a public-only {@code trust.p12} store and the
 * root certificate in {@code root.pem}.
 *
 * <p>The key material is intentionally reproducible from public inputs.
 * The store password is {@code fixture}. Never use the keys to identify
 * real systems. Repeated generation may produce different container bytes
 * even when the encoded certificates are identical.
 *
 * @since 1.0.0
 */
public final class FixtureArchive {

    private static final String PASSWORD = "fixture";

    private FixtureArchive() {
    }

    /**
     * Validates the recipe and writes the generated identities to the
     * specified archive. Validation precedes opening the output. Once
     * writing begins, the existing file is truncated and an I/O failure
     * may leave a partial ZIP.
     *
     * <p>The caller supplies an existing parent directory and a distinct
     * output file for each concurrent invocation. The recipe and archive
     * must refer to different files.
     *
     * @param recipe the YAML file describing the synthetic identities
     * @param archive the task-owned ZIP file to create or replace
     * @throws NullPointerException if either path is null
     * @throws IOException if a file cannot be read or written
     * @throws GeneralSecurityException if key or certificate generation fails
     * @throws IllegalArgumentException if the parsed recipe has invalid entries
     */
    public static void write(Path recipe, Path archive) throws IOException, GeneralSecurityException {
        Objects.requireNonNull(archive, "archive");
        final FixtureRecipe config = FixtureRecipe.read(Objects.requireNonNull(recipe, "recipe"));
        try {
            final FixtureIdentity root = FixtureIdentity.root(config.seed());
            final FixtureIdentity issuer = root.child(config.seed(), "intermediate", 2, true);
            try (var zip = new ZipOutputStream(Files.newOutputStream(archive))) {
                final KeyStore trust = emptyStore();
                trust.setCertificateEntry("root", root.certificate());
                store(zip, "trust", trust);
                final byte[] encoded = root.certificate().getEncoded();
                final Base64.Encoder encoder = Base64.getMimeEncoder(64, new byte[] {'\n'});
                final String pem = "-----BEGIN CERTIFICATE-----\n" + encoder.encodeToString(encoded)
                        + "\n-----END CERTIFICATE-----\n";
                final var entry = new ZipEntry("root.pem");
                zip.putNextEntry(entry);
                zip.write(pem.getBytes(StandardCharsets.US_ASCII));
                zip.closeEntry();
                int serial = 3;
                for (final String name : config.identities()) {
                    final FixtureIdentity leaf = issuer.child(config.seed(), name, serial++, false);
                    final KeyStore identity = emptyStore();
                    final X509Certificate[] chain = {leaf.certificate(), issuer.certificate(), root.certificate()};
                    identity.setKeyEntry(name, leaf.key(), PASSWORD.toCharArray(), chain);
                    store(zip, name, identity);
                }
            }
        } catch (OperatorCreationException failure) {
            throw new GeneralSecurityException("Cannot create synthetic certificate signer", failure);
        }
    }

    private static KeyStore emptyStore() throws GeneralSecurityException, IOException {
        final KeyStore store = KeyStore.getInstance("PKCS12");
        store.load(null, null);
        return store;
    }

    private static void store(ZipOutputStream zip, String name, KeyStore store)
            throws IOException, GeneralSecurityException {
        final var entry = new ZipEntry(name + ".p12");
        zip.putNextEntry(entry);
        store.store(zip, PASSWORD.toCharArray());
        zip.closeEntry();
    }
}
