# Myracle Broadcast -- v1

Status: plan, drafted 2026-11-23, approved and applied the same day. First source of Phase 2
(native-rewrite.md). Applied with one difference: an event is identified by its `title`, as
ccrl.live's by its name, since the store keys events by (source, name); the `id` gives the link.
Two tournaments on air with one title at once is unlikely.

## What Myracle is (checked 2026-11-23)

"Myracle Broadcast", run by a CCRL tester, shows live engine games played with Martin Sedlak's
Myracle GUI, one tab per tournament on air. `myracle.cc` and `chessengines.stream` serve the same
app; `xyzzy.me.uk` was down (HTTP 530) and stays unverified.

How its pages get data, read from its own scripts:

- The broadcast page (`app.js`) opens a server-sent event stream, `events?cid=...&nick=...`. It
  carries everything: tournaments (`events`), engines with their tournaments (`engines`), every
  move and evaluation (`state`, `delta`), chat, users. Connecting makes the client a visitor in the
  Users list. **Not used:** it is a move stream (CLAUDE.md), and porreca would show up as a user.
- `api/pgn`, `api/eventpgn` (about 730 KB): game data. **Not used.**
- The Tours Overview page (`overview.js`) polls **`GET /api/overview`**, plain JSON, every 3 s
  while visible (15 s hidden), `cache: 'no-store'`. **This is porreca's feed.**

## The feed: `GET https://myracle.cc/api/overview`

About 2 to 7 KB. Top level: `serverTime`, `version`, `events[]`. Per event, the fields porreca
reads (others ignored):

| Field | Example | Use |
|---|---|---|
| `id` | `ece-26-10-gauntlet` | event identity; viewer link `https://myracle.cc/#e=<id>` |
| `title` | `ECE 26.10 gauntlet` | event name shown |
| `white`, `black` | `Monolith 3`, `ECE 26.10` | the board's players |
| `soon` | `false` | not started: players not yet playing |
| `idle` | `false` | no game running now |
| `result` | `""` | non-empty: the current game is over |
| `standings.gauntlets` | `["ECE 26.10"]` | the gauntlet engine(s): in the event even when off the board |
| `standings.rows[].name` | `Maelstrom 3.3.0` | engines listed in the standings |

Not verified: whether `standings.rows` lists every participant or only the top ones (the overview
shows a few rows per card). Either way the gauntlet engine, usually the one a developer watches,
is always in `standings.gauntlets`, and an opponent appears at least while it plays.

## Mapping to porreca's state

One Myracle event is one porreca event, source `myracle.cc`, identity the `id` (titles can repeat
across tournaments; ids are slugs). Engines in the event: `white`, `black`,
`standings.gauntlets`, `standings.rows[].name`, accumulated across checks as for ccrl.live. On the
board (playing): `white` and `black`, unless `soon`, `idle` or a non-empty `result`. One board per
event, so the game link and the event link are the same: `https://myracle.cc/#e=<id>`.

An event leaving `events[]` is finished, as on ccrl.live; the existing state comparison then
reports "event over".

## Code

- `core/sources/myracle`: JSON shapes (unknown keys ignored, missing required ones a format
  change) and a pure mapping from `/api/overview` to porreca's events and boards.
- The checker gets a second kind of source next to `TlcvServer`: a `MyracleServer(id, baseUrl)`,
  `myracle.cc` by default. `chessengines.stream` can be added later the same way, not now: it is
  the same app, possibly the same data.
- The store already holds events and boards per source; nothing new there. The Events screen
  already shows every source's rows; its header line per source needs the redesign noted in
  TODO.md once two sources show.
- One request per check: hourly in the background, every 5 minutes while porreca is visible,
  against the page's own 3 seconds. Sent with porreca's `User-Agent`.

## Tests

- Parsing: a fixture in the observed shape (made-up names), with an unknown field, a missing
  required one, `soon`, `idle`, a finished `result`.
- Mapping: playing vs off the board, the gauntlet engine off the board, an event disappearing.
- Contract test: one real `GET /api/overview`, parsed with porreca's code.

## Courtesy

The endpoint is public and its own page polls it every 3 seconds, so porreca's few requests an
hour are negligible. Before going public, the operator is told what porreca reads, as every
broadcaster is (TODO.md, "Tell the broadcasters").
