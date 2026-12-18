# Radar: no off-board row for an engine playing in the same event; discs on the first line

The developer, 2026-12-18, from a phone screenshot.

## 1. Fattorini both playing and off the board in the same event

CCRL writes an engine's name two ways: its own in the standings (`FATTORINI 2026.11.0 64-BIT`),
the engine's UCI name on the board (`Fattorini 2026.11.0` plus a build string). `sameEngine` only
folds case and a trailing ` 64-bit`, so the standings spelling had no game and got an off-board
row in the very event where the engine was playing.

The two spellings share no key, so they are never compared with each other. Each is compared
with the watch list instead: a standings name gets no off-board row in an event when a watch-list
entry matching it also matches a board of that same event. Per event only: an engine playing in
one event and off the board in another keeps its off-board row there.

Trade-off: two engines of one event matching the same entry (a gauntlet of versions), one
playing: the other gets no off-board row. Notifications follow games, never these rows, so they
cannot miss anything because of it.

Change: `engineStates` in `State.kt`; a test in `commonTest` with the screenshot's pair, plus the
same entry playing in one event and off the board in another.

## 2. The colour disc centred on a wrapped name

`Player` in `RadarScreen.kt` used `CenterVertically`, so a name wrapping on three lines put its
disc beside the middle one. The row aligns to the top and the disc gets a top padding of half the
first line's height minus the disc, so it sits level with the first line, as the button does.
