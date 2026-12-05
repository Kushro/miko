import com.github.gradle.node.npm.task.NpmTask

// MIKO --> Link: builds the Svelte web app with a Node.js that Gradle downloads itself, so CI needs no
// setup. Output: link-web/dist (git-ignored), copied into the APK assets by :app (LinkWebAssetsTask).
// `-Pskip-link-web` makes :app ship a placeholder instead and never touches this project's tasks.
plugins {
    base
    alias(libs.plugins.node.gradle)
}

node {
    download.set(true)
    // Active LTS ("Lithium"), pinned. npm is the one bundled with it.
    version.set("26.14.0")
    // The repository is declared in settings.gradle.kts (FAIL_ON_PROJECT_REPOS).
    distBaseUrl.set(null as String?)
    // package-lock.json is committed: install exactly it.
    npmInstallCommand.set("ci")
}

tasks.npmInstall {
    inputs.files("package.json", "package-lock.json")
    outputs.dir("node_modules")
}

val webSources = listOf(
    "src",
    "mock",
    "index.html",
    "package.json",
    "package-lock.json",
    "svelte.config.js",
    "tsconfig.json",
    "vite.config.ts",
)

val buildLinkWeb by tasks.registering(NpmTask::class) {
    group = "build"
    description = "Builds the Link web app (vite build) into link-web/dist."
    dependsOn(tasks.npmInstall)
    npmCommand.set(listOf("run", "build"))
    inputs.files(webSources)
    outputs.dir("dist")
}

val checkLinkWeb by tasks.registering(NpmTask::class) {
    group = "verification"
    description = "Type-checks (svelte-check) the Link web app."
    dependsOn(tasks.npmInstall)
    npmCommand.set(listOf("run", "check"))
    inputs.files(webSources)
}

val testLinkWeb by tasks.registering(NpmTask::class) {
    group = "verification"
    description = "Runs the Link web app unit tests (vitest)."
    dependsOn(tasks.npmInstall)
    npmCommand.set(listOf("run", "test"))
    inputs.files(webSources)
}

tasks.check {
    dependsOn(checkLinkWeb, testLinkWeb)
}
// MIKO <--
