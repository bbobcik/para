package cz.auderis.para.pki;

import org.bouncycastle.operator.OperatorCreationException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.Objects;
import java.util.zip.ZipOutputStream;

/**
 * Creates a ZIP archive of synthetic certificate chains for integration
 * tests. The archive is intended for use by the Para PKI Gradle plugin.
 *
 * <p>The UTF-8 YAML recipe consists of a public seed and a nonempty
 * sequence of unique identities. A simple list retains the Ed25519
 * behavior of version 1.0.0.
 * <pre>{@code
 * seed: public-demo
 * identities: [localhost, client]
 * }</pre>
 *
 * <p>Since 1.0.1, a recipe can specify {@code algorithm} as {@code RSA}
 * or {@code Ed25519} for the entire chain. For example, the following
 * creates a signing key and a TLS server with a DNS name and an IP address.
 * The additional formats supply JKS copies of the stores, public leaf
 * certificates in PEM and Base64 copies of the PKCS#12 bytes.
 * <pre>{@code
 * seed: example
 * algorithm: RSA
 * rsaBits: 3072
 * rsaDigest: SHA-384
 * formats: [JKS, PEM, BASE64]
 * identities:
 *   - {name: sender, purpose: signing, rsaBits: 2048}
 *   - {name: service, purpose: server, hosts: [localhost, 127.0.0.1]}
 * }</pre>
 * <p>RSA defaults to 3072 bits and SHA-256. The optional {@code rsaBits}
 * accepts integers divisible by eight from 2048 through 8192. A profile
 * can override this size for its own key. The recipe-wide {@code rsaDigest}
 * selects SHA-256, SHA-384 or SHA-512 for certificate signatures.
 * The application chooses its own message signature algorithm.
 * Neither RSA setting is valid with Ed25519.
 *
 * <p>Use {@code client} for a TLS client. A server defaults to its
 * identity name as its sole DNS name. Only servers accept {@code hosts}.
 * Set {@code validity} to {@code expired} or {@code future} to exercise
 * rejection at a reference date between 2026 and 2043 inclusive.
 * The default is {@code normal}, valid from 2025 to 2045.
 *
 * <p>Each name is a lowercase DNS label beginning with a letter.
 * The names {@code root}, {@code intermediate} and {@code trust} are
 * reserved. Set {@code certificateOnly: true} on a profile to emit only
 * its public leaf certificate in PEM, independent of the formats list.
 * Otherwise each identity is stored in a PKCS#12 file under its own name,
 * with its private key and the certificate chain from leaf to root.
 * The archive also contains a public-only {@code trust.p12} store and the
 * root certificate in {@code root.pem}.
 *
 * <p>The key material is intentionally reproducible from public inputs.
 * The store password is {@code fixture}. Never use the keys to identify
 * real systems. RSA reproducibility requires a fixed JDK and provider.
 * Repeated generation may produce different container bytes
 * even when the encoded certificates are identical.
 *
 * @since 1.0.0
 */
public final class FixtureArchive {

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
            final FixtureIdentity root = FixtureIdentity.root(config);
            final FixtureProfile intermediate = FixtureProfile.authority("intermediate", config.algorithm());
            final FixtureIdentity issuer = root.child(config, intermediate, 2);
            try (var zip = new ZipOutputStream(Files.newOutputStream(archive))) {
                final var output = new FixtureOutput(zip, config.formats());
                output.trust(root.certificate());
                int serial = 3;
                for (final FixtureProfile profile : config.identities()) {
                    final FixtureIdentity leaf = issuer.child(config, profile, serial++);
                    output.identity(profile, leaf, issuer.certificate(), root.certificate());
                }
            }
        } catch (OperatorCreationException failure) {
            throw new GeneralSecurityException("Cannot create synthetic certificate signer", failure);
        }
    }
}
