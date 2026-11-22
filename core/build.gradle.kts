import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKmpLibrary)
}

// The version from gradle.properties, as a Kotlin constant, so the UI and the future User-Agent
// header share one value.
val generateBuildVersion = tasks.register("generateBuildVersion") {
    val version = project.version.toString()
    val outputDir = layout.buildDirectory.dir("generated/porreca/commonMain/kotlin")
    inputs.property("version", version)
    outputs.dir(outputDir)
    doLast {
        val file = outputDir.get().file("io/github/cigizeta/porreca/core/BuildVersion.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            "package io.github.cigizeta.porreca.core\n\n" +
                "internal const val BUILD_VERSION = \"$version\"\n",
        )
    }
}

kotlin {
    jvmToolchain(25)

    jvm()

    android {
        namespace = "io.github.cigizeta.porreca.core"
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        minSdk = libs.versions.android.minSdk.get().toInt()
        // Android's dexer does not accept Java 25 class files.
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
        // Runs commonTest on the JVM as Android host tests too, so check covers the Android
        // compilation of core's logic without a phone.
        withHostTest {}
    }

    sourceSets {
        commonMain {
            kotlin.srcDir(generateBuildVersion)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
