// MIKO --> Link: copies the built web app into the APK assets under `link/`.
package mihon.buildlogic.tasks

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import javax.inject.Inject

/**
 * Fills [outputDir]`/link/` with the Vite build of `:link-web` ([webDist]), or with a one-file
 * placeholder when [placeholder] is set (`-Pskip-link-web`, so fast builds skip Node entirely).
 * Registered per variant and wired with `addGeneratedSourceDirectory`, so every assets consumer
 * (merge, lint) depends on it.
 */
abstract class LinkWebAssetsTask : DefaultTask() {

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val webDist: ConfigurableFileCollection

    @get:Input
    abstract val placeholder: Property<Boolean>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Inject
    abstract val fs: FileSystemOperations

    @TaskAction
    fun run() {
        fs.delete { delete(outputDir) }
        val linkDir = outputDir.get().asFile.resolve("link")
        if (placeholder.get()) {
            linkDir.mkdirs()
            linkDir.resolve("index.html").writeText(PLACEHOLDER_HTML)
        } else {
            fs.copy {
                from(webDist)
                into(linkDir)
            }
        }
    }

    private companion object {
        val PLACEHOLDER_HTML = """
            |<!doctype html>
            |<html lang="en">
            |<meta charset="utf-8">
            |<meta name="viewport" content="width=device-width, initial-scale=1">
            |<title>Miko Link</title>
            |<p>This build of Miko was made with <code>-Pskip-link-web</code>, so it has no Link web app.</p>
            |</html>
            |
        """.trimMargin()
    }
}
// MIKO <--
