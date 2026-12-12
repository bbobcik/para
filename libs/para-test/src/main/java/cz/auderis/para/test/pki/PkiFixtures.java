package cz.auderis.para.test.pki;

import java.io.IOException;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Reads the synthetic identities produced by the Para Gradle PKI plugin.
 * Each operation opens a fresh store, so modifications by one test are
 * invisible to other tests. This class uses only JDK APIs.
 *
 * <pre>{@code
 * PkiFixtures fixtures = PkiFixtures.fromSystemProperty();
 * X509Certificate leaf = fixtures.chain("localhost").getFirst();
 * leaf.verify(fixtures.chain("localhost").get(1).getPublicKey());
 * }</pre>
 *
 * <p>These stores use the public test password and contain reproducible
 * keys. Only use a trusted directory of synthetic fixtures. A successful
 * read does not establish certificate validity or trust.
 *
 * @since 1.0.0
 */
public final class PkiFixtures {

    private final Path directory;

    /**
     * Selects an extracted fixture directory without opening any stores.
     * Use this constructor if the build uses a custom fixture property.
     *
     * @param directory the directory containing the PKCS#12 files
     * @throws NullPointerException if the directory is null
     */
    public PkiFixtures(Path directory) {
        this.directory = Objects.requireNonNull(directory, "directory");
    }

    /**
     * Obtains the directory exposed by the default Gradle consumer plugin.
     * @return a reader bound to the current value of {@code para.test.pki.dir}
     * @throws IllegalStateException if the property is missing or blank
     */
    public static PkiFixtures fromSystemProperty() {
        final String path = System.getProperty("para.test.pki.dir");
        if (path == null || path.isBlank()) {
            throw new IllegalStateException("Set para.test.pki.dir or apply cz.auderis.para.pki-fixtures");
        }
        final Path directory = Path.of(path);
        return new PkiFixtures(directory);
    }

    /**
     * Resolves the store whose filename and alias correspond to a recipe entry.
     * @param name a lowercase identity label without the file extension
     * @return the path to the identity store, which need not exist yet
     * @throws IllegalArgumentException if the name is invalid or reserved
     * @throws NullPointerException if the name is null
     */
    public Path identityPath(String name) {
        Objects.requireNonNull(name, "name");
        if (!name.matches("[a-z][a-z0-9-]{0,61}[a-z0-9]|[a-z]") || name.equals("trust")
                || name.equals("root") || name.equals("intermediate")) {
            throw new IllegalArgumentException("Expected a synthetic identity label");
        }
        return directory.resolve(name + ".p12");
    }

    /**
     * Loads a private-key entry and its associated certificate chain.
     * @param name the identity label
     * @return a newly loaded PKCS#12 store
     * @throws IOException if the file cannot be read
     * @throws GeneralSecurityException if the store cannot be decoded
     * @throws IllegalArgumentException if the label is invalid
     */
    public KeyStore identity(String name) throws IOException, GeneralSecurityException {
        return load(identityPath(name));
    }

    /**
     * Loads the public root used by the fixture issuer.
     * @return a fresh copy of the public truststore
     * @throws IOException if the file cannot be read
     * @throws GeneralSecurityException if the store cannot be decoded
     */
    public KeyStore trustStore() throws IOException, GeneralSecurityException {
        return load(directory.resolve("trust.p12"));
    }

    /**
     * Reads the chain associated with a private-key entry.
     * @param name the identity label
     * @return an immutable nonempty list, leaf first
     * @throws IOException if the file cannot be read
     * @throws GeneralSecurityException if the store or chain is invalid
     * @throws IllegalArgumentException if the label is invalid
     */
    public List<X509Certificate> chain(String name) throws IOException, GeneralSecurityException {
        final Certificate[] chain = identity(name).getCertificateChain(name);
        if (chain == null || chain.length == 0) {
            throw new CertificateException("Missing certificate chain for " + name);
        }
        final var result = new ArrayList<X509Certificate>();
        for (final Certificate certificate : chain) {
            if (!(certificate instanceof X509Certificate x509)) {
                throw new CertificateException("Expected an X.509 chain for " + name);
            }
            result.add(x509);
        }
        return List.copyOf(result);
    }

    private static KeyStore load(Path file) throws IOException, GeneralSecurityException {
        final KeyStore store = KeyStore.getInstance("PKCS12");
        try (var input = java.nio.file.Files.newInputStream(file)) {
            store.load(input, "fixture".toCharArray());
        }
        return store;
    }
}
