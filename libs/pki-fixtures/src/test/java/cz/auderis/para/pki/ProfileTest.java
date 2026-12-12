package cz.auderis.para.pki;

import cz.auderis.para.test.pki.PkiFixtures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManagerFactory;
import javax.xml.crypto.dsig.CanonicalizationMethod;
import javax.xml.crypto.dsig.DigestMethod;
import javax.xml.crypto.dsig.Reference;
import javax.xml.crypto.dsig.SignatureMethod;
import javax.xml.crypto.dsig.SignedInfo;
import javax.xml.crypto.dsig.XMLSignature;
import javax.xml.crypto.dsig.XMLSignatureFactory;
import javax.xml.crypto.dsig.dom.DOMSignContext;
import javax.xml.crypto.dsig.dom.DOMValidateContext;
import javax.xml.crypto.dsig.spec.C14NMethodParameterSpec;
import javax.xml.parsers.DocumentBuilderFactory;
import java.net.InetAddress;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.cert.CertificateExpiredException;
import java.security.cert.CertificateFactory;
import java.security.cert.CertificateNotYetValidException;
import java.security.cert.X509Certificate;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProfileTest {

    @ParameterizedTest(name = "{0}")
    @CsvSource(textBlock = /* language=CSV */ """
            unsupported algorithm, algorithm: other
            unsupported size, rsaBits: 1024
            oversized key, rsaBits: 1000000
            partial byte, rsaBits: 2049
            unsupported digest, rsaDigest: SHA-1
            invalid override, 'identities: [{name: demo, purpose: signing, rsaBits: 123}]'
            per-leaf digest, 'identities: [{name: demo, purpose: signing, rsaDigest: SHA-512}]'
            mixed algorithms, 'identities: [{name: demo, purpose: signing, algorithm: Ed25519}]'
            quoted size, rsaBits: "2048"
            local source, source: source.jks
            local password, password: bogus
            unknown output, formats: [ZIP]
            nested import, 'identities: [{name: demo, purpose: client, import: file}]'
            duplicate labels, 'identities: [demo, demo]'
            reserved alias, identities: [trust]
            unsafe path, identities: [../escape]
            """)
    void shouldRejectInvalidRecipesBeforeReplacingArchive(String description, String field, @TempDir Path root)
            throws Exception {
        // Given
        final String algorithm = field.startsWith("algorithm:") ? "" : "algorithm: RSA\n";
        final String identities = field.startsWith("identities:") ? "" : "identities: [demo]\n";
        final String yaml = "seed: demo\n" + algorithm + identities + field;
        final Path recipe = Files.writeString(root.resolve("invalid.yaml"), yaml);
        final Path archive = Files.writeString(root.resolve("fixtures.zip"), "original");

        // When / Then
        assertThatThrownBy(() -> FixtureArchive.write(recipe, archive)).isInstanceOf(IllegalArgumentException.class);
        assertThat(Files.readString(archive)).isEqualTo("original");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(textBlock = /* language=CSV */ """
            implicit Ed25519 size, rsaBits, 2048
            implicit Ed25519 digest, rsaDigest, SHA-512
            """)
    void shouldRejectRsaSettingsOnLegacyRecipes(String description, String field, String value, @TempDir Path root)
            throws Exception {
        // Given
        final String yaml = """
                seed: demo
                %s: %s
                identities: [client]
                """.formatted(field, value);
        final Path recipe = Files.writeString(root.resolve("legacy.yaml"), yaml);

        // When / Then
        assertThatThrownBy(() -> FixtureRecipe.read(recipe)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(field);
    }

    @Test
    void shouldHonorExplicitEd25519AndFutureValidity(@TempDir Path root) throws Exception {
        // Given
        final Path recipe = Files.writeString(root.resolve("future.yaml"), """
                seed: example
                algorithm: Ed25519
                identities:
                  - {name: caller, purpose: client, validity: future}
                """);
        final Path archive = root.resolve("future.zip");

        // When
        FixtureArchive.write(recipe, archive);

        // Then
        try (var zip = FileSystems.newFileSystem(archive)) {
            final var fixtures = new PkiFixtures(zip.getPath("/"));
            final X509Certificate leaf = fixtures.chain("caller").getFirst();
            assertThat(leaf.getSigAlgName()).isEqualToIgnoringCase("Ed25519");
            final Date reference = Date.from(Instant.parse("2030-01-01T00:00:00Z"));
            assertThatThrownBy(() -> leaf.checkValidity(reference)).isInstanceOf(CertificateNotYetValidException.class);
        }
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(textBlock = /* language=CSV */ """
            SHA-384 certificate chain, SHA-384, SHA384withRSA
            SHA-512 certificate chain, SHA-512, SHA512withRSA
            """)
    void shouldOverrideOnlyTheLeafKeySize(String description, String digest, String signature, @TempDir Path root)
            throws Exception {
        // Given
        final String yaml = """
                seed: size-demo
                algorithm: RSA
                rsaBits: 2048
                rsaDigest: %s
                identities:
                  - {name: sender, purpose: signing, rsaBits: 2560}
                  - {name: peer, purpose: client}
                """.formatted(digest);
        final Path recipe = Files.writeString(root.resolve("sizes.yaml"), yaml);
        final Path archive = root.resolve("sizes.zip");

        // When
        FixtureArchive.write(recipe, archive);

        // Then
        try (var zip = FileSystems.newFileSystem(archive)) {
            final var fixtures = new PkiFixtures(zip.getPath("/"));
            final List<X509Certificate> chain = fixtures.chain("sender");
            assertThat(chain).extracting(ProfileTest::rsaBits).containsExactly(2560, 2048, 2048);
            assertThat(chain).extracting(X509Certificate::getSigAlgName).containsOnly(signature);
            chain.getFirst().verify(chain.get(1).getPublicKey());
            chain.get(1).verify(chain.getLast().getPublicKey());
            assertThat(fixtures.chain("peer")).extracting(ProfileTest::rsaBits).containsOnly(2048);
        }
    }

    private static int rsaBits(X509Certificate certificate) {
        final RSAPublicKey publicKey = (RSAPublicKey) certificate.getPublicKey();
        return publicKey.getModulus().bitLength();
    }

    @Test
    void shouldGenerateSeparateRsaIdentities(@TempDir Path root) throws Exception {
        // Given
        final Path recipe = Files.writeString(root.resolve("profiles.yaml"), """
                seed: example
                algorithm: RSA
                formats: [JKS, PEM, BASE64]
                identities:
                  - {name: sender, purpose: signing}
                  - {name: caller, purpose: client}
                  - {name: service, purpose: server, hosts: [localhost, 127.0.0.1]}
                  - {name: stale, purpose: client, validity: expired, certificateOnly: true}
                """);
        final Path archive = root.resolve("profiles.zip");

        // When
        FixtureArchive.write(recipe, archive);

        // Then
        try (var zip = FileSystems.newFileSystem(archive)) {
            final var fixtures = new PkiFixtures(zip.getPath("/"));
            final KeyStore store = fixtures.identity("sender");
            assertThat(fixtures.chain("sender")).extracting(ProfileTest::rsaBits).containsOnly(3072);
            assertThat(fixtures.chain("sender")).extracting(X509Certificate::getSigAlgName).containsOnly("SHA256withRSA");
            final PrivateKey key = (PrivateKey) store.getKey("sender", "fixture".toCharArray());
            verifyXmlSignature(key, store.getCertificate("sender").getPublicKey());
            assertThat(fixtures.chain("caller").getFirst().getExtendedKeyUsage()).containsExactly("1.3.6.1.5.5.7.3.2");
            assertThat(fixtures.chain("service").getFirst().getExtendedKeyUsage()).containsExactly("1.3.6.1.5.5.7.3.1");
            assertThat(zip.getPath("/stale.p12")).doesNotExist();
            assertThat(zip.getPath("/stale.p12.base64")).doesNotExist();
            assertThat(zip.getPath("/stale.jks")).doesNotExist();
            final CertificateFactory factory = CertificateFactory.getInstance("X.509");
            final X509Certificate expired;
            try (var input = Files.newInputStream(zip.getPath("/stale.pem"))) {
                expired = (X509Certificate) factory.generateCertificate(input);
            }
            expired.verify(fixtures.chain("caller").get(1).getPublicKey());
            final Date reference = Date.from(Instant.parse("2030-01-01T00:00:00Z"));
            assertThatThrownBy(() -> expired.checkValidity(reference)).isInstanceOf(CertificateExpiredException.class);
            final String encoded = Files.readString(zip.getPath("/sender.p12.base64"));
            assertThat(Base64.getDecoder().decode(encoded)).isEqualTo(Files.readAllBytes(fixtures.identityPath("sender")));
            assertThat(Files.readString(zip.getPath("/stale.pem"))).startsWith("-----BEGIN CERTIFICATE-----")
                    .doesNotContain("PRIVATE KEY");
            final KeyStore trust = KeyStore.getInstance("JKS");
            try (var input = Files.newInputStream(zip.getPath("/trust.jks"))) {
                trust.load(input, "fixture".toCharArray());
            }
            assertThat(trust.isCertificateEntry("root")).isTrue();
            verifyMutualTls(fixtures, trust);
        }
    }

    private static void verifyXmlSignature(PrivateKey key, PublicKey verificationKey) throws Exception {
        final Document document = DocumentBuilderFactory.newDefaultNSInstance().newDocumentBuilder().newDocument();
        final Element message = document.createElementNS(null, "Message");
        document.appendChild(message);
        final Element body = document.createElementNS(null, "Body");
        body.setAttributeNS(null, "Id", "sample");
        body.setIdAttributeNS(null, "Id", true);
        body.setTextContent("synthetic");
        message.appendChild(body);

        final XMLSignatureFactory factory = XMLSignatureFactory.getInstance("DOM");
        final DigestMethod digest = factory.newDigestMethod(DigestMethod.SHA256, null);
        final Reference reference = factory.newReference("#sample", digest);
        final CanonicalizationMethod canonical = factory.newCanonicalizationMethod(
                CanonicalizationMethod.EXCLUSIVE, (C14NMethodParameterSpec) null);
        final SignatureMethod method = factory.newSignatureMethod(SignatureMethod.RSA_SHA256, null);
        final SignedInfo info = factory.newSignedInfo(canonical, method, List.of(reference));
        final XMLSignature signature = factory.newXMLSignature(info, null);
        final var signer = new DOMSignContext(key, message);
        signature.sign(signer);
        final var verifier = new DOMValidateContext(verificationKey, message.getLastChild());
        assertThat(factory.unmarshalXMLSignature(verifier).validate(verifier)).isTrue();
        body.setTextContent("changed");
        final var changed = new DOMValidateContext(verificationKey, message.getLastChild());
        assertThat(factory.unmarshalXMLSignature(changed).validate(changed)).isFalse();
    }

    private static void verifyMutualTls(PkiFixtures fixtures, KeyStore trust) throws Exception {
        final SSLContext server = context(fixtures.identity("service"), trust);
        final SSLContext client = context(fixtures.identity("caller"), trust);
        final InetAddress loopback = InetAddress.getByAddress(new byte[] {127, 0, 0, 1});
        try (var listener = (SSLServerSocket) server.getServerSocketFactory().createServerSocket(0, 1, loopback);
             var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            listener.setNeedClientAuth(true);
            listener.setSoTimeout(10000);
            final Future<String> caller = executor.submit(() -> {
                try (var socket = (SSLSocket) listener.accept()) {
                    socket.setSoTimeout(10000);
                    socket.startHandshake();
                    socket.getOutputStream().write(42);
                    return socket.getSession().getPeerPrincipal().getName();
                }
            });
            try (var socket = (SSLSocket) client.getSocketFactory().createSocket(loopback, listener.getLocalPort())) {
                socket.setSoTimeout(10000);
                final SSLParameters parameters = socket.getSSLParameters();
                parameters.setEndpointIdentificationAlgorithm("HTTPS");
                socket.setSSLParameters(parameters);
                socket.startHandshake();
                assertThat(socket.getSession().getPeerPrincipal().getName()).isEqualTo("CN=service");
                assertThat(socket.getInputStream().read()).isEqualTo(42);
            }
            assertThat(caller.get(10, TimeUnit.SECONDS)).isEqualTo("CN=caller");
        }
    }

    private static SSLContext context(KeyStore identity, KeyStore trust) throws Exception {
        final KeyManagerFactory keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        keys.init(identity, "fixture".toCharArray());
        final TrustManagerFactory anchors = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        anchors.init(trust);
        final SSLContext context = SSLContext.getInstance("TLS");
        context.init(keys.getKeyManagers(), anchors.getTrustManagers(), null);
        return context;
    }
}
