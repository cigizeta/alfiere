plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    jvmToolchain(25)
}

dependencies {
    implementation(project(":ui"))
    implementation(compose.desktop.currentOs)
}

// In development the app keeps its data in the repository's gitignored data/ folder; a
// distributable, started without this property, will use %LOCALAPPDATA%\porreca. Only the run
// task sets it, never the package.
val devDataDir: String = rootProject.layout.projectDirectory.dir("data").asFile.absolutePath
tasks.withType<JavaExec>().configureEach {
    if (name == "run") systemProperty("porreca.dataDir", devDataDir)
}

compose.desktop {
    application {
        mainClass = "io.github.cigizeta.porreca.desktop.MainKt"
        // Skiko, Compose's renderer, loads native code; Java 25 warns unless that is allowed, and
        // a future release will refuse.
        jvmArgs += listOf("--enable-native-access=ALL-UNNAMED")

        nativeDistributions {
            packageName = "porreca"
            packageVersion = project.version.toString()
            // Written into porreca.exe's version resource, which Windows shows as the header of
            // the app's notifications.
            description = "porreca"
        }
    }
}
