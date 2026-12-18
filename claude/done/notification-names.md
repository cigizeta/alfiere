# The notification lists names, not games

Decided with the developer, 2026-12-06. Supersedes "The notification" in games-v1.md: its pop-up
rules stand, its per-game layout goes.

## Why

On Android a collapsed notification shows its title and one line; the rest needs an expansion,
which is not natural. One game per line does not fit there, and any choice of which game gets
the line privileges one: Alfiere does not know which engine the user cares about most.

## The layout, the same on Windows and Android

```
Engines playing now
Alpha, Coda, Fattorini
3 engines
```

- **Title:** "Engines playing now", fixed.
- **Text:** the watch list's entries, as the user typed them, that match a game being played
  now: each once, however many games it plays, sorted alphabetically (case ignored). No games,
  opponents, colours or sources: the Radar has them, one click away.
- **Count:** "N engines" from two entries up. Android: the header's subtext; Windows: the
  toast's attribution line.
- **Too many names:** the platform cuts the text (Android one line, Windows four); the count
  still tells how many.
- **No expanded view on Android:** plain text, no big-text style.
- Pop-up, silent update and removal: unchanged. A new game that adds no name still pops up.
- **A check the user asked for never creates a notification** (the developer, 2026-12-06): a
  pull or "Check now" finding a new game only updates one still showing (`Delivery.UPDATE`);
  `Delivery.QUIET`, which posted one silently, is gone. That game counts as seen, so no later
  check pops it up: the Radar showed it.

## Code

- `core/`: `PlayingGame` gains `watchedBy`, the entries matching either engine, filled by
  `playingGames`. `notificationNames(games)` and `notificationCount(games)` replace `gameLine`,
  `notificationLines` and `NOTIFICATION_GAMES`. Tests in `GamesTest`; `CheckerTest` records the
  pairings itself.
- Windows toast and Android notifier both use them. `sampleToast` shows sample games whose
  entries give several names.
- CLAUDE.md, README and games-v1.md updated.
