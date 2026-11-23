import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKmpLibrary)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.sqldelight)
}

sqldelight {
    databases {
        create("PorrecaDatabase") {
            packageName.set("io.github.cigizeta.porreca.core.store")
        }
    }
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
            dependencies {
                implementation(libs.kotlinx.serialization.json)
                api(libs.kotlinx.coroutines.core)
                api(libs.ktor.client.core)
            }
        }
        jvmMain.dependencies {
            implementation(libs.ktor.client.java)
            api(libs.sqldelight.sqlite.driver)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            api(libs.sqldelight.android.driver)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.ktor.client.mock)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

// The contract test reads the real broadcaster feeds, so it runs only when asked for by name;
// the ordinary jvmTest, and so check, skips it and never touches the network.
val contractTests = "*ContractTest"
val jvmTest = tasks.named<Test>("jvmTest") {
    filter { excludeTestsMatching(contractTests) }
    // sqlite-jdbc loads its native library; Java 25 warns unless that is allowed.
    jvmArgs("--enable-native-access=ALL-UNNAMED")
}
tasks.register<Test>("contractTest") {
    group = "verification"
    description = "Runs the parsers on the live broadcaster feeds."
    testClassesDirs = jvmTest.get().testClassesDirs
    classpath = jvmTest.get().classpath
    javaLauncher.set(jvmTest.flatMap { it.javaLauncher })
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    filter { includeTestsMatching(contractTests) }
    testLogging { showStandardStreams = true }
    // The feeds change without Gradle knowing: never up to date.
    outputs.upToDateWhen { false }
}
