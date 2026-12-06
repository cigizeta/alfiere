# The Radar: games first, then engines off the board

Decided with the developer, 2026-12-06.

## Why

On the Radar a game being played looked like an engine off the board: same layout, a small
green dot, and "vs Rebel-17.0" on the last line. The opponent was hard to spot, colours were
missing, and among many gauntlet rows the one real game could be scrolled away.

## The layout

Two lists, each under a small header shown only when it has rows.

```
Playing now
  (o) Rebel-17.0                            [ ccrl.live ]
  (*) Reckless 0.9.0 64-bit
      Terror Of The Forge

Off the board
  GAIA 4.4.3 64-BIT                         [ ccrl.live ]
  ZigQueen and Crownd Gauntlet
```

- **Playing now:** one row per game, from `playingGames`, the list the notification uses, so a
  game between two watched engines is one row. White on the first line, Black on the second,
  each after a disc drawn by Compose: a white piece and a black piece, both outlined, so they
  read in light and dark themes. Watched engines in the row-title weight, the opponent in
  normal weight. Names as the board spells them. The event below. The tonal button, labelled
  with the source, opens the game. Ordered by watched engine, then event.
- **Off the board:** the `engineStates` rows not playing, one per (event, watched engine): the
  engine, the event, the outlined button opening the event. No "off the board" line: the
  header says it. An engine playing in one event still shows here for its other events.
- **Headers** in `titleMedium`, primary colour. Space, not a divider, between the lists: a line
  looked like the one under the sources' lines. Event names in italic, in both lists.
- **Gone:** the green presence dot and its two greens.

## Code

`ui/` only: `RadarScreen` builds both lists, `GameItem` and `OffBoardItem` replace
`EngineItem`, `ColourDisc` replaces `PresenceDot`. Lazy keys are strings (Android saves them in
a Bundle). The shared button width covers both lists. Boards are the current games, as for the
notification, so no extra filtering.
