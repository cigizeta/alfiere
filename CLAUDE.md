# CLAUDE.md

## Project Overview

**`porreca`** is an open-source, cross-platform tool for monitoring, spectating, and chronicling live **computer chess engine** matches and rating lists. It starts as a CLI and also serves a localhost web cockpit. It was first built to follow the author's engine, **Fattorini**, and is intended for public release on TalkChess and the CCRL forum.

Named after Italian International Master, author, and long-time *Scacco!* editor **Giorgio Porreca** (1927-1988).

* **License:** `AGPL-3.0-or-later`, with an additional term under section 7(e) (the developer, 2026-11-21): no right is granted to use the name "porreca" or its logo for a modified version. The wording lives in the README's License section; the logo files' comments point to it.
* **Versioning:** CalVer, `YY.M.N` (the developer, 2026-11-21): two-digit year, unpadded month (npm rejects leading zeros), and `N` counting releases within the month from 0. It is valid semver, so `package.json` takes it as is, and it fits an MSI `ProductVersion` (major and minor at most 255, build at most 65535), which `YYYY` would not. Started at `26.11.0`; the first change in a new month bumps to `YY.M.0`.
* **Name:** `porreca`, all lowercase, for the repository, package name, and CLI binary. Use it in `User-Agent` headers, notifications, and UI text.

### Core Goals

Existing tools such as `ccrl-live-notifier` and Jonathan Gilchrist's TLCS notifier each cover a single server. `porreca` adds four things the ecosystem lacks:

1. **Unified multi-broadcaster live monitoring:** one radar for live engine games across `ccrl.live` / `node-tlcv`, Myracle Broadcast instances, TCEC, Chess.com CCC, and Lichess Broadcasts.
2. **Rating list ingestion alerts:** watches CCRL (40/15, Blitz 2+1, FRC, Chess324), CEGT, SPCC, and Lichess bot ratings for Elo changes (ΔElo), rank shifts, and new games. This also catches games from offline testers who never stream.
3. **Terminal and localhost web UI:** a terminal-first CLI for following games and alerts, plus an optional browser cockpit at `http://localhost:<port>` for configuration, an embedded live board, and rating history.
4. **Deduplicated alerts and PGN archiving:** state is kept in SQLite so each new pairing or rating update fires exactly one notification (OS toast and optional browser notification). Finished live PGNs can be saved locally.

### Explicit Non-Goals

* **No human chess monitoring.** The scope is computer chess engines and engine tournaments only. Human broadcasts (FIDE, DGT, Chess.com human events) bring commercial anti-scraping friction.
* **No telemetry and no paid API dependencies.**

## Tech Stack & Architecture

* **Language and runtime:** TypeScript on **Node.js**: the current Active LTS (v26) for users and development alike (`engines.node` `>=26` in `package.json`; the exact version pinned with mise, see *Development Environment*). `.ts` files run directly through Node's built-in type stripping, with no build step and no `tsx`; `tsc --noEmit` only type-checks, and relative imports name the real `.ts` file. Tests use the built-in `node:test`. It was chosen over Rust and Kotlin Compose Multiplatform for fast HTML/JSON/Socket.IO parser maintenance, native compatibility with `node-tlcv` (`socket.io-client`), no native build step, and easy delivery of a browser UI.
* **Database:** built-in `node:sqlite` (`DatabaseSync`), so there is no `node-gyp` or native compilation.
* **Web server:** a lightweight HTTP/SSE server (`Hono` or `node:http`) serving REST endpoints, Server-Sent Events (`/api/events`), and static frontend assets.
* **Frontend:** framework-free HTML, CSS, and TypeScript. `chessground` and `chess.js` are bundled locally, with no CDN.
* **Notifications:**
  * Backend OS toasts via `node-notifier` (Windows `snoretoast`, Linux `notify-send`, macOS Notification Center).
  * Browser `Notification` API, triggered over SSE while the localhost tab is open.
* **Cross-platform:** primary development is on **Windows**. All code stays platform-agnostic (pure JS/TS and Node built-ins, no native addons). GitHub Actions CI verifies on `windows-latest`, `ubuntu-latest`, and `macos-latest` and handles release packaging.

## Development Environment

* The developer works on native Windows (not WSL). The shell is **Git Bash**, never PowerShell or cmd: every command in a fenced block uses Bash syntax.
* **Toolchain pinning: [mise](https://github.com/jdx/mise)**, not Volta: Volta is unmaintained, and its README recommends mise. The exact Node version (and any other tool) is pinned in a committed `mise.toml` (`[tools]`) at the repository root, the single source of truth for development and CI (`jdx/mise-action`). Do not add a `"volta"` field, `.nvmrc` or `.node-version`. Bump the pin deliberately, not as a side effect.
* Unlike Fattorini, porreca ships to Windows, Linux, and macOS users, so the code itself must not assume Windows.
* Git Bash rewrites arguments that look like Unix paths when calling native Windows programs. Prefix the command with `MSYS_NO_PATHCONV=1` when that bites, or start the quoted argument with a space (`" /flag ..."`), since only an argument starting with `/` is rewritten.
* Code that launches processes cannot rely on a shell: on Windows, `child_process.spawn` needs the real executable name, including `.exe` or `.cmd` (e.g. `npm.cmd`).
* Line endings will be governed by `.gitattributes`: shell scripts always LF, `*.bat`, `*.cmd`, `*.ps1` always CRLF, every other text file stored LF and checked out with native endings.
* Developer-local data (SQLite database, saved PGNs, real config) lives in the repository's gitignored `data/`. Committed example configs hold placeholders only.

## Target Data Sources & Adapters

Every major engine broadcaster exposes stable machine-readable endpoints (live PGN over HTTP or streaming, Socket.IO, or JSON/SSE). Adapters must **never** scrape live viewer HTML/DOM layouts.

| Adapter | Target Platforms / Endpoints | Protocol & Purpose |
| ----- | ----- | ----- |
| **`tlcv`** | `http://ccrl.live` (ports `16061`-`16070`) and custom `node-tlcv` URLs | Socket.IO / HTTP events for active pairings, clocks, moves, official viewer links, and post-game PGN download. |
| **`myracle`** | `https://myracle.cc` (`chessengines.stream`), `https://xyzzy.me.uk`, and custom Myracle Broadcast instances | Polls Myracle Broadcast JSON/SSE endpoints for tournament tabs, live pairings, PGNs, and engine telemetry (depth, nodes, NPS, eval). |
| **`tcec`** | `https://tcec-chess.com` | Static feeds (`live.pgn`, `live.json`, `crosstable.json`) and a direct link to the TCEC viewer. |
| **`ccc`** | `https://www.chess.com/computer-chess-championship` | Public static JSON (`live.json`, `schedule.json`) and live PGN feeds for active CCC games. |
| **`lichess`** | Lichess Broadcast API (`lichess.org/api/broadcast`) and Bot User API (`lichess.org/api/user/{bot}`) | REST / NDJSON live PGN stream (`GET /api/stream/broadcast/round/{roundId}.pgn`) for community engine broadcasts (`fastchess`, etc.) and bot ratings. |
| **`ratings`** | `computerchess.org.uk/ccrl/{4040,404,404FRC,Chess324}/`, `cegt.net`, `sp-cc.de` | Polite polling with `If-Modified-Since` / `ETag`. Diffs `(elo, error_bar, rank, games_played)` against SQLite snapshots. |

## User Interfaces

### CLI

* `porreca` starts the poller, the terminal view, and the localhost server. Flags include `--port` and `--no-browser`.
* The terminal view renders followed games (board, move list, clocks, depth, score/WDL, PV) and the alert feed.

### Localhost Web Routes

* **`/` (Dashboard):**
  * **Active watched games banner:** highlights any watched engine (`Fattorini`, etc.) playing on any broadcaster, with **"Open Official Viewer ↗"** and **"Watch Embedded"** actions.
  * **Live broadcasters directory:** status and current tournament or pairing for every configured broadcaster.
* **`/board/:source_id` (Embedded Live Board):** local `chessground` + `chess.js` board with Cburnett pieces, synced via SSE, with move list, clocks, depth, score, PV, and a prominent **"Open in Official Viewer ↗"** link.
* **`/ratings` (Rating & Game-Count Tracker):** current Elo, rank, and total games across CCRL/CEGT/SPCC/Lichess, plus a changelog of rating and game-count deltas.
* **`/settings` (Configuration):** watched engine patterns (exact or substring), built-in broadcaster toggles, custom `node-tlcv` / Myracle Broadcast URLs, poll intervals, OS/browser notification toggles, and the PGN auto-save directory.

## Repository Structure (Planned)

```
porreca/
├── package.json
├── tsconfig.json
├── CLAUDE.md
├── README.md
├── LICENSE                      # AGPL-3.0-or-later
├── NOTICE                       # Third-party attributions (Cburnett, chessground, …)
├── logo/
│   └── logo-{light,dark}-{large,small}.svg  # Dual-IC Bishop vs. Knight logo (Cburnett vectors)
├── .github/
│   └── workflows/
│       └── ci.yml               # Windows, Linux, macOS test & build matrix
├── src/
│   ├── index.ts                 # CLI entry point (--port, --no-browser), DB init, startup
│   ├── db.ts                    # node:sqlite schema & queries (engines, sources, games, ratings)
│   ├── types.ts                 # LiveGame, RatingSnapshot, SourceConfig, AlertEvent models
│   ├── notify.ts                # node-notifier wrapper, SSE dispatcher, deduplication
│   ├── poller.ts                # Scheduler for live & rating adapters
│   ├── state/                   # Board / clock / evaluation state reducers
│   ├── tui/                     # Terminal rendering
│   ├── web/
│   │   ├── server.ts            # HTTP router, REST API, SSE /api/events
│   │   └── assets.ts            # Serves bundled frontend and logo.svg
│   └── adapters/
│       ├── tlcv.ts
│       ├── myracle.ts
│       ├── tcec.ts
│       ├── ccc.ts
│       ├── lichess.ts
│       └── ratings.ts           # CCRL, CEGT, SPCC parsers with ETag/Last-Modified caching
└── public/                      # Web UI source (HTML, CSS, TS, local chessground/chess.js)
    ├── index.html
    ├── board.html
    ├── ratings.html
    ├── settings.html
    └── app.ts
```

## Visual Identity & Logo (`logo/`)

* **Files:** four plain SVGs, `logo/logo-{theme}-{size}.svg` (`light` or `dark`, `large` or `small`). Light and dark share the drawing exactly; only the `<style>` block differs. No `@media` inside any file: switching happens outside (the README's `<picture>`, the web cockpit's CSS). Light is the default wherever the theme is unknown. Large is for 200 px and up; small (two thick pins per side, thicker outlines, fewer details) for favicons and anything under about 100 px.
* **Format:** pure, deterministic vector SVG, `viewBox="16 16 224 224"`. Never use raster images or system-dependent `<text>` glyphs for pieces.
* **Concept:** two opposing engines playing a match, with no board and no broadcast arcs:
  * **Left microchip** (`76x76` IC package with pins): dark slate body (`#1e293b`), emerald border (`#10b981`), containing the **Cburnett White Bishop** (`#f8fafc`).
  * **Right microchip** (`76x76` IC package with pins): light slate body (`#f8fafc`), containing the **Cburnett Black Knight** (`#0f172a`).
  * **Layout:** both chips sit side by side on a rounded badge (`rx="44"`: `#0f172a` dark, `#f1f5f9` light) with an `18px` center gap between the inner pins (`x=119` and `x=137`). The chips keep their colours in both themes; only the badge, pins and the light chip's border change.
* **Attribution:** the piece paths come from the **Cburnett** set by Colin M.L. Burnett (`GPL-2.0-or-later` / `CC-BY-SA-3.0`, compatible with `AGPL-3.0-or-later`). Keep the `<metadata>` attribution block in every logo file and credit the set in `README.md` / `NOTICE`. Do not replace these vectors with proprietary or non-free artwork.

## Licensing & Dependency Hygiene

* Source files carry no license header (the developer, 2026-11-21): porreca is a solo project, and `LICENSE`, the README's License section and `package.json` license it as a whole.
* Only add dependencies with licenses compatible with `AGPL-3.0-or-later` (MIT, Apache-2.0, BSD-2/3-Clause, ISC, GPL/AGPL).
* Preserve Cburnett attribution in the `logo/` files and in the `chessground` assets. Never rely on external image or font CDNs.

## Engineering Conventions

1. **Safety and approval:** never change repository configuration without explicit confirmation (see *No autonomous writes* below).
2. **Modularity:** keep protocol/stream parsers (`adapters/`), board/clock/evaluation state reducers (`state/`), and rendering layers (`tui/`, `web/`, `public/`) strictly decoupled, so new broadcast formats can be added without touching UI code.
3. **Be polite to community servers:** always send an identifying `User-Agent` (`porreca`) and honor HTTP caching (`ETag`, `If-Modified-Since`), so CCRL/CEGT/SPCC can answer `304 Not Modified`.
4. **Strict deduplication:** never alert twice for the same live pairing `(source_id, round, white, black)` or the same rating snapshot `(list_name, engine_name, games_played, elo)`.
5. **No native dependencies for end users:** avoid C++ native modules (`better-sqlite3`, etc.), so `npm install && npm start` works on Windows, Linux, and macOS without a compiler toolchain.
6. **Inspect live wire formats before writing parsers:** check the current JSON/Socket.IO/PGN payloads from `ccrl.live`, `myracle.cc`, `tcec-chess.com`, CCC, and the CCRL rating pages before finalizing an adapter.
7. **Testing:** write unit tests for PGN and broadcast stream parsing, clock and evaluation state tracking, rating diffs, deduplication, and edge cases: disconnections, incomplete moves, and promotion/castling notation.

## Never Leak Secrets or Sensitive Information

Assume everything committed may become public, forever, history included. **Never write**, to any file, commit message, issue, pull request, published page or external service:

- **Secrets:** passwords, tokens, API keys, Lichess or other credentials of any kind, even expired or fake-looking ones.
- **Identifying details beyond what the project already names:** IP addresses, MAC addresses, e-mail addresses, share names, serial numbers, paths that reveal more than the data root, and machine names or anything describing the developer's machines (count, hardware, age). A machine is named by its role alone, never by its hostname, in files and in conversation alike.
- **Personal or household information:** schedules, habits, travel, when the home is empty or a machine is off, where the developer works or lives.

Real values (watched private servers, custom broadcaster URLs with IPs, tokens) live only in gitignored local files, with committed examples holding placeholders. Before writing a file the developer may commit, check it for any of the above; when in doubt, leave it out and ask. A leak already committed cannot be fixed by a later commit: say so at once, so the developer can rewrite history and rotate the secret.

The same holds in conversation: Claude never brings any of the above up, not even to quote what it found; it names the file and line instead. When the developer's message or pasted output carries some, Claude says so in one line, without repeating it.

## No Autonomous Writes

Bash, PowerShell, NotebookEdit, and Monitor are fully denied to Claude (`.claude/settings.json`), and therefore Git too; every Edit and Write asks first. Claude gives the developer commands to run instead.

## Fenced Blocks

When the developer should run something themselves, such as a shell command or a commit, put it in a fenced block so it can be copied. Each command gets its own fenced block: three commands are three blocks, never one. Commit messages are one line only.

## Design First, Implement Later

Do not rush into implementation. First discuss the design thoroughly, then write the implementation plan as a document in `claude/active/`, and only then apply it.

## claude/ Organization

The repository has a `claude/` directory (prose, distinct from the `.claude/` harness config), holding `TODO.md` plus `active/`, `done/`, and `archived/`.

- `active/`: work in progress.
- `done/`: completed, verified work, moved from `active/` as-is, no rename.
- `archived/`: superseded, abandoned or stale docs, moved here as-is with a "superseded, see X" note if applicable.

Source code must never reference a `claude/` document (bare filename or path): inline the "why" in the code instead. Within `claude/`, docs reference each other by bare filename only, since filenames survive moves between the subdirectories and paths do not.

## No Em Dashes

Never write em dashes or en dashes to any file in this repository, Markdown or otherwise. Write a double hyphen (--) instead. Ordinary hyphens (-) are fine.
