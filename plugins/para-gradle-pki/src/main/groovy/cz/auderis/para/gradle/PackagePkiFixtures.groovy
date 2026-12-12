package cz.auderis.para.gradle

import cz.auderis.para.pki.FixtureArchive
import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

/**
 * Generates a test certificate archive from a synthetic identity recipe.
 * The archive must stay within the local build.
 *
 * @since 1.0.0
 */
@DisableCachingByDefault(because = 'Generated test identities must stay in the local build')
abstract class PackagePkiFixtures extends DefaultTask {

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    abstract RegularFileProperty getRecipe()

    @OutputFile
    abstract RegularFileProperty getArchive()

    @TaskAction
    void generate() {
        FixtureArchive.write(recipe.get().asFile.toPath(), archive.get().asFile.toPath())
    }
}
