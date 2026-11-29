# release-v2: the first public release, with no store

Agreed with the developer on 2026-11-29. Supersedes the release notes scattered in TODO.md
(zip, then MSI); release-v1.md stays archived.

## Goal

A GitHub release, `26.12.0` at the earliest (any December change bumps the version), from which
people install alfiere on Windows, Android phones and Android tablets without any store and
without building it. No deadline (the developer, 2026-11-29): it ships when everything below is
verified, tablets included.

## What the release contains

| For | File | Built by |
|---|---|---|
| Windows | `alfiere-<version>.msi` | `./gradlew -Palfiere.release :desktopApp:packageReleaseMsi` (msi-v1.md) |
| Android phones and tablets | `alfiere-<version>.apk` | an Android release build, to write |
| Everyone | the SHA-256 of each file, in the release notes | `sha256sum` in Git Bash |

One APK serves phones and tablets: the layout is chosen at runtime (phones portrait only,
tablets free, content at most 600 sp wide).

## Decisions

- **Version:** `26.12.0` or later, never `26.11.x`.
- **Android release build:** the build type `release`, application id `io.github.cigizeta.alfiere`
  and label "alfiere" (the debug build keeps `.dev` and "alfiere (dev)"), signed with the
  developer's personal key.
- **No code shrinking** (R8 off, the developer, 2026-11-29): the app is small, and shrinking can
  break the reflection that the HTTP and JSON libraries use.
- **Signing:** Windows unsigned, as before (SmartScreen: "More info", "Run anyway"). Android
  signed with a personal key created locally for free; no store, no account. The key and its
  passwords live only in `local.properties` and the keystore file, both outside Git.
- **Tablets block the release** (the developer, 2026-11-29): they must be verified, with a tablet
  emulator on the second machine, since no tablet is at hand.
- **No store** of any kind, as CLAUDE.md says.

## Steps

1. **Android release build** (`androidApp/build.gradle.kts`): signing config `personal` for the
   release type too; the build fails with a clear message if the key is missing from
   `local.properties`, instead of producing an unsigned APK. A task copying the signed APK to
   `androidApp/build/release/alfiere-<version>.apk`.
2. **The key, once:** the developer creates it with `keytool` (in any JDK, Android Studio's
   included), names it in `local.properties`, and **backs it up** (the keystore file and its
   passwords) somewhere safe outside the repository. A lost key means no update can ever install
   over the published alfiere: users would have to uninstall it and lose their watch list. If the
   debug builds already use a personal key, the same key serves.
3. **README:** an "Installing alfiere" section before "Building alfiere": the MSI (and
   SmartScreen), the APK ("install unknown apps" for the browser or file manager, once), how to
   check the SHA-256, and how to uninstall. Building stays as the alternative.
4. **Open checks** before the release:
   - Phone: background notification (one, tap opens Radar, Close dismisses), none while open,
     icons (launcher, themed, notification), dark mode, the keyboard over the Settings field.
   - Windows (msi-v1.md): toasts from release and dev side by side; same-version reinstall keeps
     the task; a fresh MSI with the current UI.
   - Tablet: emulator, both orientations; Radar, Settings, notifications.
   - The release APK itself on the phone: installs beside the dev build, its own data and
     notifications, updates over itself.
5. **Going public** (TODO.md): tell the broadcasters what alfiere reads; make the repository
   public (a release on a private repository is invisible); restore CI's push and pull request
   triggers.
6. **Publish:** bump `version` to the release's, build both files, compute the hashes, create the
   GitHub release `v<version>` with both files and the notes. Then the announcement (CCRL forum,
   TalkChess).

## Verification of the release itself

On a clean Windows user account and on the phone with no alfiere installed: download from the
release page, check the SHA-256, install, add an engine, see Radar fill, wait for one background
notification.
