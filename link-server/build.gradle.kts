import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// MIKO --> Link: the LAN server. Pure Kotlin/JVM (Ktor CIO has no Android dependency), so its
// tests run on the plain JVM without Robolectric. The app supplies LinkBackend/LinkPairingStore.
plugins {
    kotlin("jvm")
    kotlin("plugin.serialization")
    id("mihon.code.lint")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    api(platform(kotlinx.coroutines.bom))
    api(kotlinx.coroutines.core)
    api(kotlinx.serialization.json)

    implementation(libs.bundles.ktor.server)

    testImplementation(libs.bundles.test)
    testImplementation(libs.bundles.ktor.server.test)
    testImplementation(kotlinx.coroutines.test)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
// MIKO <--
