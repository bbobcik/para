package cz.auderis.para.gradle

import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

import java.nio.file.Files
import java.nio.file.Path

import static org.assertj.core.api.Assertions.assertThat

class PkiPluginTest {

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
        Files.writeString(recipe, 'seed: demo\nidentities: [localhost]\n')
        runner.withArguments(args).build()

        // Then
        ['client', 'server'].each { name ->
            assertThat(root.resolve(name + '/build/test-pki-fixtures/client.p12')).doesNotExist()
            assertThat(root.resolve(name + '/build/test-pki-fixtures/localhost.p12')).exists()
        }
    }
}
