# release-v2: the first public release, with no store

Superseded, see CLAUDE.md (Audience): no releases at all (the developer, 2026-11-29). alfiere is
for the developer alone; work lands on `main` by squash merges, and the repository goes public
as-is. The open checks below (phone, Windows toasts, tablet sanity) still stand, tracked in
TODO.md.

Agreed with the developer on 2026-11-29. Supersedes the release notes scattered in TODO.md
(zip, then MSI); release-v1.md stays archived.

## Goal

A GitHub release, `26.12.0` at the earliest (any December change bumps the version), from which
people install alfiere on Windows without any store and without building it. Android is the
developer's own: in practice only they use it, on their phone, as the debug installation (the
developer, 2026-11-29: no release APK). Anyone else can build it from source, unsupported. No
deadline (the developer, 2026-11-29): it ships when everything below is verified.

## What the release contains

| For | File | Built by |
|---|---|---|
| Windows | `alfiere-<version>.msi` | `./gradlew -Palfiere.release :desktopApp:packageReleaseMsi` (msi-v1.md) |
| Everyone | the SHA-256 of the file, in the release notes | `sha256sum` in Git Bash |

Android: no file in the release. Android users clone the repository and run
`./gradlew :androidApp:installDebug` with their phone or tablet connected. One build serves
phones and tablets: the layout is chosen at runtime (phones portrait only, tablets free, content
at most 600 sp wide).

## Decisions

- **Version:** `26.12.0` or later, never `26.11.x`.
- **No release APK** (the developer, 2026-11-29): no Android release build type, no signing key
  to create or back up, no "install unknown apps" instructions. The debug build (`.dev`,
  "alfiere (dev)") is what Android users install. The optional personal key in
  `local.properties` stays as it is.
- **Signing:** Windows unsigned, as before (SmartScreen: "More info", "Run anyway").
- **Tablets: a sanity check only** (the developer, 2026-11-29): a tablet emulator on the second
  machine, once, both orientations; it does not block the release.
- **No store** of any kind, as CLAUDE.md says.

## Steps

1. **README:** an "Installing alfiere" section before "Building alfiere": the MSI (and
   SmartScreen), how to check the SHA-256, and how to uninstall. For Android, a pointer to
   "Building alfiere" (`installDebug` over USB or ADB over Wi-Fi).
2. **Open checks** before the release:
   - Phone: background notification (one, tap opens Radar, Close dismisses), none while open,
     icons (launcher, themed, notification), dark mode, the keyboard over the Settings field.
   - Windows (msi-v1.md): toasts from release and dev side by side; same-version reinstall keeps
     the task; a fresh MSI with the current UI.
   - Tablet (sanity only, not blocking): emulator, both orientations; Radar, Settings,
     notifications.
3. **Going public** (TODO.md): tell the broadcasters what alfiere reads; make the repository
   public (a release on a private repository is invisible); restore CI's push and pull request
   triggers.
4. **Publish:** bump `version` to the release's, build the MSI, compute its hash, create the
   GitHub release `v<version>` with the file and the notes. Then the announcement (CCRL forum,
   TalkChess).

## Verification of the release itself

On a clean Windows user account: download from the release page, check the SHA-256, install, add
an engine, see Radar fill, wait for one background notification.
