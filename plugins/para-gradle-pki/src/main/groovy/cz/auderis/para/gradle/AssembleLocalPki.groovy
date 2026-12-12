package cz.auderis.para.gradle

import groovy.transform.CompileStatic
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.UntrackedTask

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate

/**
 * Repackages one existing identity and a separately supplied trust anchor.
 * Call explicitly with an access-controlled destination outside the build tree.
 * No material is exposed through Gradle inputs, outputs or configurations.
 *
 * @since 1.0.1
 */
@CompileStatic
@UntrackedTask(because = 'Private material must never enter Gradle snapshots or the build cache')
abstract class AssembleLocalPki extends DefaultTask {

    /**
     * Returns the root excluded from local output.
     * @return the root project directory
     * @since 1.0.1
     */
    @Internal
    abstract DirectoryProperty getCheckout()

    /**
     * Converts a single existing key entry after checking its chain against
     * the separately supplied CA. No revocation or time checks are performed.
     * @throws GradleException if the settings or chain are inconsistent
     * @since 1.0.1
     */
    @TaskAction
    void assemble() {
        Path destination = absolutePath('DESTINATION')
        Path parent = destination.parent.toRealPath()
        if (parent.startsWith(checkout.get().asFile.toPath().toRealPath()) || Files.exists(destination)) {
            throw new GradleException('Choose a new destination outside the checkout')
        }
        Path source = absolutePath('SOURCE')
        Path root = absolutePath('ROOT')
        String alias = required('ALIAS')
        char[] inputPassword = required('SOURCE_PASSWORD').toCharArray()
        char[] outputPassword = required('OUTPUT_PASSWORD').toCharArray()
        try {
            KeyStore input = KeyStore.getInstance(source.toFile(), inputPassword)
            def chain = input.getCertificateChain(alias)
            CertificateFactory factory = CertificateFactory.getInstance('X.509')
            X509Certificate anchor = Files.newInputStream(root).withCloseable { stream ->
                (X509Certificate) factory.generateCertificate(stream)
            }
            verifyIssuers(chain, anchor)
            PrivateKey key = (PrivateKey) input.getKey(alias, inputPassword)
            KeyStore identity = KeyStore.getInstance('PKCS12')
            identity.load(null, null)
            identity.setKeyEntry(alias, key, outputPassword, chain)
            KeyStore trust = KeyStore.getInstance('JKS')
            trust.load(null, null)
            trust.setCertificateEntry('root', anchor)

            Files.createDirectory(destination)
            writeStore(destination.resolve('trust.jks'), trust, outputPassword)
            writeStore(destination.resolve('identity.p12'), identity, outputPassword)
        } finally {
            Arrays.fill(inputPassword, (char) 0)
            Arrays.fill(outputPassword, (char) 0)
        }
    }

    private static void verifyIssuers(Certificate[] chain, X509Certificate anchor) {
        if (!chain || chain.length < 2 || chain.last() != anchor) {
            throw new GradleException('Expected an identity chain ending in the supplied CA')
        }
        for (int i = 1; i < chain.length; i++) {
            X509Certificate child = (X509Certificate) chain[i - 1]
            X509Certificate issuer = (X509Certificate) chain[i]
            if (issuer.basicConstraints < 0 || child.issuerX500Principal != issuer.subjectX500Principal) {
                throw new GradleException('Missing or invalid certificate issuer')
            }
            try {
                child.verify(issuer.publicKey)
            } catch (GeneralSecurityException failure) {
                throw new GradleException('Cannot verify certificate issuer signature', failure)
            }
        }
    }

    private static void writeStore(Path path, KeyStore store, char[] password) {
        Files.newOutputStream(path, StandardOpenOption.CREATE_NEW).withCloseable { stream ->
            store.store(stream, password)
        }
    }

    private static Path absolutePath(String suffix) {
        Path path = Path.of(required(suffix))
        if (!path.absolute || path.parent == null || path != path.normalize()) {
            throw new GradleException('Use normalized absolute local PKI paths')
        }
        return path
    }

    private static String required(String suffix) {
        String variable = 'PARA_PKI_' + suffix
        String value = System.getenv(variable)
        if (!value || value.blank) {
            throw new GradleException('Set ' + variable + ' for local assembly')
        }
        return value
    }
}
