package cz.auderis.para.gradle

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.api.GradleException
import org.gradle.api.file.ArchiveOperations
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.Sync

import javax.inject.Inject

/**
 * Extracts one synthetic certificate archive and supplies its directory
 * to every test task in the consuming Java project.
 *
 * @since 1.0.0
 */
abstract class PkiFixturesPlugin implements Plugin<Project> {
    @Inject
    abstract ArchiveOperations getArchiveOperations()

    @Override
    void apply(Project project) {
        project.with {
            pluginManager.apply('java')

            def fixtures = configurations.create('pkiTestFixtures') {
                canBeResolved = true
                canBeConsumed = false
                transitive = false
            }

            def archives = getArchiveOperations()
            def fixtureDirectory = layout.buildDirectory.dir('test-pki-fixtures')
            def extract = tasks.register('extractPkiFixtures', Sync) {
                dependsOn fixtures
                from(fixtures.elements.map { files ->
                    if (files.size() != 1) {
                        throw new GradleException('Declare exactly one pkiTestFixtures producer')
                    }
                    archives.zipTree(files.iterator().next().asFile)
                })
                into fixtureDirectory
            }

            def propertyName = providers.gradleProperty('para.pki.property').orElse('para.test.pki.dir')
            tasks.withType(Test).configureEach {
                dependsOn extract
                inputs.dir(fixtureDirectory).withPropertyName('pkiFixtures').withPathSensitivity(PathSensitivity.RELATIVE)
                systemProperty propertyName.get(), fixtureDirectory.get().asFile.absolutePath
            }
        }
    }
}
