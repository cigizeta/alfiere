# games-v1: a notification when a watched engine starts a game

Agreed with the developer on 2026-12-05. Changes the notification rule of ccrl-live-v1.md and
builds on notifications-v1.md (one notification, replacing the previous one).

**Superseded on 2026-12-18, see pairings-v1.md:** "The rule" and "What a game is". A notification
is now per opponent, not per game.

## The rule

**A notification pops up when a watched engine starts a game alfiere has not seen before.**
Nothing else pops one up: not a game ending, not an engine off the board, not an event starting
or ending. The Radar screen still shows all of it.

- **Missed games are tolerated** (the developer, 2026-12-05): a game that starts and ends
  between two checks is never seen and never notified.
- **Several games at once** (a gauntlet on several boards): each is a new game; one
  notification per check, as today.
- A game already running when alfiere first sees it (first install, after sleep) is new.

## What a game is

Today a row is "engine X vs opponents": a colour-reversed rematch between two checks (CCRL
plays openings in pairs) looks unchanged and would be missed. A game needs an identity of its
own, from the feed where it has one: the board, the colours, a game number or round.

**A game is: source + event + which game within the event** (the developer, 2026-12-05). The
event is part of it: a ccrl.live port is a board slot that the next event reuses, and TCEC
numbers games from 1 in every event. **A renamed event is a new event**, so its games are new
games and notify.

The live payloads, inspected 2026-12-05 (step 0):

| Source | Event | Game within the event |
|---|---|---|
| ccrl.live | `site` of the board (the tournament name the tester sends over TLCV) | `port`; a new game when `white` or `black` changes, or `moveCount` (plies) drops |
| Myracle | event `id` | `done[0]`, the count of finished games (`done` is `[played, total]`); fallback as ccrl.live, on `white`, `black`, `plies` |
| TCEC | `Event` of `crosstable.json` | `Game` number of `schedule.json` |

- **ccrl.live** has no game number, round or start time; `/results` only totals
  (`totalGames`, `h2h`). Uncaught: a game that ends and a next one, same players and colours,
  past the previous check's ply count within one check interval. Tolerated.
- **Myracle:** `result` and `termination` are `""` while a game is played; `idle` and `soon`
  events are not playing (to confirm in the parser).
- **TCEC:** a game in progress has `Result: "*"`, `Start` and `Termination: "in progress"`; a
  game not started has neither `Result` nor `Start`. Confirms the TODO's assumption.

The games last seen (with ccrl.live's and Myracle's ply counts) are kept per source in the
database, beside the state, so a restart does not notify again.

## The notification

Layout superseded, see notification-names.md (names, not games); when it pops up, updates and
goes away still stands.

**One layout, whatever the number of games** (the developer, 2026-12-05):

```
Engines playing now
Coda vs ★ Fattorini on tcec-chess.com
★ Fattorini vs ★ Stockfish on ccrl.live
and 3 more
```

- **Title:** "Engines playing now", fixed.
- **One line per game:** `<white> vs <black> on <source>`, always White first, so the line tells
  the colours (the developer, 2026-12-06; before, the watched engine came first). A watched
  engine is marked with `★ ` (toasts have no bold). Engine names as the Radar shows them; the source by its id (`ccrl.live`,
  `myracle.cc`, `tcec-chess.com`), as on the Radar's buttons.
- **What it lists: every game being played now**, not only the new ones: a snapshot of the
  check. New games first, then the rest in the Radar's order (by engine). So a notification
  that replaces an unread one loses nothing still playing.
- **At most two games, then "and N more"** (the developer, 2026-12-05): long engine names wrap
  to two lines, and a toast's body stops at four lines (seen with `sampleToast`: a third game
  was cut). On Windows "and N more" is the toast's attribution line, small, under the body and
  outside that limit; on Android it is the last line.
- **The title is not bold on Windows** (seen 2026-12-05): Windows 11 draws a toast's title in
  regular weight. An adaptive group with `hint-style="base"` made it bold, but a toast without a
  plain text element gets Windows' own "New notification" on top, and a zero-width one leaves an
  empty line there. The developer chose the plain toast as the more professional look.
- **`./gradlew :desktopApp:sampleToast`** shows the toast with four sample games, for layout
  work without waiting for a real game.
- **Click:** opens alfiere's Radar, as today.

## Keeping it current

The developer, 2026-12-05: a notification must never promise a game that is over.

- **A new game:** the notification pops up (sound, pop-up), replacing the previous one.
- **The playing games change, with no new game** (a game ended): the notification is updated
  **silently**, no pop-up, no sound, with the new list.
- **Nothing playing any more:** the notification is removed.
- An ended game no check saw ending stays listed until the next check: tolerated.
- If the user dismissed the notification, a silent update does not bring it back; only a new
  game does.

Per platform:

- **Android** (`Background.kt`): `BigTextStyle` with the lines joined by newlines (it wraps;
  `InboxStyle` does not); the same id as today; silent updates with `setOnlyAlertOnce(true)`
  on a re-post; removal by `cancel(NOTIFICATION_ID)`. Whether the
  notification is still showing: `getActiveNotifications()`, so a dismissed one is not
  re-posted.
- **Windows** (`Toast.kt`): the same tag and group as now; a silent update is a toast with
  `SuppressPopup` (`IToastNotification2`), shown only if alfiere's toast is still in the
  Notification Center (`ToastNotificationHistory.GetHistory`); removal by
  `ToastNotificationHistory.Remove(tag, group, appId)`. To check: whether a suppressed toast
  still keeps `scenario="reminder"` harmless, and whether reading the history works for an
  unpackaged app with its own AppUserModelID.

## In core

- `core/.../state`: a game's identity, the set of games playing now, and the new ones compared
  with the previous check's. `notificationText` rewritten for the layout above.
- `Notifier` gets three cases: show (pop up), update (silent), clear. `Checker` decides which
  from the previous and current games, after every source of the check.
- The watch list on both sides of the comparison, as today: adding an engine to the watch list
  notifies nothing, even if it is playing (open question 1).

## Implementation notes (2026-12-05)

- **Myracle's event** is its `title`, as alfiere already keys Myracle events (its `id` is a
  slug of the title, so a rename changes both).
- **Names in the notification** are the boards' spellings ("Coda 0.9.5"), not the standings'
  ("CODA 0.9.5 64-BIT") the Radar prefers: shorter, which matters with wrapping.
- **ccrl.live's game marker** is the port (`boards.game`), its plies `moveCount`; a new game is
  a change of event, players or colours on that port, or a ply count that drops.
- **The upgrade notifies once:** boards saved before version 6 have no game marker, so the
  first check after it sees every running TCEC and Myracle game as new.
- **To verify by hand:** the Windows interface IDs and slots for the toast history
  (`IToastNotificationManagerStatics2`, `IToastNotificationHistory`, `...History2`,
  `put_SuppressPopup`) were written from the SDK headers' layout as remembered, not read from
  them; a wrong one fails with a `WinError` naming the call. A failing history read skips silent
  updates rather than showing a dismissed toast again. Android's silent update is
  `setOnlyAlertOnce` alone: `setSilent` exists only in AndroidX's `NotificationCompat`, and a
  silent update only ever re-posts a notification still showing.

## Open questions (defaults in use until answered)

1. **A game already running when its engine is added to the watch list:** default, no
   notification (adding an engine is not a change, as today); it shows in the next
   notification and on the Radar.
2. **The click:** default, opens the Radar. Opening the game itself would only work with one
   game listed, so it would break "one layout".

## Docs

- CLAUDE.md: Core Goals (the minimal goal becomes "never miss a game a watched engine plays,
  within the checks' pace"; goal 2, the notification), Explicit Non-Goals ("no per-game alerts"
  reworded: per-game notifications now exist, still no ETAs or schedules), User Interfaces
  (the notification paragraph).
- README: the notification sentence.

## Tests

`commonTest`: game identity per source (colour swap, same pairing again, game numbers);
new games, ended games, nothing playing; a restart (state from the database) notifies nothing;
the text: the star, the order, wrapping is not our concern, "and N more", both engines
watched.

## Verification

- Windows, packaged dev build: a real game start pops up a toast; its end updates the toast
  silently (or removes it); a dismissed toast stays dismissed until the next new game.
- Phone: the same; the notification wraps long names when expanded.
