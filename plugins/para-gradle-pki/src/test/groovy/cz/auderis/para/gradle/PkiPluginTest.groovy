package cz.auderis.para.gradle

import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

import java.nio.file.Files
import java.nio.file.Path
import java.security.KeyStore
import java.security.cert.Certificate
import java.security.cert.CertificateFactory
import java.util.zip.ZipFile

import static org.assertj.core.api.Assertions.assertThat

class PkiPluginTest {

    @Test
    void shouldKeepLocalAssemblyOutsideTheConsumerArchive(@TempDir Path root) {
        // Given
        def project = Files.createDirectory(root.resolve('producer'))
        Files.writeString(project.resolve('settings.gradle'), "rootProject.name = 'producer'")
        Files.writeString(project.resolve('build.gradle'), "plugins { id 'cz.auderis.para.pki' }")
        def recipe = Files.createDirectories(project.resolve('src/test/pki')).resolve('fixtures.yaml')
        Files.writeString(recipe, 'seed: demo\nalgorithm: RSA\nformats: [JKS]\nidentities: [sender]\n')
        def runner = GradleRunner.create().withProjectDir(project.toFile()).withPluginClasspath()
        def packaged = runner.withArguments('packagePkiFixtures', '--configuration-cache').build()
        def archive = project.resolve('build/pki/fixtures.zip')
        def original = Files.readAllBytes(archive)
        def source = root.resolve('source.jks')
        def anchor = root.resolve('anchor.pem')
        new ZipFile(archive.toFile()).withCloseable { zip ->
            zip.getInputStream(zip.getEntry('root.pem')).withCloseable { Files.copy(it, anchor) }
            zip.getInputStream(zip.getEntry('sender.jks')).withCloseable { Files.copy(it, source) }
        }
        def target = root.resolve('isolated')
        def env = new HashMap<>(System.getenv())
        env.putAll([PARA_PKI_SOURCE: source.toString(), PARA_PKI_DESTINATION: target.toString(),
                    PARA_PKI_SOURCE_PASSWORD: 'fixture', PARA_PKI_OUTPUT_PASSWORD: 'synthetic-only',
                    PARA_PKI_ALIAS: 'sender', PARA_PKI_ROOT: anchor.toString()])

        // When
        def local = runner.withEnvironment(env).withArguments('assembleLocalPki', '--configuration-cache').build()
        def repeat = runner.buildAndFail()
        def malformed = root.resolve('disconnected.jks')
        def password = 'fixture'.toCharArray()
        def disconnected = KeyStore.getInstance('JKS')
        source.withInputStream { disconnected.load(it, password) }
        def chain = disconnected.getCertificateChain('sender')
        disconnected.setKeyEntry('sender', disconnected.getKey('sender', password), password,
                [chain.first(), chain.last()] as Certificate[])
        malformed.withOutputStream { disconnected.store(it, password) }
        def invalid = root.resolve('invalid')
        def broken = runner.withEnvironment(env + [PARA_PKI_SOURCE: malformed.toString(),
                PARA_PKI_DESTINATION: invalid.toString()]).buildAndFail()
        def altered = root.resolve('altered.jks')
        byte[] encoded = chain.first().encoded
        int lastByte = encoded.length - 1
        encoded[lastByte] = (byte) (encoded[lastByte] ^ 1)
        chain[0] = CertificateFactory.getInstance('X.509').generateCertificate(new ByteArrayInputStream(encoded))
        disconnected.setKeyEntry('sender', disconnected.getKey('sender', password), password, chain)
        altered.withOutputStream { disconnected.store(it, password) }
        def wrongSignature = runner.withEnvironment(env + [PARA_PKI_SOURCE: altered.toString(),
                PARA_PKI_DESTINATION: invalid.toString()]).buildAndFail()
        def inside = project.resolve('build/pki/private')
        def rejected = runner.withEnvironment(env + [PARA_PKI_DESTINATION: inside.toString()]).buildAndFail()
        def again = runner.withArguments('packagePkiFixtures', '--configuration-cache').build()

        // Then
        assertThat(packaged.task(':assembleLocalPki')).isNull()
        assertThat(local.task(':packagePkiFixtures')).isNull()
        assertThat(repeat.output).contains('new destination').doesNotContain('synthetic-only')
        assertThat(rejected.output).contains('outside the checkout').doesNotContain('synthetic-only')
        assertThat(inside).doesNotExist()
        assertThat(invalid).doesNotExist()
        assertThat(broken.output).contains('issuer').doesNotContain('synthetic-only')
        assertThat(wrongSignature.output).contains('issuer signature').doesNotContain('synthetic-only')
        assertThat(again.task(':packagePkiFixtures').outcome).isEqualTo(TaskOutcome.UP_TO_DATE)
        assertThat(Files.readAllBytes(archive)).isEqualTo(original)
        def identity = KeyStore.getInstance(target.resolve('identity.p12').toFile(), 'synthetic-only'.toCharArray())
        assertThat(identity.getCertificateChain('sender').length).isEqualTo(3)
        def trust = KeyStore.getInstance(target.resolve('trust.jks').toFile(), 'synthetic-only'.toCharArray())
        assertThat(trust.isCertificateEntry('root')).isTrue()
        assertThat(trust.getCertificate('root')).isEqualTo(identity.getCertificateChain('sender').last())
    }

    @Test
    void shouldShareOneProducerAndRemoveStaleIdentities(@TempDir Path root) {
        // Given
        Files.writeString(root.resolve('settings.gradle'), """
            rootProject.name = 'example'
            include 'ca', 'client', 'server', 'plain'
        """.stripIndent())
        ['ca', 'client', 'server', 'plain'].each { name ->
            Files.createDirectory(root.resolve(name))
        }
        Files.writeString(root.resolve('ca/build.gradle'), """
            plugins { id 'cz.auderis.para.pki' }
        """.stripIndent())
        def recipe = Files.createDirectories(root.resolve('ca/src/test/pki')).resolve('fixtures.yaml')
        Files.writeString(recipe, 'seed: demo\nidentities: [client, localhost]\n')
        Files.writeString(root.resolve('plain/build.gradle'), "plugins { id 'java' }")
        ['client', 'server'].each { name ->
            Files.writeString(root.resolve(name + '/build.gradle'), """
                plugins { id 'cz.auderis.para.pki-fixtures' }
                dependencies {
                    pkiTestFixtures project(path: ':ca', configuration: 'pkiFixtures')
                }
            """.stripIndent())
        }
        def runner = GradleRunner.create().withProjectDir(root.toFile()).withPluginClasspath()
        def args = [':client:test', ':server:test', '--configuration-cache', '--parallel', '--max-workers=2']

        // When
        def unrelated = runner.withArguments(':plain:check').build()
        def first = runner.withArguments(args).build()
        def again = runner.withArguments(args).build()

        // Then
        assertThat(unrelated.task(':ca:packagePkiFixtures')).isNull()
        assertThat(first.task(':ca:packagePkiFixtures').outcome).isEqualTo(TaskOutcome.SUCCESS)
        assertThat(again.output).contains('Configuration cache entry reused')
        assertThat(again.task(':ca:packagePkiFixtures').outcome).isEqualTo(TaskOutcome.UP_TO_DATE)
        ['client', 'server'].each { name ->
            assertThat(root.resolve(name + '/build/test-pki-fixtures/client.p12')).exists()
        }

        // When
        def previousRoot = Files.readAllBytes(root.resolve('client/build/test-pki-fixtures/root.pem'))
        Files.writeString(recipe, 'seed: demo\nalgorithm: RSA\nrsaBits: 2048\nidentities: [localhost]\n')
        runner.withArguments(args).build()

        // Then
        ['client', 'server'].each { name ->
            assertThat(root.resolve(name + '/build/test-pki-fixtures/client.p12')).doesNotExist()
            assertThat(root.resolve(name + '/build/test-pki-fixtures/localhost.p12')).exists()
            def directory = root.resolve(name + '/build/test-pki-fixtures')
            def identity = KeyStore.getInstance(directory.resolve('localhost.p12').toFile(), 'fixture'.toCharArray())
            def trust = KeyStore.getInstance(directory.resolve('trust.p12').toFile(), 'fixture'.toCharArray())
            def chain = identity.getCertificateChain('localhost')
            assertThat(chain*.publicKey*.algorithm).containsExactly('RSA', 'RSA', 'RSA')
            assertThat(chain.collect { it.publicKey.modulus.bitLength() }).containsExactly(2048, 2048, 2048)
            assertThat(chain.last()).isEqualTo(trust.getCertificate('root'))
            assertThat(Files.readAllBytes(directory.resolve('root.pem'))).isNotEqualTo(previousRoot)
        }
    }
}
