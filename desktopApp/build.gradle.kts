plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    jvmToolchain(25)
}

// The build-time icon renderer (the iconGen module), run below; never part of the app.
val iconGen: Configuration = configurations.create("iconGen")

dependencies {
    implementation(project(":ui"))
    implementation(compose.desktop.currentOs)
    iconGen(project(":iconGen"))
}

// During development every build keeps its data in the repository's gitignored data/ folder:
// `run` and the packaged alfiere.exe (and so its background task) share one database. Without
// this property the app would use %LOCALAPPDATA%\io.github.cigizeta.alfiere, for releases only.
// Forward slashes: jpackage writes this into alfiere.exe's .cfg, whose launcher treats
// backslashes as escapes (C:\dev\x\data became the relative C:devxdata). Java accepts either.
val devDataDir: String = rootProject.layout.projectDirectory.dir("data").asFile.absolutePath.replace('\\', '/')

// The raster icons, rendered from logo/'s small SVGs at build time, never committed:
// alfiere.ico (the exe, and the toast through the app's resources) and the window's PNGs.
val logoDir = rootProject.layout.projectDirectory.dir("logo")
val iconsDir = layout.buildDirectory.dir("generated/icons")
val generateIcons = tasks.register<JavaExec>("generateIcons") {
    description = "Renders alfiere's icons from the logo SVGs."
    classpath = iconGen
    mainClass = "io.github.cigizeta.alfiere.icongen.MainKt"
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(25) }
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    inputs.files(logoDir.file("logo-light-small.svg"), logoDir.file("logo-dark-small.svg"))
    outputs.dir(iconsDir)
    // Plain strings: a lambda reading the script's variables would capture the script object,
    // which the configuration cache cannot store.
    args(logoDir.asFile.absolutePath, iconsDir.get().asFile.absolutePath)
}

// The window's PNGs, as classpath resources.
sourceSets.main {
    resources.srcDir(generateIcons)
}

// alfiere.ico among the app's resources (compose.application.resources.dir), for the toast's
// IconUri, which must be a file on disk.
val appResources = layout.buildDirectory.dir("generated/appResources")
val copyAppResources = tasks.register<Copy>("copyAppResources") {
    from(generateIcons) { include("alfiere.ico") }
    into(appResources.map { it.dir("common") })
}

compose.desktop {
    application {
        mainClass = "io.github.cigizeta.alfiere.desktop.MainKt"
        // Skiko, Compose's renderer, loads native code; Java 25 warns unless that is allowed, and
        // a future release will refuse.
        jvmArgs += listOf("--enable-native-access=ALL-UNNAMED", "-Dalfiere.dataDir=$devDataDir")

        nativeDistributions {
            packageName = "alfiere"
            // The bundled runtime holds only the Java modules listed here and Compose's own:
            // java.sql for the SQLite driver, java.net.http for Ktor's Java engine. `run` uses
            // the full JDK, so a missing module shows up only in the packaged app.
            modules("java.sql", "java.net.http")
            packageVersion = project.version.toString()
            // Written into alfiere.exe's version resource, which Windows shows as the header of
            // the app's notifications.
            description = "alfiere"
            appResourcesRootDir.set(appResources)
            windows {
                iconFile.set(iconsDir.map { it.file("alfiere.ico") })
            }
        }
    }
}

// Every task that packages or runs the app needs the icons first.
tasks.matching { it.name.startsWith("prepareAppResources") || it.name == "createDistributable" || it.name == "run" }
    .configureEach { dependsOn(generateIcons, copyAppResources) }
