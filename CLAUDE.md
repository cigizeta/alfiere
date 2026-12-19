# CLAUDE.md

## Project Overview

**Alfiere** (`alfiere`) is an open-source radar for live **computer chess engine** games: it finds when watched
engines play, on any of the engine broadcasters, and sends the user to the official viewer. It is a
native app for **Windows** and **Android**, written in Kotlin with Compose Multiplatform. It was
first built to follow the author's engine, **Fattorini**.

*Alfiere* is Italian for the chess bishop (the developer, 2026-11-23; renamed from "porreca"
before going public). A bishop sees only the squares of its own colour and misses nothing on them;
Alfiere watches only the engines on the user's list, often just their own, and leaves the rest of
the board to others.

* **License:** `AGPL-3.0-only`, never "or later" (the developer, 2026-12-19), with an additional
  term under section 7(e) (the developer, 2026-11-21): no right is granted to use the name
  "Alfiere" or its logo for a modified version. The wording lives in the README's License section; the logo files' comments point to it.
* **Version:** `3.1.4`, fixed forever (the developer, 2026-12-18, after Knuth; CalVer before):
  with no releases, nothing needs telling apart. Written once, as `version` in
  `gradle.properties`; the Android `versionCode` is `314`. Both platforms install a build of the
  same version over the previous one (the MSI through `AllowSameVersionUpgrades`).
* **Name** (the developer, 2026-12-05; all lowercase before): **"Alfiere"**, capitalised, for
  what people read: prose in the README and docs, the window title, the toast header, the
  Start menu entry, the Android launcher label, the installer (`Alfiere.NAME`). **`alfiere`**,
  lowercase, for everything technical: the repository, the package names, `alfiere.exe`, the
  install folder, the `alfiere:` URL scheme, the `User-Agent` (`Alfiere.ID`).
* **Technical names are reverse-domain** (the developer, 2026-11-23): anything global another
  program could also claim (an AppData folder, a Task Scheduler task, a URL scheme, a registry
  key, an AppUserModelID) is `io.github.cigizeta.alfiere`, since Windows resolves no name
  conflicts; "Alfiere" stays for what people read.
* **Audience: the developer alone** (the developer, 2026-11-29). The repository goes public as-is,
  for whoever wants to clone and build it, but Alfiere is not a product: no releases, no
  announcement, no support, no app stores. Work lands on `main` by squash merges only. Wording in
  docs and the README never promises anything to other users.

### Core Goals

**The minimal goal: never miss a game a watched engine plays**, within the pace of the checks
(the developer, 2026-11-22, from events to games on 2026-12-05). Once the user knows a game is
on, they follow it on the broadcaster's site themselves.
Alfiere is a radar, not a viewer: the feeds it reads can change at any time, and showing the
broadcasters' games inside Alfiere would compete with them.

1. **Watch list:** the user's list of engine names, each matched as a case-insensitive substring
   (the developer, 2026-11-29: no exact mode; it could only miss events, and the full name
   already narrows a substring).
2. **A notification when a watched engine starts playing an opponent in an event** (the
   developer, 2026-12-18; before, at every new game): a pairing is its source, its event and the
   two engines, whatever their colours, so their next game is no news, and a renamed event is a
   new event. A pairing off the board at one check and back at a later one notifies again.
   Nothing else notifies: not a game ending, not an engine off the board, not an event starting
   or ending. Missed games (shorter than the gap between checks) are tolerated. The previous
   check's pairings survive restarts (SQLite).
3. **Sources:** CCRL's `ccrl.live`, Myracle Broadcast and TCEC; custom `node-tlcv` servers and
   Lichess broadcasts when someone asks. Not Chess.com's CCC (the developer, 2026-11-24): its
   terms forbid automated access outside its public API, which has no CCC data.
4. **Background checks every 15 minutes, nothing resident** (the developer, 2026-11-29): a
   WorkManager job on Android (its minimum; Doze may space it further), a Task Scheduler task
   (`alfiere.exe --check`) on Windows. Fair for a tool with one user; no schedule-based polling,
   since the feeds publish no future start times and a wrong guess misses an event. Checks go on
   with the screen off (the developer, 2026-12-05): the Windows task runs on battery and catches
   up after sleep without waking the PC; Android asks once for the battery optimisation exemption.
   **No other checks** (the developer, 2026-12-05): none on opening Alfiere or clicking its
   notification, none on a timer while it is on screen; only "Check now" (on Android, pulling
   the Radar down) adds one.

### Explicit Non-Goals

* **No human chess.** Computer chess engines and engine tournaments only.
* **No ETAs or schedules, and no fast polling for blitz** (the developer, 2026-11-22): predicting games needs schedules found only in hand-written
  forum posts, and a game shorter than the gap between checks is let go.
* **No embedded board**, move list, clocks or engine telemetry (depth, score, PV): viewing happens
  on the broadcaster's site.
* **No PGN download or archiving.**
* **No rating lists** (CCRL, CEGT, SPCC, Lichess ratings): CCRL changes about once a week, and
  Lichess ratings are expensive to follow and noisy.
* **No server of any kind**, paid or borrowed (GitHub Actions included), so no push messaging.
* **No telemetry and no paid API dependencies.**

## Tech Stack & Architecture

* **Language:** Kotlin, with **Compose Multiplatform** for the UI (Material 3, light and dark from
  the system). Chosen over a Node/TypeScript core with a WebView shell (the developer, 2026-11-22):
  native apps, no browser, and Android needs a native app anyway (CORS, background work).
* **Targets:** Android (API 31 and up) and Windows. No macOS (it cannot be tested without Mac
  hardware), no Linux for now, no iOS. The desktop code stays generic JVM, so Linux can return
  cheaply.
* **Build:** Gradle through the committed wrapper, with every version in
  `gradle/libs.versions.toml`, bumped deliberately, never as a side effect.
* **JDK:** Java 25, pinned by Gradle, never by the machine: the daemon runs on the JDK in
  `gradle/gradle-daemon-jvm.properties`, the code compiles with `jvmToolchain(25)`, and the Foojay
  resolver downloads that JDK when missing. Any Java 17+ only starts `./gradlew`. The Android
  target compiles to `jvmTarget = 17`, since Android's dexer does not accept Java 25 class files.
* **Planned libraries:** Ktor client (HTTP), kotlinx.serialization, kotlinx.coroutines,
  SQLDelight with SQLite, AndroidX WorkManager.
* **Notifications:** on Android one channel, "Events"; on Windows real WinRT toasts, with
  Alfiere's own AppUserModelID registered per user (no admin rights), so the header reads
  "Alfiere" and a click opens the link after Alfiere has exited.
* **Release and dev identities** (the developer, 2026-11-29): the installed release is
  `io.github.cigizeta.alfiere`, named "Alfiere"; every dev build (`run`, `createDistributable`)
  is `io.github.cigizeta.alfiere.dev`, named "Alfiere (dev)", for its AUMID, URL scheme, task
  and window title, set by the JVM property `alfiere.channel=dev`. Only `-Palfiere.release`
  builds a release. On Android, the same split comes with the phone pass (debug
  `applicationIdSuffix = ".dev"`).
* **Windows releases: a per-user MSI** from our own WiX v7 source (`desktopApp/msi/alfiere.wxs`,
  `./gradlew -Palfiere.release :desktopApp:packageReleaseMsi`), not Compose's `packageMsi`,
  which cannot run `alfiere.exe --uninstall` on removal. Installs into
  `%LOCALAPPDATA%\Programs\alfiere`, one top-level Start menu shortcut (no folder), unsigned;
  uninstall keeps the data folder. WiX is needed only to build a release; each builder accepts
  its OSMF EULA once on their own machine (`wix eula accept wix7`), never the build on their
  behalf. A Windows service was
  rejected: services run in session 0 and cannot notify. `core/` decides that an alert is due and
  each app module's notifier shows it.

## Development Environment

* The developer works on native Windows (not WSL). The shell is **Git Bash**, never PowerShell or
  cmd: every command in a fenced block uses Bash syntax.
* Every build runs from Git Bash through `./gradlew`. VS Code is the editor; Android Studio is
  optional and occasional (installing the SDK, a breakpoint debugger).
* **Android SDK:** installed through Android Studio's SDK Manager or the command-line tools;
  `local.properties` (gitignored) names it, and `platform-tools` on `PATH` gives `adb`.
* **No emulator for everyday work.** Android runs on a real phone, over USB or ADB over Wi-Fi,
  with `adb logcat`; a tablet emulator on a second machine only for a sanity check of
  large-screen layouts (the developer, 2026-11-29). Android is installed as the debug build.
* **Testing order** (the developer, 2026-11-22): every phase writes the code for both platforms
  but is verified on Windows; the phone gets one dedicated pass at the end.
* **CI on demand** (the developer, 2026-11-22): `ci.yml` runs only when started by hand
  (`gh workflow run ci`), since every check also runs locally and Windows minutes count double on
  a private repository. Push and pull request triggers return when the repository goes public.
* Git Bash rewrites arguments that look like Unix paths when calling native Windows programs.
  Prefix the command with `MSYS_NO_PATHCONV=1` when that bites.
* Code that launches processes cannot rely on a shell: give the real executable name, including
  `.exe` on Windows.
* Line endings are governed by `.gitattributes`: shell scripts and `gradlew` always LF, `*.bat`,
  `*.cmd`, `*.ps1` always CRLF, every other text file stored LF and checked out with native endings.
* Developer-local data (SQLite database, real config) lives in the repository's gitignored `data/`.
  **During development every build uses it**, `./gradlew :desktopApp:run` and the packaged
  alfiere.exe alike (and so the background task): one database, never `%LOCALAPPDATA%` (the
  developer, 2026-11-23). `%LOCALAPPDATA%\io.github.cigizeta.alfiere` is for releases only. Committed example configs
  hold placeholders only.

## Build and Run

* Run the Windows app: `./gradlew :desktopApp:run`
* Show the toast with sample games, for layout work: `./gradlew :desktopApp:sampleToast`
* Run the tests: `./gradlew check`
* Self-contained Windows folder (app plus Java runtime): `./gradlew :desktopApp:createDistributable`
* Release MSI (needs WiX v7): `./gradlew -Palfiere.release :desktopApp:packageReleaseMsi`
* Build the Android app: `./gradlew :androidApp:assembleDebug`
* Install it on the connected phone: `./gradlew :androidApp:installDebug`

Android signing: an optional personal key named in `local.properties` (`alfiere.keystore`,
`alfiere.keystore.password`, `alfiere.key.alias`, `alfiere.key.password`), else the debug key. An
update installs only over an app signed with the same key. Keys are never committed.

## Target Data Sources & Adapters

Every engine broadcaster exposes machine-readable endpoints. Adapters must **never** scrape live
viewer HTML/DOM layouts, nor hand-written forum posts, and read only what the radar needs: which
engines are in which running event, and its viewer link.

| Adapter | Target Platforms / Endpoints | Protocol & Purpose |
| ----- | ----- | ----- |
| **`tlcv`** | `https://ccrl.live` and custom `node-tlcv` servers | HTTP JSON, no Socket.IO: `/broadcasts` (every board: `port`, `white`, `black`, `site` = the event), `/broadcasts/{port}/results` (`standings` with engine `name`s); viewer at `/{port}`. |
| **`myracle`** | `https://myracle.cc` (`chessengines.stream` serves the same app; `xyzzy.me.uk` unverified) | HTTP JSON: `/api/overview` (`events[]`: `id`, `title`, `white`, `black`, `soon`, `idle`, `result`, `standings.gauntlets`, `standings.rows[].name`), the feed of its own Tours Overview page; viewer at `/#e={id}`. Never its `events?cid=` stream (moves; makes the client a visitor) nor its PGN downloads. Checked 2026-11-23. |
| **`tcec`** | `https://tcec-chess.com` | Static JSON, conditional requests (`Last-Modified`): `schedule.json` (per game: `White`, `Black`, `Result`, `Start`), `crosstable.json` (`Event`, `Order` = the engines); viewer at `/`, the only link. Never `live.json` (megabytes: every move, FEN and PV). Rate-limits (429). Checked 2026-11-24. |
| **`lichess`** (postponed) | Lichess Broadcast API (`lichess.org/api/broadcast`) | REST / NDJSON for community engine broadcasts; built only when someone names a real one. Not bot accounts: their games are casual, around the clock, per game. |

## User Interfaces

Two screens, the same on both platforms. Phones are portrait only; tablets and unfolded
foldables rotate freely (the developer, 2026-11-29). Content is at most 600 sp wide, centred, so
wide windows and tablets keep the buttons near their text:

* **Radar:** a state, as of the last check, in two lists (the developer, 2026-12-06): "Playing
  now", one row per game, White then Black on two lines after a white or black disc, watched
  engines in the title weight, with a button opening the game; then "Off the board", one row
  per (running event, watched engine) not playing, with a button opening the event. Above the rows, one line per source (the developer, 2026-12-05): "checked at",
  "unreachable at" or "format changed at" a time (the last two in the error colour), "paused
  until" a time, or "not checked yet". Checks run in the background, plus one on request:
  "Check now" beside those lines on Windows, pulling the list down on Android (no button there; the developer,
  2026-12-05). No log on screen.
* **Settings:** watch list, source toggles, custom `node-tlcv` URLs, notifications. No help
  text on any platform (the developer, 2026-11-29). Background checks are
  always on, with no switch (the developer, 2026-11-23).

Every link opens the system browser. **One notification** (the developer, 2026-12-05), each
replacing the previous one: titled "Engines playing now", it lists the watch list's entries
playing now, as typed, each once, alphabetically ("Coda, Fattorini"), and "N engines" from two
up (Android's header, the toast's attribution line). Names, not games, the same on both
platforms (the developer, 2026-12-06): a collapsed Android notification shows one line, and
giving it to one game would privilege an engine the user may not care most about; the platform
cuts the names where room ends, and the games are on the Radar. A new pairing found by an automatic check pops it up; one
found by a check the user asked for ("Check now", a pull) only updates one still showing, never
creating one, since the answer is on the Radar already (the developer, 2026-12-05 and
2026-12-06); games ending update
it silently, and it is removed when none is left, so it never promises a game that is over. A
dismissed one stays dismissed until the next new pairing. It stays until acted on, clicking it
opens Alfiere's Radar screen, and its "Close" button dismisses it. Alfiere is not an inbox:
nothing is marked new or seen.

## Repository Structure

```
alfiere/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties            # version = 3.1.4, Gradle settings
├── gradle/
│   ├── libs.versions.toml
│   ├── gradle-daemon-jvm.properties
│   └── wrapper/
├── gradlew, gradlew.bat
├── CLAUDE.md
├── README.md
├── LICENSE                      # AGPL-3.0-only
├── logo/
│   └── logo-{light,dark}-{large,small}.svg
├── .github/workflows/ci.yml     # Windows runner: tests, desktop and Android builds
├── core/                        # KMP library, no UI: models, adapters, matching, state
│   └── src/{commonMain,commonTest,androidMain,jvmMain}/
├── ui/                          # Compose Multiplatform library: theme, screens, App()
│   └── src/{commonMain,androidMain,jvmMain}/
├── androidApp/                  # Android application: MainActivity, WorkManager, notifier
├── desktopApp/                  # Windows application: main(), window, --check, toasts, task
└── iconGen/                     # build-time tool: renders logo/ into alfiere.ico and PNGs
```

Android Gradle Plugin 9 requires the Android app in its own module (`com.android.application`,
AGP's built-in Kotlin); `core/` and `ui/` use `com.android.kotlin.multiplatform.library`. Package
`io.github.cigizeta.alfiere`.

## Visual Identity & Logo (`logo/`)

* **Files:** four plain SVGs, `logo/logo-{theme}-{size}.svg` (`light` or `dark`, `large` or
  `small`). Light and dark share the drawing exactly; only the `<style>` block differs. No `@media`
  inside any file: switching happens outside (the README's `<picture>`, the apps' theme). Light is
  the default wherever the theme is unknown. Large is for 200 px and up; small (the same drawing with
  a heavier outline) for app icons and anything under about 100 px.
* **Format:** pure, deterministic vector SVG, `viewBox="16 16 224 224"`. Never use raster images or
  system-dependent `<text>` glyphs for pieces. App icons (Android adaptive icon, Windows `.ico`)
  are derived from the small SVGs.
* **Concept** (the developer, 2026-11-23): **the head of a bishop**, its ball and its mitre with
  an open diagonal slit, white (`#f8fafc`) with one outline (`#0f172a` light, `#94a3b8` dark), on
  a transparent background, filling the square's height. Small and large differ only in the
  outline's weight. Drawn by hand for Alfiere on a 45-unit box, tied to no piece set or font. A
  nod to Marco Girolamo Vida, Bishop of Alba, whose *Scacchia Ludus* (1527) sang of chess.
* **Why a head, and nothing else:** the logo must read at 16 px (title bar, taskbar). A whole
  piece, a scene (radar, target, antenna) or any detail inside a shape blurs into something else
  at that size; the earlier two-chip logo (deleted, still in Git history) did. One bold shape,
  cropped to its distinctive part, as a horse-head icon is only the head.
* **Never** proprietary or non-free artwork; any third-party drawing needs a licence compatible
  with `AGPL-3.0-only` and its credit in the README.

## Licensing & Dependency Hygiene

* Source files carry no license header (the developer, 2026-11-21): Alfiere is a solo project, and
  `LICENSE` and the README's License section license it as a whole.
* Only add dependencies with licenses compatible with `AGPL-3.0-only` (MIT, Apache-2.0,
  BSD-2/3-Clause, ISC, GPL/AGPL). Credit them in a `NOTICE` file once there are any.
* No Google Play Services, no proprietary libraries.
* Never rely on external image or font CDNs.

## Engineering Conventions

1. **Safety and approval:** never change repository configuration without explicit confirmation
   (see *No autonomous writes* below).
2. **Modularity:** feed parsers (`core/.../adapters`), matching and state (`core/`) and rendering
   (`ui/`, the app modules) stay strictly decoupled, so a new broadcaster touches no UI code.
   Platform-specific pieces (HTTP engine, database driver, notifier, background job)
   sit behind interfaces in `androidMain`, `jvmMain` or the app modules.
3. **Be polite to community servers:** always send an identifying `User-Agent` (`alfiere/<version>`),
   honor HTTP caching (`ETag`, `If-Modified-Since`, `304 Not Modified`), check slowly (every
   15 minutes in the background, otherwise only on "Check now"), never read move
   streams, and honor pushback: a `429` or `503` pauses that source until its `Retry-After`
   (1 hour without one, clamped to 15 minutes..24 hours), for every check, "Check now" included.
4. **Notify new pairings only:** never pop up for a pairing the previous check already had.
5. **Nothing to compile for users** beyond `./gradlew`: no native code of our own; libraries that
   ship prebuilt native parts inside their jars (`sqlite-jdbc`) are fine.
6. **Inspect live wire formats before writing parsers:** check the current payloads of each
   broadcaster before finalizing its adapter.
7. **Broadcasters break:** each adapter fails alone (its source shows "unavailable", no crash, no
   false alert), and a contract test (`./gradlew :core:contractTest`, run by hand while CI is on
   demand) runs the parsers on the real feeds.
8. **Testing:** unit tests in `commonTest` for feed parsing, engine matching, state changes and
   edge cases: disconnections, partial payloads, renamed events.

## Never Leak Secrets or Sensitive Information

Assume everything committed may become public, forever, history included. **Never write**, to any
file, commit message, issue, pull request, published page or external service:

- **Secrets:** passwords, tokens, API keys, signing keys and their passwords, Lichess or other
  credentials of any kind, even expired or fake-looking ones.
- **Identifying details beyond what the project already names:** IP addresses, MAC addresses,
  e-mail addresses, share names, serial numbers, paths that reveal more than the data root, and
  machine names or anything describing the developer's machines or phone (count, hardware, model,
  age). A machine is named by its role alone, never by its hostname, in files and in conversation
  alike.
- **Personal or household information:** schedules, habits, travel, when the home is empty or a
  machine is off, where the developer works or lives.

Real values (watched private servers, custom broadcaster URLs with IPs, tokens, the SDK path,
signing settings) live only in gitignored local files (`data/`, `local.properties`), with committed
examples holding placeholders. Before writing a file the developer may commit, check it for any of
the above; when in doubt, leave it out and ask. A leak already committed cannot be fixed by a later
commit: say so at once, so the developer can rewrite history and rotate the secret.

The same holds in conversation: Claude never brings any of the above up, not even to quote what it
found; it names the file and line instead. When the developer's message or pasted output carries
some, Claude says so in one line, without repeating it.

## No Autonomous Writes

Bash, PowerShell, NotebookEdit, and Monitor are fully denied to Claude (`.claude/settings.json`),
and therefore Git and Gradle too; every Edit and Write asks first. Claude gives the developer
commands to run instead.

## Fenced Blocks

When the developer should run something themselves, such as a shell command or a commit, put it in
a fenced block so it can be copied. Each command gets its own fenced block: three commands are
three blocks, never one. Commit messages are one line only.

## Design First, Implement Later

Do not rush into implementation. First discuss the design thoroughly, then write the implementation
plan as a document in `claude/active/`, and only then apply it.

## claude/ Organization

The repository has a `claude/` directory (prose, distinct from the `.claude/` harness config),
holding `TODO.md` plus `active/`, `done/`, and `archived/`.

- `active/`: work in progress.
- `done/`: completed, verified work, moved from `active/` as-is, no rename.
- `archived/`: superseded, abandoned or stale docs, moved here as-is with a "superseded, see X"
  note if applicable.

Source code must never reference a `claude/` document (bare filename or path): inline the "why" in
the code instead. Within `claude/`, docs reference each other by bare filename only, since
filenames survive moves between the subdirectories and paths do not.

## No Em Dashes

Never write em dashes or en dashes to any file in this repository, Markdown or otherwise. Write a
double hyphen (--) instead. Ordinary hyphens (-) are fine.
