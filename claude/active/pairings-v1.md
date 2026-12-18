# pairings-v1: one notification per opponent, not per game

Agreed with the developer on 2026-12-18. Changes the rule of games-v1.md ("The rule" and "What a
game is"); the rest of that document stands.

## Why

- Two engines that keep playing each other are one continuing state: a new game between them is
  no news (the developer, 2026-12-18).
- Telling such games apart was partly a guess: ccrl.live has no game number, and a ply count only
  shows a new game if it drops between two checks.
- It came up when Myracle sent `"done":null` for an event, which failed the whole feed. That is
  fixed separately in the parser (`coerceInputValues`).

## The rule

**A notification pops up when a watched engine starts playing an opponent in an event.** A
pairing is: source + event + the two engines, whatever their colours.

| Since the previous check | Pops up |
|---|---|
| Same event, same two engines, next game | no |
| Same two engines, colours swapped | no |
| A new opponent | yes |
| Same two engines in another event, or the event renamed | yes |
| The pairing was off the board at the previous check, and is back | yes |

The last row includes a check that lands in a break between two games: the engine had stopped
playing. Accepted, since remembering older pairings would need a second rule for forgetting them.

Unchanged: spelling does not count (`sameEngine`), silent updates, removal when nothing is left,
"Check now" never pops up.

## Changes

1. **`Games.kt`:** `sameGame` becomes `samePairing`: source, event and the unordered pair of
   `sameEngine` names. `PlayingGame.key` uses the same unordered pair, so a colour swap is no
   change for `Checker.notify` either.
2. **`BoardRow`:** `game` and `plies` go; only `sameGame` reads them.
3. **Parsers:** `done` and `plies` (Myracle), `moveCount` (ccrl.live) go from the models, so the
   feeds can change them freely. TCEC's `Game` goes too if nothing else reads it.
4. **Database:** migration `6.sqm` rebuilds `boards` without the two columns, copying the rows, so
   the upgrade notifies nothing by itself. Not `DROP COLUMN`: it needs SQLite 3.35, newer than
   Android 12's.
5. **`Checker.kt`:** the comments and the `BoardRow` calls.

## Tests

- `GamesTest`: a colour swap and a next game are not new; a new opponent, another event and a
  return to the board are. The ply count and game number tests go.
- `CheckerTest`: the tests that expect a pop-up for a rematch now expect none.
- The migration keeps the saved boards.

## Docs

- CLAUDE.md: goal 2, the notification paragraph and convention 4 (new pairings, not new games).
- README: the notification sentence, if it says "new game".
- games-v1.md: a note that its rule is superseded by this document.

## Verification

`./gradlew check`, then the packaged dev build on Windows: a pairing that goes on to its next game
stays quiet, a new opponent pops up.
