# Skeleton -- v1

Status: applied 2026-11-22. Verified on Windows by the developer: `check`, `:desktopApp:run`,
`createDistributable` (its `porreca.exe` runs on the bundled runtime) and
`:androidApp:assembleDebug` all pass, with Java 25 (no fallback needed). The first CI run, on pull
request #1, passed on the Windows runner in 7m57s from a cold cache (Gradle, Temurin 25 and every
dependency downloaded). CI then made on demand only (the developer, 2026-11-22): nearly 8 minutes
for checks that already run locally, at double-rate Windows minutes on a private
repository. Its trigger is `workflow_dispatch`; push and pull request triggers return when the
repository goes public.

Notes from the first run:

- Gradle 9.6 deprecated `by tasks.registering`; `tasks.register(...)` instead.
- The KMP Android block is now `android { }`; `androidLibrary { }` is deprecated.
- Without `withHostTest {}`, AGP warns that `commonTest` exists but Android host tests are off.
- `Configuration.setVisible(boolean)`, deprecated for Gradle 11, comes from the Compose
  Multiplatform plugin, not from porreca's scripts; left until a plugin release fixes it.
- Java 25 warns when Skiko loads its native library; the desktop app runs with
  `--enable-native-access=ALL-UNNAMED`. Phase 0 of native-rewrite.md.

## Goal

The Node scaffold replaced by an empty Kotlin Compose Multiplatform project that builds from Git
Bash: a window titled "porreca" on Windows, an Android APK that builds (installed on the phone
only in the final Android pass), one test passing, CI green. No features: no adapters, no database, no notifications, no WorkManager.

## Decisions

- **Package:** `io.github.cigizeta.porreca`, from the repository's GitHub owner (already public in
  the README). Android `applicationId` and the app's `namespace` the same; library namespaces
  `io.github.cigizeta.porreca.core` and `io.github.cigizeta.porreca.ui`.
- **Version:** `version=26.11.0` in `gradle.properties`, the single source. Still November, so no
  bump. Android `versionCode` computed from it (`YY * 10000 + M * 100 + N`); a build fails on a
  version that does not match `YY.M.N` without leading zeros.
- **SDK levels:** `minSdk = 31`; `compileSdk` and `targetSdk` the newest stable platform AGP
  supports (37 expected), installed through the SDK Manager.
- **Desktop module:** `org.jetbrains.kotlin.jvm` with the Compose plugin (`src/main/kotlin`), not
  KMP: it has one target.
- **Icons:** not in this phase. Android shows the default icon, Windows the default window icon.
  The adaptive icon and `.ico` from `logo-*-small.svg` get their own small doc.
- **Signing:** the optional personal key is wired in now (read from `local.properties` when present,
  debug key otherwise), since adding it after the first install would force an uninstall.

## Step 1: versions (Claude, before writing any file)

Check each on its official source and record the result here, with the date:

| Item | Source | Candidate |
| ----- | ----- | ----- |
| Gradle | services.gradle.org | 9.9.2 |
| Kotlin (and the Compose compiler plugin, same version) | Maven Central, Kotlin GitHub releases | 2.4.20 or 2.4.21 |
| Compose Multiplatform | Compose Multiplatform GitHub releases | 1.12.2 |
| Compose Material 3 (versioned apart) | Maven Central | 1.9.x |
| Android Gradle Plugin | Google's Maven, AGP release notes | 9.5.x |
| `androidx.activity:activity-compose` | Google's Maven | latest stable |
| Foojay resolver convention plugin | Gradle Plugin Portal | latest |
| Compatibility of the set | Kotlin's AGP and Gradle compatibility table, the CMP compatibility page | |

Only stable releases. If AGP's minimum Gradle or Kotlin's supported AGP range rules out a
candidate, take the newest set that fits and say so.

### Result (checked 2026-11-22)

| Item | Chosen | Evidence |
| ----- | ----- | ----- |
| Gradle | 9.9.2 | docs.gradle.org/current release notes, gradle.org/releases (19 November 2026; 9.9.1 and 9.9.2 are security patches) |
| Kotlin and Compose compiler plugin | 2.4.21 | kotlinlang.org release page, JetBrains/kotlin GitHub release (8 October 2026) |
| Compose Multiplatform | 1.12.2 | kotlinlang.org "What's new in Compose Multiplatform 1.12.2"; its own Kotlin example uses 2.4.21 |
| Compose Material 3 | 1.9.0 | the stable `org.jetbrains.compose.material3` line; the 1.12.0-alpha03 that CMP 1.12.2 mentions is not stable |
| Android Gradle Plugin | 9.5.0 | AGP 9.5.0 release notes (October 2026): minimum and default Gradle 9.6.0, maximum API 37. No official 9.5.1 found |
| `compileSdk` / `targetSdk` | 37 | AGP 9.5's maximum |
| `androidx.activity:activity-compose` | 1.13.0 | AndroidX versions table (September 2026); confirmed on Google's Maven at first build |
| Foojay resolver convention | 1.0.0 | to confirm on the Gradle Plugin Portal at first build |

**Outside Kotlin's tested range:** Kotlin's multiplatform compatibility guide lists, for 2.4.20 and
2.4.21, Gradle 7.6.3 to 9.7.0 and AGP 8.5.2 to 9.3.1. Gradle 9.9.2 and AGP 9.5.0 are newer than
that; the guide says newer versions can be used, and Kotlin 2.4.20 with Gradle 9.8.0 and AGP 9.5.0
is known to build an Android app with Java 25. Chosen anyway, for Gradle's security patches and
AGP's API 37. **Fallback** if the first build fails on a version clash: Gradle 9.7.x, AGP 9.3.1,
the rest unchanged, all inside the tested range.

## Step 2: teardown (the developer runs the commands)

`git rm` for `package.json`, `package-lock.json`, `tsconfig.json`, `src/smoke.test.ts` and
`mise.toml`; `rm -rf node_modules`; `git mv` of release-v1.md into `archived/`. Exact commands
given at that moment, one block each.

## Step 3: files (Claude, each Write or Edit approved by the developer)

Root:

- `settings.gradle.kts`: `rootProject.name = "porreca"`; plugin repositories (Gradle Plugin
  Portal, Maven Central, Google); the Foojay resolver convention plugin; dependency repositories
  (Maven Central, Google) with `FAIL_ON_PROJECT_REPOS`; includes `:core`, `:ui`, `:androidApp`,
  `:desktopApp`.
- `build.gradle.kts`: every plugin with `apply false`.
- `gradle.properties`: `org.gradle.jvmargs=-Xmx4g -Dfile.encoding=UTF-8`, configuration cache and
  build cache on, `android.useAndroidX=true`, `version=26.11.0`.
- `gradle/libs.versions.toml`: the versions of step 1, libraries and plugins.

`core/` (`kotlinMultiplatform` + `com.android.kotlin.multiplatform.library`):

- `jvmToolchain(25)`, `jvm()`, `android { namespace; compileSdk; minSdk = 31; withHostTest {} }`
  with `jvmTarget = 17` for Android (`androidLibrary` is the deprecated name of that block; the host
  tests run `commonTest` for the Android compilation too).
- `commonMain`: `Porreca.kt` holding the app name and version (the version read from Gradle
  through a generated constant, so the future `User-Agent` and the UI share it).
- `commonTest`: one test checking the version's `YY.M.N` shape.

`ui/` (the same two plugins plus Compose and the Compose compiler):

- depends on `:core`; Compose runtime, foundation, Material 3.
- `commonMain`: `App()`, a Material 3 theme following the system's light or dark, with "porreca"
  and the version centered.

`desktopApp/`:

- `jvmToolchain(25)`; depends on `:ui` and `compose.desktop.currentOs`.
- `Main.kt`: `application { Window(title = "porreca") { App() } }`.
- `compose.desktop.application`: `mainClass`, `nativeDistributions` with `packageName = "porreca"`
  and `packageVersion` from `version` (no target formats needed for `createDistributable`).
- The `run` task sets a system property pointing at the repository's `data/`; nothing reads it yet.

`androidApp/` (`com.android.application` + Compose compiler, AGP's built-in Kotlin):

- `namespace`, `applicationId`, `minSdk = 31`, `compileSdk`, `targetSdk`, `versionName`,
  `versionCode`; Java and Kotlin target 17.
- Signing: a `personal` config built from `local.properties` keys (`porreca.keystore`,
  `porreca.keystore.password`, `porreca.key.alias`, `porreca.key.password`) when all are present,
  used by the debug build; otherwise the default debug key.
- `AndroidManifest.xml`: one launcher activity, label "porreca". No permissions yet.
- `MainActivity.kt`: `ComponentActivity` with `setContent { App() }`.

Repository files:

- `.gitignore`: Gradle `build/` and `.gradle/`, `.kotlin/`, `local.properties`, `.idea/`,
  `*.iml`, `*.jks`, `*.keystore`; the Node and npm entries removed; the `data/` comment updated
  (no saved PGNs).
- `.gitattributes`: `gradlew` LF, `*.jar` binary (`gradlew.bat` is already covered by `*.bat`).
- `.vscode/settings.json`: the two `typescript.*` entries removed.
- `.github/workflows/ci.yml`: one `windows-latest` job: checkout, `actions/setup-java` (Temurin 21,
  enough to start the wrapper), `gradle/actions/setup-gradle`, `./gradlew check
  :androidApp:assembleDebug :androidApp:lintDebug`. Action versions checked at that moment.
- `CLAUDE.md`: the sections listed in native-rewrite.md, plus *Build and run* commands.
- `README.md`: the description from *Goals and scope*, a *Building porreca* section (requirements,
  Windows, Android, phone setup notes), the Fattorini link and the license kept.
- `claude/TODO.md`: updated to the new phases.
- release-v1.md, once moved: a first line "Superseded, see native-rewrite.md."

## Step 4: wrapper and daemon JDK (the developer runs the commands)

- Generate the wrapper with a Gradle run through mise, without installing Gradle:
  `mise exec gradle@<version> -- gradle wrapper --gradle-version <version>`.
- Pin the daemon JDK: `./gradlew updateDaemonJvm --jvm-version=25`, which writes
  `gradle/gradle-daemon-jvm.properties`.
- `local.properties` with `sdk.dir` pointing at the Android SDK (gitignored, never shown in
  conversation or files).

## Step 5: verification (the developer runs, Claude reads the output)

- `./gradlew check` passes.
- `./gradlew :desktopApp:run` opens the "porreca" window.
- `./gradlew :desktopApp:createDistributable`, then the `porreca.exe` it produces starts without
  any JDK on `PATH`.
- `./gradlew :androidApp:assembleDebug` builds an APK. Installing it on the phone waits for the
  final Android pass (native-rewrite.md, *Testing order*).
- CI green on the pull request.
- Java 25: if any step fails because of it, fall back to 21 (daemon criteria and toolchain) and
  record why.

## Out of scope

Adapters, database, notifications, WorkManager, tray, settings, navigation, icons, contract-test
workflow, releases.
