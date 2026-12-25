# Alfiere

<div align="center">

<br>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="logo/logo-dark-large.svg">
  <img src="logo/logo-light-large.svg" alt="Alfiere's logo: the head of a white chess bishop, its mitre cut by a diagonal slit" width="160">
</picture>

<br>
<br>

</div>

**Alfiere** is a radar for computer chess engines: it tells you when the engines you follow
start a game, and sends you to the broadcaster's own viewer to follow it. It is a
native app for Windows and Android, written in Kotlin with Compose Multiplatform.

**Status:** a personal app, written by its author for an intended audience of one. It works on
Windows and Android. There are no releases and no support: if you want it, build it yourself.

## What it does

- **Your watch list:** the engines you follow, by name or part of it: "Fattorini" finds every
  version, "Fattorini 1.2" only that one (and any name containing it).
- **What they are doing now:** one row per engine and event, either playing ("vs" the opponent,
  with a button to watch the game) or off the board between games, with a button to the event.
- **A notification for each new opponent:** when a check finds an engine you follow playing a
  new opponent in an event, one notification pops up, whether Alfiere is open or not, naming the
  engines on your list that are playing now ("Coda, Fattorini"). More games in a row between the
  same two engines do not notify again. As games end it is updated silently, and
  it goes away when none is left. Nothing else notifies, and a game shorter than the time
  between two checks can be missed. Clicking it opens Alfiere on its Radar screen.
- **Sources:** CCRL's `ccrl.live`, Myracle Broadcast (`myracle.cc`) and TCEC (`tcec-chess.com`).
  Not Chess.com's CCC: Chess.com's terms forbid automated access outside its public API, which
  has no CCC data.
- **In the background, with nothing left running:** every 15 minutes, on Android through the
  system's job scheduler and on Windows through Task Scheduler, whether Alfiere is open or
  closed; otherwise only when you ask: "Check now" on Windows, pulling the list down on Android.
  A broadcaster that asks Alfiere to slow down (HTTP 429 or 503) is left alone for as long as it
  asks.

Alfiere is a radar, not a viewer: it shows no board, follows no single game and saves nothing,
and leaves watching to the broadcasters who do the work of running the events. It is for computer chess alone, sends no
telemetry, needs no paid service or server, and talks only to the broadcasters it is set to watch,
saying who it is and honouring their caching.

## Building Alfiere

There are no prebuilt downloads: Alfiere is built from this repository. You need Git and any Java
17 or later to start the build; Gradle downloads the exact JDK Alfiere uses by itself.

On Windows, from Git Bash in the repository:

```bash
./gradlew :desktopApp:run
```

or, for a folder with `alfiere.exe` and its own Java runtime, which runs without Java installed:

```bash
./gradlew :desktopApp:createDistributable
```

The folder is `desktopApp/build/compose/binaries/main/app/alfiere`. Only `alfiere.exe` checks in
the background: when started, it creates a Task Scheduler task named
`io.github.cigizeta.alfiere.dev` for your user (no administrator rights) and registers its
notifications and its links under the same name in your part of the registry. Both ways are
development builds: they keep their data in the repository's `data/` folder, and their window and
notifications read "Alfiere (dev)", so they never mix with an installed Alfiere.

For the installer, a per-user MSI (no administrator rights, removed cleanly from Windows
Settings), you also need [WiX](https://wixtoolset.org) v7, installed with the .NET SDK's
`dotnet tool install --global wix`. WiX v7 asks you to accept its Open Source Maintenance Fee
EULA once (`wix eula accept wix7`); read it first, it is free for most open source use. The
installer's dialogs need WiX's UI extension, added once with
`wix extension add -g WixToolset.UI.wixext/7.0.1` (the version matching `wix --version`). Then:

```bash
./gradlew -Palfiere.release :desktopApp:packageReleaseMsi
```

The MSI is in `desktopApp/build/release/msi`. It installs Alfiere into
`%LOCALAPPDATA%\Programs\alfiere`, with a Start menu entry; the installed Alfiere keeps its data
in `%LOCALAPPDATA%\io.github.cigizeta.alfiere`, which uninstalling leaves in place.

On Android (version 12 or later), you also need the Android SDK (Android Studio's SDK Manager
installs it) and USB debugging turned on in the phone's developer options. With the phone
connected:

```bash
./gradlew :androidApp:installDebug
```

Some phones have a security setting that blocks USB debugging until it is turned off. If the
install fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, the Alfiere already on the phone was signed
by another computer's key: uninstall it first (its settings are lost), or use the same personal key
on every computer, named in `local.properties`.

## About the name

*Alfiere* is Italian for the chess bishop. A bishop never sees the whole board, only the squares
of its own colour, and it misses nothing on them. Alfiere works the same way: it watches only the
engines on your list, often just your own, and leaves the rest of the board to others.

## License

Copyright (C) 2026-2027 Calogero Zarba

This program is free software: you can redistribute it and/or modify it
under the terms of version 3 only of the GNU Affero General Public License
as published by the Free Software Foundation (`AGPL-3.0-only`).

This program is distributed in the hope that it will be useful, but
WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Affero General Public
License for more details: the full text is in `LICENSE`.

As an additional term under section 7(e) of the license, no right is granted to use the name
"Alfiere" or its logo (the files in `logo/`, and the `ic_launcher*` and `ic_notification*` files
in `androidApp/`) for a modified version. Forks are welcome, under another name and without the
logo: the apps' names, their icons and the `User-Agent` they send included.
Unmodified copies of this repository may of course keep both.
