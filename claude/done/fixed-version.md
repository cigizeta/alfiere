# One fixed version: 3.1.4

The developer, 2026-12-18: Alfiere has no releases and no support, so nothing needs telling apart.
CalVer goes; the version is `3.1.4`, forever (after Knuth's TeX, without the convergence).

## Why it works

- Windows: `alfiere.wxs` has `MajorUpgrade AllowSameVersionUpgrades="yes"`, so an MSI of the same
  version replaces the installed one.
- Android: an install over the same `versionCode` is accepted; only a lower one is refused.
- `User-Agent` stays `alfiere/<version>`.

## Changes

1. `gradle.properties`: `version=3.1.4`, comment: one fixed version, never bumped.
2. `androidApp/build.gradle.kts`: drop the CalVer regex and destructuring; `versionCode = 314`,
   with a comment that it never changes.
3. `core/src/commonTest/.../AlfiereTest.kt`: delete (it only checked the CalVer format; the
   developer removes the file, `git rm`).
4. `CLAUDE.md`: the Versioning bullet becomes the fixed version; the tree comment
   `version = YY.M.N` becomes `version = 3.1.4`.

## One-time step

The phone's dev app has `versionCode` 261200, higher than 314: uninstall it once before the first
install of 3.1.4 (its data goes with it).
