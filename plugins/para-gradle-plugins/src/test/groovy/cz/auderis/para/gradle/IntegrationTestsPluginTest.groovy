package cz.auderis.para.gradle

import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

import java.nio.file.Files
import java.nio.file.Path

import static org.assertj.core.api.Assertions.assertThat

class IntegrationTestsPluginTest {

    @Test
    void shouldExposeFixturesAndIncludeTheSuiteInCheck(@TempDir Path root) {
        // Given
        Files.writeString(root.resolve('settings.gradle'), "rootProject.name = 'example'")
        Files.writeString(root.resolve('build.gradle'), """
            plugins {
                id 'cz.auderis.para.integration-tests'
                id 'java-test-fixtures'
            }
        """.stripIndent())
        def fixtures = Files.createDirectories(root.resolve('src/testFixtures/java'))
        def integration = Files.createDirectories(root.resolve('src/integrationTest/java'))
        Files.writeString(fixtures.resolve('Fixture.java'), 'public class Fixture {}')
        Files.writeString(integration.resolve('Use.java'), 'class Use extends Fixture {}')

        // When
        def runner = GradleRunner.create().withProjectDir(root.toFile()).withPluginClasspath()
        def graph = runner.withArguments('check', '--dry-run').build()
        runner.withArguments('integrationTestClasses').build()

        // Then
        assertThat(graph.output).contains(':integrationTest SKIPPED')
        assertThat(root.resolve('build/classes/java/integrationTest/Use.class')).exists()
    }
}
