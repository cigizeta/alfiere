# Off the board: one row per engine and event

The developer, 2026-12-18, from a Windows screenshot. Follows radar-off-board-and-disc.md.

Fattorini off the board in "Attack In The Alley" showed twice: the event had recorded both CCRL's
standings name (`FATTORINI 2026.11.0 64-BIT`) and the engine's UCI name, seen earlier on its
board. The earlier fix only removed the off-board row when the engine was playing in that event.

Rule, again comparing with the watch list, never one spelling with the other: within an event,
off-board rows matching the same set of watch-list entries are one row. Its name: a spelling on
no board now if any, else the shortest (UCI names carry build strings), so the standings' name.
Per event, so the Maharajah gauntlet keeps its own row.

Refined the same day: the watch list had `lc0`, which the UCI name's build string matches
(`lc0-psq-...`), so the two spellings matched different sets and stayed two rows. Now a row is
also dropped when another off-board row of the event matches a subset of its entries. Merging
rows that merely share an entry was rejected: through `lc0` it would fuse Fattorini with Lc0
itself. Cost: an engine whose name contains another watched engine's name, both off the board in
one event, loses its row.

Trade-off, as before: two versions of an engine in one event, both off the board and matching the
same entry, become one row. Notifications follow games and do not change.

Change: `engineStates` in `State.kt`; a test in `StateTest`.
