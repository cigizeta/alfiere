# msi-v1: a per-user MSI, and a dev identity apart from the release

Agreed with the developer on 2026-11-29. Replaces the "zipped folder, no MSI" release plan of
2026-11-24 in TODO.md.

## Why

- Releases ship as an MSI built with our own WiX source, not as a zipped exe folder. Compose's
  `packageMsi` cannot run anything on uninstall; our own `.wxs` can, so the background task and
  registry entries go when alfiere is removed from Windows Settings.
- The dev build and the installed release must be told apart, in notifications above all. Today
  both claim one AUMID, one URL scheme and one task name, so a dev start would repoint the
  installed copy's scheme and task at the dev exe.

## Decisions

| | Release (MSI) | Dev (`run`, `createDistributable`) |
|---|---|---|
| Identity (AUMID, scheme, task) | `io.github.cigizeta.alfiere` | `io.github.cigizeta.alfiere.dev` |
| Toast header, window title | alfiere | alfiere (dev) |
| Data | `%LOCALAPPDATA%\io.github.cigizeta.alfiere` | the repository's `data/` |
| Icon | the logo | the same logo |

- **Channel:** a JVM property `alfiere.channel=dev`, set by the build next to `alfiere.dataDir`.
  Absent means release, the safe default for anything shipped.
- **Release builds** only with `-Palfiere.release`: it drops both dev properties and writes the
  distributable to `desktopApp/build/release/` instead of `build/compose/binaries/`, so a dev
  folder is never mistaken for a release one. `packageReleaseMsi` refuses to run without it.
- **WiX v7** (7.0.1 first used, 2026-11-29), the .NET global tool
  (`dotnet tool install --global wix`, after the .NET SDK), needed only by whoever builds a
  release; cloning and building still needs only `./gradlew`. v7 requires accepting its Open
  Source Maintenance Fee EULA: the fee applies only to revenue-generating use above US$10,000 a
  year, and nothing limits the MSIs built. Each builder accepts it once on their own machine
  (`wix eula accept wix7`); the build never passes `-acceptEula`, which would accept it for them.
- **Per-user** (`Scope="perUser"`), into `%LOCALAPPDATA%\Programs\alfiere`, no admin rights.
- **One Start menu shortcut** at the top level, no folder (the developer, 2026-11-29: a publisher
  folder says nothing and no store is planned), carrying the AUMID.
- **Registry:** the MSI owns the AUMID key (the shortcut component's key path), so Windows removes
  it on uninstall. alfiere still writes the key, its icon and the URL scheme at every start, as
  before.
- **Uninstall:** a deferred custom action runs `alfiere.exe --uninstall` before the files go, on a
  real removal only (not during an upgrade), deleting the task and the registry entries. Its
  failure is ignored: a left task would run a missing exe, harmless.
- **Dialogs** (the developer, 2026-11-29, after a first install ran silently): WiX's UI
  extension, Welcome, Ready, progress, Finish with a ticked "Launch alfiere" (the task is created
  at alfiere's first start). No license page (the AGPL is not an end-user agreement), no folder
  choice. Needs `wix extension add -g WixToolset.UI.wixext/<wix version>` once per builder.
- **Data is kept** on uninstall, so a reinstall keeps the watch list.
- **Upgrades:** a fixed `UpgradeCode`, `MajorUpgrade`, same-version reinstalls allowed. CalVer
  `YY.M.N` is a valid MSI version.
- **Unsigned**, as before: SmartScreen applies to the MSI as it did to the zip.
- `--uninstall` leaves the README: it is the MSI's business now.

## Steps (Windows)

1. `desktopApp/.../Channel.kt`: the identity and display name from `alfiere.channel`.
2. `Identity.kt`, `Task.kt`, `Toast.kt`, `Main.kt`: use the channel's identity and name.
3. `desktopApp/build.gradle.kts`: the `alfiere.release` property, the release output folder, and
   `packageReleaseMsi` running `wix.exe build`.
4. `desktopApp/msi/alfiere.wxs`: the package.
5. README, CLAUDE.md, TODO.md.

## Verification

0. The release MSI builds (2026-11-29, WiX 7.0.1). Done. A first, dialog-less install worked,
   and its uninstall from Settings removed the task, the AUMID and scheme keys and the program
   folder, keeping the data folder. Done (2026-11-29). The reinstall with the dialogs (Welcome,
   Ready, progress, Finish launching alfiere) works. Done (2026-11-29). Left: steps 4 (both
   toasts, seen with the next real event) and 5 (same-version reinstall keeps the task).
1. `./gradlew check`.
2. `./gradlew :desktopApp:run`: the window title reads "alfiere (dev)"; a background toast from
   the dev exe reads "alfiere (dev)".
3. `./gradlew -Palfiere.release :desktopApp:packageReleaseMsi`, install the MSI from Explorer:
   no UAC prompt, a Start menu entry "alfiere", opening it creates the task
   `io.github.cigizeta.alfiere` next to the dev's `io.github.cigizeta.alfiere.dev`.
4. Both installed: toasts headed "alfiere" and "alfiere (dev)", each click opening its own copy.
5. Reinstall the same MSI: the task survives.
6. Uninstall from Settings: the task, the AUMID key and the scheme key are gone; the dev ones and
   `%LOCALAPPDATA%\io.github.cigizeta.alfiere` stay.

## Later: Android, in the phone pass

The same split, cheaply: in `androidApp`, the debug build type gets `applicationIdSuffix = ".dev"`
and an app label "alfiere (dev)" (a debug `res/values/strings.xml` overriding `app_name`), so the
launcher, the notification's app name and Settings tell it apart, and a debug and a release build
can sit side by side. The notification channel id stays "Events": channels belong to the
application id, so they never collide. Changing the id makes the next debug install a new app
(the current debug install's settings are not carried over).
