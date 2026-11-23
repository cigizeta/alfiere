<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="logo/logo-dark-large.svg">
  <img src="logo/logo-light-large.svg" alt="porreca's logo: the head of a white chess bishop, its mitre cut by a diagonal slit" width="240">
</picture>

<br>

# porreca

<a href="LICENSE"><img src="https://img.shields.io/github/license/cigizeta/porreca?color=009E73&style=for-the-badge" alt="License"></a>

<br>

</div>

porreca is a radar for computer chess engines: it makes sure you never miss an event the engines
you follow are playing in, and sends you to the broadcaster's own viewer to follow it. It is a
native app for Windows and Android, written in Kotlin by Calogero Zarba, first to follow the
author's engine [Fattorini](https://github.com/cigizeta/fattorini), and is named after Giorgio
Porreca (below), who spent his career bringing chess games to their readers.

**Status:** early development. `ccrl.live` works on Windows; the Android app is built but not yet
tested on a phone.

## What it does

- **Your watch list:** the engines you follow, by exact name or part of it.
- **What they are doing now:** one row per engine and event, either playing ("vs" the opponent,
  with a button to watch the game) or off the board between games, with a button to the event.
- **One notification per check:** "Fattorini 1.2 is playing in HobNobbing With Royalty", or "3 new
  events" when several start at once. Never two for the same engine in the same event. Clicking
  it opens porreca; none is shown while porreca is open, since its screen already says it.
- **Sources:** CCRL's `ccrl.live` and Myracle Broadcast (`myracle.cc`); TCEC, Chess.com's CCC and
  Lichess broadcasts later.
- **In the background, with nothing left running:** about once an hour, on Android through the
  system's job scheduler and on Windows through Task Scheduler, also when porreca is closed; every
  five minutes while porreca is on screen.

porreca is a radar, not a viewer: it shows no board, follows no single game and saves nothing, and leaves watching to the
broadcasters who do the work of running the events. It is for computer chess alone, sends no
telemetry, needs no paid service or server, and talks only to the broadcasters it is set to watch,
saying who it is and honouring their caching.

## Building porreca

There are no prebuilt downloads: porreca is built from this repository. You need Git and any Java
17 or later to start the build; Gradle downloads the exact JDK porreca uses by itself.

On Windows, from Git Bash in the repository:

```bash
./gradlew :desktopApp:run
```

or, for a folder with `porreca.exe` and its own Java runtime, which runs without Java installed:

```bash
./gradlew :desktopApp:createDistributable
```

The folder is `desktopApp/build/compose/binaries/main/app/porreca`. Only `porreca.exe` checks in
the background: when started, it creates a Task Scheduler task named `io.github.cigizeta.porreca`
for your user (no administrator rights) and registers its notifications and its links under the
same name in your part of the registry. While porreca is in development, both ways keep their data in the repository's `data/`
folder. To remove the task and the registry entries before deleting porreca:

```bash
./desktopApp/build/compose/binaries/main/app/porreca/porreca.exe --uninstall
```

On Android (version 12 or later), you also need the Android SDK (Android Studio's SDK Manager
installs it) and USB debugging turned on in the phone's developer options. With the phone
connected:

```bash
./gradlew :androidApp:installDebug
```

Some phones have a security setting that blocks USB debugging until it is turned off. If the
install fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, the porreca already on the phone was signed
by another computer's key: uninstall it first (its settings are lost), or use the same personal key
on every computer, named in `local.properties`.

## About the name

Giorgio Porreca ([Wikipedia](https://en.wikipedia.org/wiki/Giorgio_Porreca), 1927-1988) was a
Neapolitan International Master, chess theorist, and editor-in-chief of the Italian chess magazine
*Scacco!* from 1970 to 1988. With [Adriano Chicco](https://en.wikipedia.org/wiki/Adriano_Chicco) he
wrote the *Dizionario enciclopedico degli scacchi*, and he spent his career chronicling tournaments,
analyzing correspondence and over-the-board play, and bringing live games to spectators.

## Acknowledgments

porreca's logo was drawn for it. The earlier logo, kept in `logo/archive/`, has chess pieces
derived from the Cburnett set by Colin M.L. Burnett, under the GPL 2.0 or later and CC BY-SA 3.0.

## License

Copyright (C) 2026 Calogero Zarba

This program is free software: you can redistribute it and/or modify it
under the terms of the GNU Affero General Public License as published by
the Free Software Foundation, either version 3 of the License, or (at your
option) any later version.

This program is distributed in the hope that it will be useful, but
WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY
or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Affero General Public
License for more details: the full text is in `LICENSE`.

As an additional term under section 7(e) of the license, no right is granted to use the name
"porreca" or its logo (the files in `logo/`) for a modified version. Forks are welcome, under
another name and without the logo: the apps' names, their icons and the `User-Agent` they send
included. Unmodified copies of this repository and of its releases may of course keep both.
