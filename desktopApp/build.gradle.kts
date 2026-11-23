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

// During development every build keeps its data in the repository's gitignored data/ folder:
// `run` and the packaged porreca.exe (and so its background task) share one database. Without
// this property the app would use %LOCALAPPDATA%\porreca, which is meant for releases only.
val devDataDir: String = rootProject.layout.projectDirectory.dir("data").asFile.absolutePath

compose.desktop {
    application {
        mainClass = "io.github.cigizeta.porreca.desktop.MainKt"
        // Skiko, Compose's renderer, loads native code; Java 25 warns unless that is allowed, and
        // a future release will refuse.
        jvmArgs += listOf("--enable-native-access=ALL-UNNAMED", "-Dporreca.dataDir=$devDataDir")

        nativeDistributions {
            packageName = "porreca"
            // The bundled runtime holds only the Java modules listed here and Compose's own:
            // java.sql for the SQLite driver, java.net.http for Ktor's Java engine. `run` uses
            // the full JDK, so a missing module shows up only in the packaged app.
            modules("java.sql", "java.net.http")
            packageVersion = project.version.toString()
            // Written into porreca.exe's version resource, which Windows shows as the header of
            // the app's notifications.
            description = "porreca"
        }
    }
}
