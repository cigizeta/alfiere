// A build-time tool, never shipped: renders the logo's SVGs into the raster icons Windows needs
// (alfiere.ico, window PNGs), so the SVGs stay the only source and no raster file is committed.
// It uses Skia through Compose's desktop runtime, already part of the build: no new dependency.
plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    application
}

kotlin {
    jvmToolchain(25)
}

dependencies {
    implementation(compose.desktop.currentOs)
}

application {
    mainClass = "io.github.cigizeta.alfiere.icongen.MainKt"
    // Skia loads its native library; Java 25 warns unless that is allowed.
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}
