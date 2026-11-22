# Native rewrite: Kotlin Compose Multiplatform

Status: design, drafted 2026-11-22; not applied. Supersedes the Node/TypeScript architecture in
CLAUDE.md, the scaffold of scaffold-v1.md and the whole of release-v1.md.

## Why

A new constraint (the developer, 2026-11-22): porreca must run on the **desktop and on an Android
smartphone**, and the phone must work **on its own**, away from the home LAN, with no desktop server.

The Node design cannot meet it:

- Android has no Node runtime that users can be asked to install.
- A browser page or PWA on the phone cannot reach CCRL, TCEC, CCC or `ccrl.live`: they send no CORS
  headers. Only a native app (or a server in the middle, excluded above) can.
- Background polling and notifications on Android need native services (WorkManager, foreground
  services, notification channels).

Kotlin Compose Multiplatform (CMP) was chosen over a shared TypeScript core with a Capacitor shell
(the developer, 2026-11-22): native apps with native UX, no browser and no WebView, one Kotlin
codebase for Android and desktop. The repository is still a scaffold, so the switch costs almost
nothing now.

## Goals and scope

Decided by the developer, 2026-11-22. porreca is a **radar, not a viewer**: it finds when watched
engines play and sends the user to the official broadcaster.

Why this narrow: porreca relies on interfaces that can change at any time, and an embedded board
showing the broadcasters' games would compete with them and could annoy them. Sending users to the
official viewer brings broadcasters traffic instead of taking it. Reading only who plays whom, and
where, also uses the most stable part of each feed and the fewest requests.

1. **Watch list:** a user-set list of engine names (exact or substring), not a single engine.
2. **Live sources:** `ccrl.live` and custom `node-tlcv` servers, TCEC, CCC, Lichess (community
   engine broadcasts and bot accounts' live games), Myracle Broadcast instances.
3. **Live alerts**, each linking to the official viewer:
   - **event entry:** a watched engine first appears in a tournament, schedule or league;
   - **game start:** a new pairing with a watched engine;
   - **result:** that game ends (1-0, 1/2-1/2, 0-1).
4. **Main screen:** the watched engines (playing now: opponent, event, "Open viewer"), the
   broadcaster directory (each source up or down, its current event,
   linking to it), the alert history, and Settings.

**Non-goals**, beyond engines only, no telemetry and no paid APIs:

- No embedded board, move list, clocks or engine telemetry (depth, score, PV): viewing happens on
  the broadcaster's site.
- No PGN download or archiving.
- **No rating lists** (the developer, 2026-11-22): CCRL publishes about once a week, so there is
  little to monitor, and Lichess bot ratings move after every game, so watching them is expensive
  in requests and noisy in alerts. CCRL, CEGT, SPCC and Lichess ratings are visited directly. This
  also drops the original goal of catching games from offline testers who never stream.

## Audience and distribution

Decided by the developer, 2026-11-22:

- **Targets: Android and Windows only.** No macOS: it cannot be tested without Mac hardware, and
  untested builds would carry bugs nobody finds. No Linux for now. No iOS.
- **Roadmap in three stages:**
  1. **For the developer.** porreca is built for the developer's own use until the developer is
     satisfied with it.
  2. **Public.** The repository goes public and is announced on the CCRL forum and TalkChess (and
     any other engine community that fits). Enthusiasts clone and build it; GitHub Releases
     (phase 4) may follow.
  3. **Stores, maybe.** Google Play and the Microsoft Store only if the community welcomes the
     project. Not planned now: store review delays fixes for broadcaster breakages, and Play
     requires 12 testers for 14 days before a first release.
- Until stage 3, no store work of any kind; nothing in the code should make it harder later
  (no Google Play Services, no proprietary libraries).

- **Testers are CCRL testers and engine developers, never friends and family** (the developer,
  2026-11-22). This holds for any early-access group, and for Google Play's 12-tester closed test
  should the store ever be reconsidered: testers must be people who actually follow engine games.
- **Android sideloading policy.** Google announced (August 2025) that apps on certified Android
  devices must come from identity-verified developers, even outside Play, rolling out from
  September 2026 in a few countries and worldwide from 2027, with a limited free hobbyist account
  and an "advanced flow" for installing unverified apps. ADB installs were said to stay exempt.
  Building from source and installing over USB is the path least exposed to it; check the
  current state of the policy before any APK release.

Consequences:

- No signing keys in CI, no MSIX, no privacy policy or store forms, no tester recruiting.
- The build instructions in the README are the product's install page and must stay short and
  correct.
- Because a fix is a `git pull` and a rebuild away, no remote endpoint manifest is needed: endpoints
  stay in the code.

## What carries over unchanged

- Name and the engines-only, no-telemetry, no-paid-API non-goals.
- The broadcaster table (minus PGN download, telemetry and the `ratings` row), the "never scrape
  viewer HTML" rule, and the wire-format inspection before each adapter.
- Politeness: `User-Agent: porreca/<version>`, `ETag` / `If-Modified-Since`, `304` handling.
- Dedup key for a live pairing `(source_id, round, white, black)`. New: event entry `(source_id, event, engine)`;
  result `(source_id, round, white, black, result)`.
- License (AGPL-3.0-or-later with the 7(e) term), CalVer `YY.M.N`, the logo and its Cburnett
  attribution, `.gitattributes`, the `claude/` organization, the secrets rules.

## What goes away

- Node, npm, TypeScript, `node:sqlite`, `node-notifier`, `socket.io-client` (JS), chessground,
  chess.js.
- The terminal UI and the localhost web cockpit, with its routes, SSE and default-browser launch.
  The desktop app replaces both. No CLI.
- Node SEA executables, the release workflow and the MSI (release-v1.md).
- From the original goals: the embedded live board (`/board/:source_id`), Cburnett pieces in the
  app, move lists, clocks, depth/score/WDL/PV, PGN auto-save, the `ratings` adapter and the `/ratings` page. The
  logo keeps its Cburnett pieces.

## Targets

| Target | Form | Min version |
| ----- | ----- | ----- |
| Android | App installed from a local build, phone first (tablet works, not tuned) | API 31 (Android 12, 2021), decided by the developer 2026-11-22 for simpler code |
| Windows | Desktop app run from the build (`run`, or a self-contained app folder with its own runtime) | Windows 10 |

## Toolchain

- **JDK: Java 25**, the latest LTS (the developer, 2026-11-22), **pinned by Gradle, not by mise**:
  - the Gradle daemon runs on the JDK named in `gradle/gradle-daemon-jvm.properties` (generated by
    `./gradlew updateDaemonJvm`);
  - the code compiles with `jvmToolchain(25)`;
  - the Foojay toolchain resolver (`org.gradle.toolchains.foojay-resolver-convention` in
    `settings.gradle.kts`) downloads that JDK when it is missing.

  The JDK on the machine never matters: any Java 17+ only starts the `./gradlew` launcher. The
  same build therefore runs unchanged from Git Bash, from Android Studio and in CI. Java 25 is
  also the runtime bundled into the Windows app folder. The Android target compiles to
  `jvmTarget = 17`, since Android's dexer does not accept Java 25 class files. If phase 0 finds
  that a tool rejects 25, fall back to 21 and tell the developer.
- **mise:** no longer pins anything once Node goes; `mise.toml` is removed in phase 0 (it can return
  if a tool ever needs pinning).
- **Gradle** through the committed wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/`); the wrapper
  is the pin.
- **Gradle settings** (`gradle.properties`): daemon heap raised to `-Xmx4g` (the default is too
  small for Android builds), configuration cache and build cache on.
- **Versions** of Kotlin, Compose Multiplatform, the Android Gradle Plugin and every library in one
  version catalog, `gradle/libs.versions.toml`. Bumped deliberately, never as a side effect.
- **Android SDK:** installed by the developer (Android Studio's SDK Manager or the command-line
  tools); `local.properties` (gitignored) points to it, and `platform-tools` on `PATH` gives `adb`
  in Git Bash. In CI, the runner's preinstalled SDK.
- **Phone setup notes** for the README: some phones' security features block USB debugging until
  switched off; `INSTALL_FAILED_UPDATE_INCOMPATIBLE` means the installed copy carries another
  signature (`adb uninstall` it first, losing its data).
- **Workflow** (the developer, 2026-11-22): every build runs from **Git Bash** through `./gradlew`,
  with the Gradle-pinned JDK. Debugging happens on a **real phone** (USB, or ADB over Wi-Fi), with
  `adb logcat` for logs; no emulator. VS Code stays the editor. Android Studio is optional and
  occasional (installing the SDK, a breakpoint debugger when logs are not enough); it runs on its
  own bundled JDK, so no system-wide Java is needed.

## Building and installing (what the README will say)

- **Windows:** `./gradlew :desktopApp:run` to run it; `./gradlew :desktopApp:createDistributable`
  for a self-contained folder (app plus bundled Java runtime) that runs without a JDK installed.
- **Android:** enable USB debugging on the phone, connect it, `./gradlew :androidApp:installDebug`.
- **Signing on Android:** Android only installs signed apps, and an update must carry the same
  signature as the installed app. The default debug key is per machine, so building on a second
  computer would force an uninstall (and lose the app's data). Decided (the developer,
  2026-11-22): an **optional personal key**. Each builder may make one key, kept outside the
  repository (or in the gitignored `data/`) and named in `local.properties`; the build uses it
  when present and the debug key otherwise. Never committed; backed up by its owner. The same key
  signs a future GitHub Releases APK (phase 4).

## Module layout

```
porreca/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties            # porreca.version = YY.M.N
├── gradle/
│   ├── libs.versions.toml
│   ├── gradle-daemon-jvm.properties   # JDK 25 for the daemon
│   └── wrapper/
├── gradlew, gradlew.bat
├── core/                        # KMP library, no Compose, no platform UI
│   └── src/
│       ├── commonMain/kotlin/   # models, adapters, engine matching, dedup
│       ├── commonTest/kotlin/   # parser, matching and dedup tests
│       ├── androidMain/kotlin/  # platform pieces: DB driver, HTTP engine, Socket.IO
│       └── jvmMain/kotlin/      # same, for Windows
├── ui/                          # CMP library: theme, screens, view models
│   └── src/{commonMain,androidMain,jvmMain}/
├── androidApp/                  # Android application: Activity, WorkManager, services, manifest
└── desktopApp/                  # Windows application: main(), window, tray
```

Android Gradle Plugin 9 shapes this: the Kotlin Multiplatform plugin cannot share a module with
`com.android.application`, so the Android app is its own module (`androidApp`, plugin
`com.android.application`, with AGP's built-in Kotlin, no `kotlin.android` plugin), and `core/`
and `ui/` use `com.android.kotlin.multiplatform.library`, with the Android target configured in
`kotlin { android { ... } }` (formerly `androidLibrary`, now deprecated) (namespace, `compileSdk`, `minSdk = 31`). Package
`io.github.<owner>.porreca` (owner to fill in phase 0); module namespaces must be unique
(`...porreca.core`, `...porreca.ui`).

The CLAUDE.md modularity rule maps directly: parsers in `core/adapters`, matching and dedup
in `core/`, rendering in `ui/` and the two app modules. `core/` never depends on `ui/`.

The desktop target stays the generic JVM one: nothing in it should be Windows-only beyond paths and
notifications, so Linux can return later cheaply.

## Libraries (candidates, licenses to verify against AGPL compatibility)

| Need | Candidate | Notes |
| ----- | ----- | ----- |
| HTTP | Ktor client (Apache-2.0), OkHttp engine on Android, Java/CIO on desktop | Conditional requests done by hand, validators stored in the DB |
| JSON | kotlinx.serialization (Apache-2.0) | |
| Async | kotlinx.coroutines (Apache-2.0) | Flows feed the UI |
| Socket.IO (`tlcv`) | `socket.io-client-java` (MIT) | JVM, so fine on both targets but not in `commonMain`: behind an interface, implemented in `androidMain` / `jvmMain`. Check that node-tlcv speaks a protocol version it supports |
| Database | SQLDelight (Apache-2.0): Android driver; JDBC + `sqlite-jdbc` on desktop | `sqlite-jdbc` ships prebuilt native libraries inside its jar; nothing to compile |
| PGN headers | Own small reader in `commonMain` for tag pairs only (`White`, `Black`, `Event`, `Round`, `Result`) | Where a feed is PGN (TCEC `live.pgn`, Lichess streams); moves are skipped, no chess rules needed |
| Settings | SQLDelight table, or multiplatform-settings (Apache-2.0) | |
| Android background | AndroidX WorkManager (Apache-2.0) | |
| Navigation / view models | Compose Multiplatform's lifecycle and navigation libraries | Check their current stable state |

Every dependency goes into NOTICE when added.

## Storage

One SQLite database per install:

- Android: the app's private database directory (`Context.getDatabasePath`).
- Windows: `%LOCALAPPDATA%\porreca`; running from the repository (`run`) uses the gitignored
  `data/` instead, so development never touches the installed app's data.

Tables (first cut): `sources`, `watched_engines`, `pairings` (key, event, status, result, viewer
URL), `alerts` (dedup keys, text, link, time), `http_cache` (URL, ETag, Last-Modified), `settings`. Schema migrations through SQLDelight's
`.sqm` files from day one. The alert history is pruned by age (setting).

## Background behaviour

### Android

- **Background checks for live games** (the developer, 2026-11-22), through a periodic
  WorkManager job: Android wakes porreca briefly, it checks, notifies, and stops. No
  server of any kind, paid or borrowed (GitHub Actions included), so no push (FCM, ntfy).
  - **Live job:** every 15 minutes (Android's floor), checking each live source's pairing and
    schedule data for watched engines (event entries, new games, results). Engine games last
    hours, so an alert delayed by the interval or by Doze still catches the game. For
    `ccrl.live`, an HTTP status endpoint if one exists, otherwise a short Socket.IO connection
    inside the job that reads the current pairing and disconnects: decided when the wire format is
    inspected.
  - Network-connected constraint. Interval in Settings.
  - Known limits: Doze delays jobs on an idle phone; "Force stop" cancels them; some manufacturers
    (Xiaomi, Huawei, sometimes Samsung) kill background work unless the app is exempted from
    battery optimization. The Settings screen explains this and links to the system setting.
- **App open:** opening porreca runs the check at once; while it stays in the foreground the
  live check repeats (proposal: every 2 minutes). No permanent foreground service.
- **Notifications:** channels "Events", "Games" and "Results", so each kind can be silenced in
  Android's settings; the `POST_NOTIFICATIONS` runtime
  permission (Android 13+) asked at first launch with an explanation.
- **Battery:** no wake locks of our own; Doze defers jobs and that is accepted.

### Windows

- Polls while the app runs. Closing the window minimizes to the tray (setting, default on); "Quit"
  in the tray menu stops it.
- Notifications through the Compose tray API (backed by AWT `SystemTray`), **limitations accepted
  for now** (the developer, 2026-11-22): no channels or buttons, basic click handling, silenced by
  Focus Assist, and delivered only while porreca runs. The label: Windows names these legacy
  notifications after the sending program, so `:desktopApp:run` shows the Java runtime's name
  (`java.exe`), while `createDistributable` runs through jpackage's `porreca.exe` launcher, whose
  version resource names porreca: probably labelled correctly without an MSI. Verify on Windows 10
  and 11 in phase 1.
- **Requirement: the notification header reads "porreca"** (the developer, 2026-11-22) in a
  `createDistributable` build; basic buttons and click handling are fine. A wrong header in
  development runs (`:desktopApp:run`) is accepted. If the launcher alone does not give the right
  header, the identity registration below moves into phase 1.
- **An MSI would not change this:** jpackage's MSI adds a Start menu shortcut without an
  AppUserModelID, so the notifications stay the legacy kind. Only replacing the Windows notifier
  (below) changes them, and nothing in `core/` or `ui/` depends on which notifier is used.
- **Fallback for the header:** real Windows toasts without an MSI. porreca registers its own
  identity on first run (`HKCU\Software\Classes\AppUserModelId\<id>` with name and icon, or a
  Start menu shortcut carrying the ID; no admin rights) and calls
  `SetCurrentProcessExplicitAppUserModelID`; clicks are handled in-process, since porreca notifies
  only while running. The cost is calling WinRT from the JVM (JNA, a small native helper, or a
  maintained library if one exists); a spike first. The registry key would outlive a deleted
  folder, so Settings would offer to remove it.
- Platform-neutral alerts: `core/` decides an alert is due (kind, text, link, dedup) and each app
  module's notifier turns it into an OS notification.
- Optional "start at login": later.

## UI

Material 3, light and dark following the system. Screens:

1. **Home:**
   - **Watched engines:** for each, playing now (opponent, event, source, "Open viewer") or not,
     and the events it is entered in.
   - **Broadcasters:** every source, up or down (or "format changed?"), its current event, linking
     to the broadcaster.
2. **Alerts:** history of event entries, game starts and results, each with its link.
3. **Settings:** watched engines (exact or substring), source toggles, custom `node-tlcv` /
   Myracle URLs, check intervals, notifications, battery-optimization help (Android).

Every link opens the system browser (an intent on Android, `Desktop.browse` on Windows): the only
time a browser appears. Tapping a notification opens its link directly.

Phone: bottom navigation. Windows: navigation rail.

**Logo / icons:** Android adaptive icon (foreground and background layers) and a Windows `.ico`,
derived from `logo-*-small.svg`. The SVGs stay the source; how the rasters are produced (committed
script, or generated once and committed) is decided in phase 0.

## Broadcaster breakage

Feeds change without notice; porreca must notice first and break gracefully.

- **Contract tests:** a scheduled GitHub Actions workflow (daily) fetches each live endpoint once
  and runs the parsers on the real payload; a format change fails the run and GitHub e-mails the
  developer. One request per source per day stays polite. Kept separate from `ci.yml`, so a
  broadcaster outage never blocks a pull request.
- **Isolation:** each adapter fails on its own. A parse error marks that source "unavailable" in
  the directory, with the error in a details view; no crash, no false alert, the other sources keep
  working.
- **Fix path:** a commit to `main`; users `git pull` and rebuild.

## Versioning

- `YY.M.N` stays the single version, written once in `gradle.properties` (`porreca.version`).
- Android `versionName` = `YY.M.N`; `versionCode` = `YY * 10000 + M * 100 + N` (for example
  `26.11.0` gives `261100`), monotonic while `N` stays below 100. Android refuses to install a
  lower `versionCode` over a higher one, so the bump matters even without a store.
- With no MSI any more, the original reason for this shape is gone; the scheme stays because it is
  simple and already in use. CLAUDE.md's *Versioning* paragraph to be reworded.

## CI

`ci.yml` rewritten, same triggers (pull requests into `main`, pushes to `main`), one
`windows-latest` job:

- `actions/setup-java` (any Java 17+ to start the wrapper; Gradle fetches Java 25 itself),
  `gradle/actions/setup-gradle` for caching.
- `./gradlew check` (core and ui tests on the JVM, desktop compilation).
- `./gradlew :androidApp:assembleDebug` and the Android lint.
- Instrumented Android tests: none at first; unit tests carry the logic.

Plus the scheduled contract-test workflow above.

## Phases

0. **Teardown and skeleton.** Remove the Node scaffold and `mise.toml`, pin the JDK in Gradle, add the Gradle wrapper and the
   four modules, an empty "porreca" window on Windows and an empty screen on the phone, CI green.
   Update CLAUDE.md, README and TODO. Archive release-v1.md.
1. **First slice:** `tlcv` adapter on `ccrl.live` (live payloads inspected first), watch list,
   SQLite dedup, the live WorkManager job, a game-start notification on both platforms that opens
   the official viewer, and its contract test.
2. **Home and alerts:** the watched-engine and broadcaster sections, the alert history, results.
3. **Other broadcasters:** TCEC, CCC, Lichess, Myracle (hosts still unverified, see TODO.md), each
   with event-entry, start and result detection and its contract test.
4. **GitHub Releases (optional, later):** a manual `workflow_dispatch` build, always a draft, the
   tag created on publish at the build's SHA (kept from release-v1.md). Windows: a zip of the
   self-contained folder (`porreca.exe` launcher and bundled runtime), or an installer `.exe` /
   `.msi` built with WiX; unsigned, SmartScreen explained in the README. Android: an APK signed
   with one personal key made once, kept out of the repository and backed up (losing it forces
   users to uninstall and lose their data), installable directly or through Obtainium. The APK
   depends on Google's developer verification policy: review it when this phase is planned.

Each phase gets its own doc in `active/` before it is applied, as now.

**Testing order** (the developer, 2026-11-22): every phase writes the code for both Windows and
Android, but is verified on Windows only. Testing on the phone comes at the end, in one dedicated
pass before going public. CI still compiles and lints the Android app on every push, so it never
silently stops building. Accepted risk: Android-only code (WorkManager job, notification channels,
the permission prompt, signing) is untested until that pass; it stays small and behind the
platform seams, so problems found there stay local.

## Teardown (phase 0)

Removed (commands given to the developer, who runs them): `package.json`, `package-lock.json`,
`tsconfig.json`, `src/` (only `smoke.test.ts` today), `node_modules/`.

Also removed: `mise.toml` (nothing left to pin).

Changed: `.gitignore` (Gradle `build/`, `.gradle/`,
`local.properties`, `.idea/` as decided, `*.jks` / `*.keystore`), `.gitattributes` (`gradlew` LF,
`gradlew.bat` CRLF, `*.jar` binary), `.vscode/settings.json` (check what is Node-specific),
`.github/workflows/ci.yml`.

Moved: release-v1.md to `archived/` with "superseded, see native-rewrite.md". scaffold-v1.md stays
in `done/`: it was done, and is history.

### CLAUDE.md sections to rewrite

- *Project Overview*: audience (the developer first, then people who build from source), no
  stores; *Versioning* reworded (no MSI).
- *Core Goals* and *Explicit Non-Goals*: rewritten from *Goals and scope* above (radar, not
  viewer; no board, no PGN archiving, no rating lists).
- *Target Data Sources*: the table without PGN download and engine telemetry.
- *Tech Stack & Architecture*: Kotlin, CMP, the libraries above, the two app modules; Android and
  Windows instead of the three-OS matrix.
- *Development Environment*: JDK pinned by Gradle (daemon criteria, toolchain, Foojay), mise
  dropped, Gradle wrapper, Android SDK; the "ships to Windows,
  Linux, and macOS" point and the Node-only points dropped.
- *User Interfaces*: the three screens instead of the CLI and localhost routes.
- *Repository Structure*: the module tree above.
- *Engineering Conventions* 5 and 7: "no native dependencies for end users" restated (nothing to
  compile, prebuilt libraries in jars allowed); tests in `commonTest`; contract tests.
- *Visual Identity*: icons derived for Android and Windows; the "web cockpit's CSS" switching
  replaced by the app theme.
- *Licensing*: dependency examples (Ktor, SQLDelight, ...) instead of chessground; Cburnett
  attribution only for the logo.

## Open questions

None left; every question above was answered by the developer on 2026-11-22.

## To verify before applying

- Current stable versions, re-checked on the official sources (Maven Central, Google's Maven,
  services.gradle.org, the GitHub releases pages) when phase 0 is applied. A known-good set as of
  late October 2026, with Java 25 and an Android build: Kotlin 2.4.20, Compose Multiplatform
  1.12.x, Compose Material 3 1.9.0 (versioned apart from Compose), AGP 9.5.0, Gradle 9.8.0,
  `compileSdk` 37, Ktor 3.6.0, sqlite-jdbc 3.54.1.0. Newer patches (Gradle 9.9.x, CMP 1.12.2)
  reported since.
- `socket.io-client-java` against node-tlcv's Socket.IO version.
- Compose tray notifications on Windows 10 and 11.
- `sqlite-jdbc` inside a `createDistributable` folder on Windows.
- License of every library listed.
