# Release v1

Superseded, see native-rewrite.md (2026-11-22: Node and SEA executables replaced by Kotlin Compose
Multiplatform for Windows and Android; its draft-release decisions live on in that doc's
optional GitHub Releases phase).

Status: design, agreed 2026-11-21; not applied. Building releases waits until porreca does something
worth downloading, probably after the first `tlcv` slice.

## Goal

Two GitHub Actions workflows: one that checks every pull request into `main` and every push to
`main`, and one, started by hand, that builds unsigned executables for every platform and creates a
draft GitHub Release for the developer to publish.

## Decisions

- **No signing, ever** (the developer, 2026-11-21). Executables are unsigned on every platform; the
  README explains SmartScreen (Windows) and Gatekeeper (macOS). CCRL testers already run unsigned
  engine `.exe` files.
- **No npm publishing** (the developer, 2026-11-21). porreca is an application, not a library. npm
  stays the package manager; `package.json` keeps `"private": true` for good.
- **Always a draft** (the developer, 2026-11-21). The release workflow has no way to publish; the
  developer checks the draft on GitHub and publishes it by hand.
- **All platforms** (the developer, 2026-11-21), unsigned.
- **Tests run on pull requests too**, not only the typecheck (the developer, 2026-11-21).
- **CI never commits.** The developer bumps the version in `package.json` through an ordinary pull
  request; the release workflow only creates a draft (and, on publish, its tag).
- **Built in Actions, not locally.** Unlike Fattorini, porreca ships no file too large for the
  repository (Fattorini's NNUE), so every platform can build on its own GitHub runner.

## Workflow 1: `ci.yml` (exists)

- Triggers: `pull_request` into `main`, and `push` to `main` (which is what a merge does).
- Matrix: `windows-latest`, `ubuntu-latest`, `macos-latest`, `fail-fast: false`.
- Steps: checkout, `jdx/mise-action` (Node from `mise.toml`), `npm ci`, `npm run typecheck`,
  `npm test`.

Already in place; nothing to change. Possible later additions, not decided: `paths-ignore` for
documentation-only changes, and a `concurrency` group that cancels superseded runs.

Requiring the check before merging is a ruleset on `main`: free for public repositories, not
enforced on private ones under GitHub's free plan. Set up once the repository is public.

## Workflow 2: `release.yml` (manual)

Trigger: `workflow_dispatch` only, run on `main`. Optional input `dry-run` (build everything, create
nothing), for testing the workflow itself.

1. **Record the commit.** Take the SHA the run started on; every later step uses that SHA, never the
   branch name.
2. **Check the version.** Read `version` from `package.json` and fail unless:
   - it has the `YY.M.N` shape, with no leading zeros;
   - `YY.M` is the current year and month (UTC);
   - no tag `v<version>` and no release with that name exists yet.
3. **Verify.** `npm ci`, `npm run typecheck`, `npm test`, as in `ci.yml`.
4. **Build** one executable per platform, each on its own runner (see *Platforms* and
   *Executables*).
5. **Package.** Windows as `porreca-<version>-windows-<arch>.zip`; Linux and macOS as `.tar.gz`,
   which keeps the executable bit that a bare download loses.
6. **Checksums.** One `SHA256SUMS` file over every archive.
7. **Provenance.** `actions/attest-build-provenance`: a signed statement that GitHub built each
   archive from this commit, at no cost.
8. **Draft.** `gh release create v<version> --draft --target <sha>` with every archive and
   `SHA256SUMS` attached.

### Why the tag is created on publish, at the build's SHA

A draft records a target for its future tag; GitHub creates the tag when the draft is published.
With the target set to the exact SHA (not `main`), the tag lands on the commit the executables were
built from, even if `main` has moved on since. A discarded draft leaves no stray tag behind.

### Hardening

- Permissions: `contents: write` (and `id-token: write`, `attestations: write` for provenance) on
  `release.yml` only; `ci.yml` stays read-only.
- Actions pinned by commit SHA in `release.yml`, with the version in a comment.

### Release notes

Written by the developer in the draft before publishing. Generated notes from pull request titles or
a `CHANGELOG.md`: decided later.

## Platforms

| Platform | Runner |
| ----- | ----- |
| Windows x64 | `windows-latest` |
| Windows arm64 | `windows-11-arm` |
| Linux x64 | `ubuntu-latest` |
| Linux arm64 | `ubuntu-24.04-arm` |
| macOS arm64 | `macos-latest` |
| macOS x64 | GitHub's Intel macOS runner (name to check) |

## Executables

Node's single executable applications (SEA): the Node runtime and porreca in one file per platform,
so users need no Node install. porreca suits it: no native modules, and `node:sqlite` is built in.

- SEA takes one JavaScript file, so releases (only) bundle `src/` with **esbuild**. Development keeps
  running `.ts` directly, with no build step.
- The web cockpit's files (`public/`, chessground, chess.js, Cburnett pieces, logo) are embedded as
  SEA assets; `src/web/assets.ts` reads them from the executable instead of the disk.
- The same esbuild settles the backlog's frontend bundler question.
- macOS executables get the free ad hoc signature (`codesign --sign -`) that Apple Silicon requires
  to run anything; this is not code signing in the paid sense, and Gatekeeper still warns.

## Runtime UX (minimum)

1. porreca runs in a **visible terminal**, never hidden. Double-clicking opens one on Windows and
   macOS; on Linux users start it from a terminal.
2. The **first line** printed, as soon as the server listens, is the address:
   `porreca <version> -- cockpit at http://127.0.0.1:<port>`. Most terminals make it clickable.
3. Then porreca **opens the default browser** on that address, as a convenience only: `explorer.exe`
   on Windows, `open` on macOS, `xdg-open` on Linux, launched without a shell. On failure it prints
   one line and keeps running. `--no-browser` skips it.
4. The terminal stays open while porreca runs (followed games, alerts). Closing it or Ctrl+C stops
   porreca cleanly. Closing the browser tab does not.

Server rules:

- Listen on `127.0.0.1` only.
- A fixed default port, so bookmarks keep working; `--port` overrides it. If the port is taken by
  something else, exit with a clear message instead of picking another.
- If porreca itself already holds the port (detected through an `/api/health` endpoint), open the
  browser on the running instance and exit.

## Data folder

An executable cannot count on writing next to itself (after an MSI install it sits in `Program
Files`), so a release uses the per-user data folder:

- Windows: `%LOCALAPPDATA%\porreca`
- macOS: `~/Library/Application Support/porreca`
- Linux: `$XDG_DATA_HOME/porreca`, falling back to `~/.local/share/porreca`

Running from source keeps the repository's `data/`. `--data-dir` overrides either.

## Open questions (verify before applying)

- **SEA on Node 26:** the exact build command (`node --build-sea` or the older
  `postject` route), the executable size, and whether `node:sqlite` runs inside one without
  warnings.
- **SEA assets:** embedding `public/` and reading it back, on all platforms.
- **Intel macOS:** the current runner name and how long GitHub keeps it, and whether Node 26 still
  ships official macOS x64 builds. If either fails, macOS x64 is dropped and the developer told.
- **arm64 runners:** whether `windows-11-arm` and `ubuntu-24.04-arm` are free, or available at all,
  while the repository is private.
- **Draft target:** that GitHub really tags the `--target` SHA when a draft is published, not the
  branch head. Test with `dry-run` off on a throwaway version, then delete the release and tag.
- **`node-notifier` inside SEA:** it runs bundled programs (`snoretoast.exe`, `terminal-notifier.app`)
  that cannot run from inside the executable. Either extract them to the data folder on first run,
  or replace `node-notifier` with each system's own tool (`notify-send`, `osascript`, a PowerShell
  toast). A small experiment decides; CLAUDE.md names `node-notifier` and would change with it.
- **MSI:** later and separate, on top of the Windows executable. The reason `YY.M.N` exists.
