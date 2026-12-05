import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

// versionCode from the CalVer version YY.M.N: YY * 10000 + M * 100 + N, so 26.11.0 is 261100.
// Android refuses to install a lower versionCode over a higher one, so it must only grow.
val calVer = Regex("""([1-9]\d)\.([1-9]|1[0-2])\.(0|[1-9]\d?)""")
val (calYear, calMonth, calRelease) =
    (calVer.matchEntire(project.version.toString()) ?: error("version ${project.version} is not YY.M.N"))
        .destructured

// An optional personal signing key, named in the gitignored local.properties. Android installs an
// update only over an app signed with the same key, and the default debug key differs per
// computer; a personal key lets several computers update the same installed app.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) file.inputStream().use { load(it) }
}
val keystorePath: String? = localProperties.getProperty("alfiere.keystore")
val keystorePassword: String? = localProperties.getProperty("alfiere.keystore.password")
val keyAlias: String? = localProperties.getProperty("alfiere.key.alias")
val keyPassword: String? = localProperties.getProperty("alfiere.key.password")
val hasPersonalKey = listOf(keystorePath, keystorePassword, keyAlias, keyPassword).all { it != null }

android {
    namespace = "io.github.cigizeta.alfiere"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "io.github.cigizeta.alfiere"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionName = project.version.toString()
        versionCode = calYear.toInt() * 10000 + calMonth.toInt() * 100 + calRelease.toInt()
        manifestPlaceholders["appLabel"] = "Alfiere"
    }

    signingConfigs {
        if (hasPersonalKey) {
            create("personal") {
                storeFile = rootProject.file(keystorePath!!)
                storePassword = keystorePassword
                this.keyAlias = keyAlias
                this.keyPassword = keyPassword
            }
        }
    }

    buildTypes {
        // A debug build is its own app, as on Windows: its own id, data and notifications, and
        // the name "Alfiere (dev)" in the launcher, the notifications and Settings, so it can sit
        // beside a release and is never mistaken for one.
        debug {
            applicationIdSuffix = ".dev"
            manifestPlaceholders["appLabel"] = "Alfiere (dev)"
            if (hasPersonalKey) signingConfig = signingConfigs.getByName("personal")
        }
    }

    // Android's dexer does not accept Java 25 class files.
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":ui"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.work.runtime)
}
