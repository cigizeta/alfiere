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

porreca watches computer chess for you: live engine games and rating lists, from the terminal or
from a page on `localhost`. It is written in TypeScript by Calogero Zarba, first to follow the
author's engine [Fattorini](https://github.com/cigizeta/fattorini), and is named after Giorgio Porreca
(below), who spent his career bringing chess games to their readers.

**Status:** early design. Nothing runs yet, and nothing below is a promise until the first release.

## What it does

- **One radar for every broadcaster:** the live engine games on `ccrl.live` and other `node-tlcv`
  servers, Myracle Broadcast instances, TCEC, Chess.com's CCC and Lichess Broadcasts, in one place,
  with a link to each official viewer.
- **Rating lists:** a notice when an engine's Elo, rank or game count changes on CCRL, CEGT, SPCC or
  Lichess. This also catches the games of testers who never stream.
- **Two views:** the terminal, and a local web page with a live board, rating history and settings.
- **Engine telemetry:** depth, score (centipawns or WDL) and principal variation as the moves come.
- **One alert per event:** one desktop or browser notification for each new pairing or rating
  change, never two; finished games can be saved as PGN.

porreca is for computer chess alone: it does not follow human games. It sends no telemetry, needs no
paid service, and talks only to the broadcasters and rating lists it is set to watch, saying who it
is and honouring their caching.

## Running porreca

There is no release yet. porreca will need Node.js 26 or later, on Windows, Linux or macOS, with
nothing to compile.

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
another name and without the logo: the command's name, its `User-Agent` and the web cockpit's
favicon included. Unmodified copies of this repository and of its releases may of course keep both.
