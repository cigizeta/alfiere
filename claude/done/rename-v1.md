# Rename: porreca to alfiere -- v1

Status: plan, drafted 2026-11-23. The name is decided (the developer, 2026-11-23); this plan
waits for approval.

## The name

**alfiere**, all lowercase. The README's one line on it, in the developer's words:

> alfiere is Italian for the chess bishop, the piece that sees across the whole board.

It matches the logo (logo-v2.md, a bishop head). Chosen over vida, alba, scacchia and girolamo:
easy to spell and type, one meaning in chess, no crowd of unrelated uses.

Check before applying: search GitHub, the app stores and chess sites for "alfiere"; stop if a
known chess tool uses it.

## Why now

Before going public, a rename costs only this repository and the developer's own machine. After,
it would break other people's installs, links and forum posts.

## What changes

Every "porreca" becomes "alfiere"; `io.github.cigizeta.porreca` becomes
`io.github.cigizeta.alfiere`.

- **Repository:** renamed on GitHub (Settings, then the local remote URL); GitHub redirects the
  old address.
- **Gradle:** `rootProject.name`, the Android `applicationId` and `namespace`, the desktop
  package name and the exe's name (`alfiere.exe`).
- **Kotlin packages:** `io.github.cigizeta.porreca.*` to `io.github.cigizeta.alfiere.*`; source
  directories moved to match.
- **Constants:** `Porreca.NAME` (window title, toast header, notifications), the `User-Agent`
  (`alfiere/<version>`), the SQLDelight database name.
- **Windows identities:** task, URL scheme, AppUserModelID, registry keys, the release data
  folder: all `io.github.cigizeta.alfiere`.
- **Docs:** README (title, text, the name line above in place of the Porreca story, the 7(e)
  term's name), CLAUDE.md, logo comments, `claude/` docs that state current facts (history
  stays as written).
- **Logo files:** only their comments; the drawing is unchanged.

## The developer's machine

The old identities would linger after the rename. Before building the renamed app, once:

```
./desktopApp/build/compose/binaries/main/app/porreca/porreca.exe --uninstall
```

That removes the old task and registry keys. The database in `data/` is kept: its file name
changes with the database name, so the plan renames the file rather than losing the watch list.

The Android app is not installed yet, so its new `applicationId` costs nothing.

## Order

1. Search for conflicts.
2. Uninstall the old Windows identities (above).
3. Rename the repository on GitHub and update the remote.
4. Code, build files, constants, identities, in one commit; `check`, `contractTest`,
   `createDistributable`, then a run.
5. Docs in the same commit.
