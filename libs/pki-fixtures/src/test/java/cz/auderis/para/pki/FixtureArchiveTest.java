package cz.auderis.para.pki;

import cz.auderis.para.test.pki.PkiFixtures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStream;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.util.HexFormat;
import java.util.zip.ZipFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FixtureArchiveTest {

    @Test
    void shouldReadGeneratedStoresThroughTheTestLibrary(@TempDir Path root) throws Exception {
        // Given
        final Path recipe = Files.writeString(root.resolve("sample.yaml"), "seed: demo\nidentities: [client]\n");
        final Path archive = root.resolve("stores.zip");
        FixtureArchive.write(recipe, archive);

        // When
        try (var zip = FileSystems.newFileSystem(archive)) {
            final var fixtures = new PkiFixtures(zip.getPath("/"));
            final KeyStore trust = fixtures.trustStore();

            // Then
            assertThat(fixtures.chain("client")).hasSize(3).last().isEqualTo(trust.getCertificate("root"));
            assertThat(fixtures.identity("client").isKeyEntry("client")).isTrue();
            assertThatThrownBy(() -> fixtures.identityPath("../client")).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void shouldBuildACompleteChainAndPublicOnlyTruststore(@TempDir Path root) throws Exception {
        // Given
        final Path recipe = Files.writeString(root.resolve("test.yaml"), "seed: sample\nidentities: [localhost, client]\n");
        final Path archive = root.resolve("fixtures.zip");

        // When
        FixtureArchive.write(recipe, archive);

        // Then
        try (var zip = new ZipFile(archive.toFile())) {
            final KeyStore server = load(zip, "localhost");
            final KeyStore trust = load(zip, "trust");
            final Certificate[] chain = server.getCertificateChain("localhost");
            // Captured from the unmodified 1.0.0 generator for this exact recipe.
            final MessageDigest digest = MessageDigest.getInstance("SHA-256");
            final byte[] fingerprint = digest.digest(chain[0].getEncoded());
            assertThat(HexFormat.of().formatHex(fingerprint))
                    .isEqualTo("0e7b5102563a007638d50b767f30122a3ebb0c251e5f311c97b0f40c00de0f39");
            assertThat(chain).hasSize(3);
            chain[0].verify(chain[1].getPublicKey());
            chain[1].verify(chain[2].getPublicKey());
            assertThat(trust.getCertificate("root")).isEqualTo(chain[2]);
            assertThat(trust.isKeyEntry("root")).isFalse();
            assertThat(zip.getEntry("client.p12")).isNotNull();
        }
    }

    @Test
    void shouldRejectUnsafeNamesBeforeWriting(@TempDir Path root) throws Exception {
        // Given
        final Path recipe = Files.writeString(root.resolve("test.yaml"), "seed: sample\nidentities: [../escape]\n");
        final Path archive = root.resolve("fixtures.zip");

        // When / Then
        assertThatThrownBy(() -> FixtureArchive.write(recipe, archive)).isInstanceOf(IllegalArgumentException.class);
        assertThat(archive).doesNotExist();
    }

    private static KeyStore load(ZipFile zip, String name) throws Exception {
        final KeyStore store = KeyStore.getInstance("PKCS12");
        try (InputStream input = zip.getInputStream(zip.getEntry(name + ".p12"))) {
            store.load(input, "fixture".toCharArray());
        }
        return store;
    }
}
