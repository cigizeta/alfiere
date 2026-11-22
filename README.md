<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="logo/logo-dark-large.svg">
  <img src="logo/logo-light-large.svg" alt="porreca's logo: two engines as two microchips, a white bishop against a black knight" width="240">
</picture>

<br>

# porreca

<a href="LICENSE"><img src="https://img.shields.io/github/license/cigizeta/porreca?color=009E73&style=for-the-badge" alt="License"></a>

<br>

</div>

porreca is a radar for computer chess engines: it tells you when the engines you follow are
playing, on any of the engine broadcasters, and sends you to the official viewer to watch. It is a
native app for Windows and Android, written in Kotlin by Calogero Zarba, first to follow the
author's engine [Fattorini](https://github.com/cigizeta/fattorini), and is named after Giorgio
Porreca (below), who spent his career bringing chess games to their readers.

**Status:** early development. Nothing useful runs yet.

## What it does

- **Your watch list:** the engines you follow, by exact name or part of it.
- **One radar for every broadcaster:** `ccrl.live` and other `node-tlcv` servers, TCEC, Chess.com's
  CCC, Lichess (engine broadcasts and bot accounts) and Myracle Broadcast instances.
- **One notification per event:** when a watched engine enters an event, when its game starts, and
  when it ends, each linking to the broadcaster's own viewer. Never two for the same thing.
- **In the background on Android:** the phone checks every quarter of an hour or so, also when
  porreca is closed. On Windows, porreca checks while it runs, from the tray.

porreca is a radar, not a viewer: it shows no board and saves no games, and leaves watching to the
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

The chess pieces in porreca's logo are derived from the Cburnett set by Colin M.L. Burnett, under
the GPL 2.0 or later and CC BY-SA 3.0.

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
