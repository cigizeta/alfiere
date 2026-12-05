# TCEC -- v1

Status: plan, drafted 2026-11-24, approved and applied the same day. Second source of Phase 2 (native-rewrite.md),
after myracle-v1.md, and built the same way.

## What TCEC is (checked 2026-11-24)

The Top Chess Engine Championship at `https://tcec-chess.com`: one event on air at a time
(league divisions, cups, bonus events), one game at a time, one stage after another for most of
the year. The site is static files on Apache; the viewer polls them.

The viewer has no link per game or per event: the address stays `https://tcec-chess.com`, which
always shows the current (or last) game. Between events it keeps showing the last game, with no
"finished" or "paused" label.

The site rate-limits: a few requests in a row got HTTP 429.

## The feeds

| Feed | Size | Used | Why |
|---|---|---|---|
| `live.json` | 2.4 MB (a 153-move game) | **No** | The current game with every move, FEN and PV: a move stream (CLAUDE.md). |
| `schedule.json` | 7.6 KB (24 games) | **Yes** | One entry per game of the current event: who plays, results, start times. |
| `crosstable.json` | 5.4 KB (2 engines) | **Yes** | The event's name and its engines. |

Both used feeds send `Last-Modified` (no `ETag`); alfiere's HTTP layer already sends
`If-Modified-Since`, so while TCEC is idle every check is two `304`s with no body.
`schedule.json` changed 20 seconds after the last game ended: it is updated per game.

`live.json` honours `Range` (`206 Partial Content`) and its keys are alphabetical, so its
`Headers` come in the first few KB. Not used; noted as a fallback should `schedule.json` go away.

### `schedule.json`

A JSON array, one object per game, in playing order. Fields alfiere reads (others ignored):

| Field | Example | Use |
|---|---|---|
| `White`, `Black` | `Stockfish dev-20261110-def601cc` | the game's engines |
| `Result` | `1/2-1/2`, `1-0` | the game is over |
| `Start` | `18:04:34 on 2026-11-23` | the game has started; UTC (matches `live.json`'s `GameStartTime`) |

Not reliable: `Game` is 1 in every entry; `Moves` is a move count, not a list.

**Unverified:** every game seen was finished. A game in progress is assumed to have `Start` and
no `Result`; a future game neither. The parser accepts a missing field, `""` and `"*"` alike as
"none", and the contract test checks again once TCEC plays.

### `crosstable.json`

Fields read: `Event` (`TCEC Cup 17 Final`), `Order` (the engines' full names, the same spelling
as `schedule.json`). `Type` (`knockout`) and the `Table` are ignored.

## Mapping to alfiere's state

Source id `tcec-chess.com`, one event at most, named by `crosstable.json`'s `Event`. Every link,
game or event, is `https://tcec-chess.com`.

- **Engines in the event:** `Order`, plus every `White` and `Black` in the schedule.
- **Playing:** the entry with a `Start` and no `Result`. One board.
- **Running:** some entry has no `Result`. Otherwise the event is over: it leaves the state as a
  finished ccrl.live or Myracle event does (kept a week, then forgotten).
- **A new event:** a new `Event` name; the old one ends as above.

No time thresholds (the developer, 2026-11-24): TCEC plays one game at a time, and the schedule
says what is played and what is left. Should TCEC abandon a stage with games unplayed, its
engines stay "off the board" until the schedule changes, as on the other sources.

Edge case: `crosstable.json` and `schedule.json` are read a moment apart and could straddle a new
event. A schedule whose engines are not in `Order` at all is taken as a mismatch: the check keeps
the previous state for TCEC and tries again next time.

## Code

- `core/sources/tcec`: JSON shapes (unknown keys ignored, missing required ones a format change)
  and a pure `snapshot(...)` from the two feeds to events and boards, as `myracle/Myracle.kt`.
- The checker: a third `Source`, `TcecServer(id, baseUrl)`, `tcec-chess.com` by default, added to
  `DEFAULT_SOURCES`; `checkTcec` reads `schedule.json` first and `crosstable.json` only if the
  schedule parsed.
- HTTP 429, like any failure, makes the source "unavailable" for that check, with no retry.
- The store, the state and the Radar screen need nothing new.

## Tests

- Parsing: fixtures in the observed shape (made-up engine names): a finished event, a game in
  progress, future games, `"*"` and `""` results, a missing required field, an unknown field.
- Mapping: playing vs off the board, an event over, a new event, the crosstable/schedule
  mismatch.
- Contract test: one real `GET` of each feed, parsed with alfiere's code.

## Courtesy

Two small conditional requests per check, hourly in the background, every 5 minutes while alfiere
is on screen; its own viewer reads far more. Sent with alfiere's `User-Agent`. Before going
public, TCEC is told what alfiere reads, as every broadcaster is (TODO.md, "Tell the
broadcasters").
