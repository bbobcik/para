package cz.auderis.para.gradle

import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * Exposes a synthetic certificate archive through the {@code pkiFixtures}
 * configuration so that test projects can share one set of identities.
 *
 * @since 1.0.0
 */
abstract class PkiPlugin implements Plugin<Project> {
    @Override
    void apply(Project project) {
        project.with {
            def checkoutRoot = project.rootProject.layout.projectDirectory
            tasks.register('assembleLocalPki', AssembleLocalPki) {
                description = 'Repackages a local identity outside the checkout on explicit invocation.'
                checkout.set(checkoutRoot)
            }

            def fixtures = tasks.register('packagePkiFixtures', PackagePkiFixtures) {
                group = 'verification'
                description = 'Builds a ZIP containing synthetic test identities and a truststore.'
                recipe.convention(layout.projectDirectory.file('src/test/pki/fixtures.yaml'))
                archive.convention(layout.buildDirectory.file('pki/fixtures.zip'))
            }

            configurations.create('pkiFixtures') {
                canBeConsumed = true
                canBeResolved = false
                outgoing.artifact(fixtures.flatMap { it.archive }) {
                    builtBy fixtures
                    type = 'zip'
                }
            }
        }
    }
}
