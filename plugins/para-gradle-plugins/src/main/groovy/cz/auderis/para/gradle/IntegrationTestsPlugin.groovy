package cz.auderis.para.gradle

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test

/**
 * Adds a JUnit Platform integration test suite to the Java project and
 * includes it in verification through the {@code check} task.
 *
 * @since 1.0.0
 */
abstract class IntegrationTestsPlugin implements Plugin<Project> {
    @Override
    void apply(Project project) {
        project.with {
            pluginManager.apply('java')

            def integration = sourceSets.create('integrationTest') {
                compileClasspath += sourceSets.main.output
                runtimeClasspath += sourceSets.main.output
            }

            configurations.named(integration.implementationConfigurationName) {
                extendsFrom configurations.testImplementation
            }
            configurations.named(integration.runtimeOnlyConfigurationName) {
                extendsFrom configurations.testRuntimeOnly
            }
            configurations.named(integration.compileOnlyConfigurationName) {
                extendsFrom configurations.testCompileOnly
            }
            configurations.named(integration.annotationProcessorConfigurationName) {
                extendsFrom configurations.testAnnotationProcessor
            }

            def suite = tasks.register('integrationTest', Test) {
                group = 'verification'
                description = 'Runs the integration tests after unit tests.'
                testClassesDirs = integration.output.classesDirs
                classpath = integration.runtimeClasspath
                useJUnitPlatform()
                shouldRunAfter(tasks.named('test'))
            }

            tasks.named('check') {
                dependsOn suite
            }
        }
    }
}
