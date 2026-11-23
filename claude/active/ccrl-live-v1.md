# ccrl.live -- v1

Status: plan, drafted 2026-11-22, rewritten the same day around events; **approved by the
developer 2026-11-23**, in progress. Phase 1 of native-rewrite.md. The first step is the Windows
toast spike (see *Platforms*), then library versions checked on their official sources, as in
skeleton-v1.md.

## Goal

The minimal goal of native-rewrite.md, for CCRL: **never miss a ccrl.live event a watched engine
is in.** One notification per (event, engine), opening the event's board; an Events screen listing
them. Checks about hourly in the background on both platforms. Verified on Windows; the Android
code is written and compiled, tested on the phone in the Android pass.

## How this plan changed (2026-11-22)

The first draft alerted on every game start and result. The developer pointed out that CCRL Blitz
games last minutes, so 5-minute checks would miss them; predicting games needed Graham Banks'
schedules, found in the event threads of the CCRL discussion board (phpBB, whose Atom feeds work:
`app.php/feed/forum/7` for CCRL Public, `app.php/feed/topic/<id>` per thread, the SCHEDULE post a
numbered list `N    EngineA  EngineB`). That meant parsing hand-written posts, and the developer
narrowed the goal to events instead. The forum findings stay here for a possible later "upcoming
events" feature.

## Wire format (checked 2026-11-22)

From node-tlcv's source (MIT, github.com/jhonnold/node-tlcv, the server behind ccrl.live) and one
request to each endpoint. HTTP JSON only; no Socket.IO.

- `GET https://ccrl.live/broadcasts`: an array, one object per live board: `port`, `white`,
  `black`, `site` (the event's name), plus clocks, `fen`, `score`, `opening`, `moveCount`,
  `viewerCount`. About 3 KB for 13 boards.
- `GET https://ccrl.live/broadcasts/{port}/results`: `standings` (each with `rank`, `name`,
  `games`, `points`, `h2h`) and `totalGames`. About 13 KB for 16 engines. 404 when there are none.
- Viewer: `https://ccrl.live/{port}`.
- Names differ by endpoint and case: "Dorky 5.2" in `/broadcasts`, "MITTENS CCRL 64-BIT" in
  standings. Matching ignores case.
- The format changes (another notifier had to adapt to a new `/broadcasts` shape in October 2026).
  Unknown fields are ignored; missing required ones mark the source "format changed?".
- `ETag` / `Last-Modified`: not seen; conditional requests are sent if validators ever come back.

**To verify in this phase:** whether `standings` lists every participant from the start (0
games) or only engines that have played. Either way the goal holds: in the second case an engine
shows up after its first game, hours at most into a multi-day event.

## Detection

Each check:

1. `GET /broadcasts`.
2. For each board, its event is `site`. A watched engine is **in** that event if it is one of the
   board's two current players, or listed in the event's standings.
3. Standings are fetched (`GET /broadcasts/{port}/results`) when a board shows an event not seen
   before, and again when the last fetch for that event is older than 6 hours, until the event
   disappears. At about hourly checks with 13 boards that is a couple of 13 KB requests an hour.
4. For each (event, watched engine) pair not alerted before: one notification, "Fattorini 1.2 is
   playing in HobNobbing With Royalty", opening `https://ccrl.live/{port}`.
5. An event no longer on any board is kept as "finished" for a week (shown greyed), then pruned.
   Its alert rows stay, so an event that comes back is not alerted twice.

Event identity: `("ccrl.live", site)`. The same name reused later for a different tournament would
not alert again; accepted, since CCRL event names are distinct.

Failures: `/broadcasts` failing (network, 5xx, malformed) marks the source unavailable and changes
nothing else; a failing `/results` is retried at the next check.

## Matching

A watched entry is a name plus a mode: **contains** (default) or **exact**. Both ignore case and
surrounding spaces; exact also ignores a trailing " 64-bit". "Fattorini" in contains mode matches
"Fattorini 1.2" and "FATTORINI 1.2 64-BIT".

## Platforms

**Windows**

- `porreca.exe --check`: no window; one check; toasts for new alerts; exit.
- Settings, "Check in the background": creates or deletes a per-user Task Scheduler task running
  `porreca.exe --check` hourly, through `schtasks.exe` launched without a shell (no admin
  rights). Only offered in a `createDistributable` build, which has a `porreca.exe` to point at;
  in `:desktopApp:run` the switch explains why it is unavailable.
- **Toasts** (WinRT): on first run porreca registers its AppUserModelID with name "porreca" and
  its icon under `HKCU\Software\Classes\AppUserModelId\<id>`; each alert is a toast whose click
  opens the event's link by protocol activation. Settings offers to remove the registration.
- **Spike first**, before the rest of this phase's Windows code: from a `createDistributable`
  build, one toast with header "porreca" whose click opens a link after porreca has exited.
  Options to try in order: Java's own FFM API (`java.lang.foreign`, final since Java 22, no
  dependency) calling WinRT directly (the developer, 2026-11-23); JNA; a tiny native helper. The
  spike's result decides, and is recorded here. Spike code: `desktopApp/.../desktop/toast/`,
  started by a temporary `--toast-spike <url>` flag. Result (2026-11-23): **FFM works.** From a
  `createDistributable` build the toast reads "porreca" and its click opens the link after porreca
  has exited. The developer asked for an "Open" button too (a protocol-activated `<action>`). A
  plain toast leaves the screen after 5 seconds (it waits in the notification list), so toasts use
  `scenario="reminder"` and stay on screen until acted on, like Lichess's. Clicks (the developer,
  2026-11-23, after seeing a Lichess notification): clicking the toast opens the board; a "Close"
  button (`activationType="system"`, `dismiss`) dismisses it. An earlier variant (body dismisses,
  "Open" button opens) worked but was dropped. On Android, tapping opens the link and a swipe
  dismisses.
- The database: `data/` from `run`, `%LOCALAPPDATA%\porreca` otherwise; the window and the task
  share it (SQLite handles two processes; each check is short).

**Android**

- A periodic WorkManager job, hourly, network required; one check per run.
- Opening the app runs a check.
- Notification channel "Events"; tapping opens the link (`PendingIntent` with `ACTION_VIEW`),
  a swipe dismisses it.
- First launch asks `POST_NOTIFICATIONS` with one sentence of explanation. Settings explains and
  links to battery optimization and "pause app activity if unused".
- `INTERNET` permission. Untested until the Android pass.

## Screens (`ui/commonMain`)

- **Events:** running events of the watched engines (engine, event, source, link), then finished
  ones greyed; the source's state and the last check's time.
- **Check log** (removed from the screen by the developer later on 2026-11-23, with "Check now":
  checks are automatic; the checker still writes the log to the database), was in the Events
  screen below the events, next to "Check now" (after a progress bar gave too little feedback
  and a separate tab made no sense):
  console style, one timestamped line per source per check, background checks included (the
  checker writes them to the database), kept 7 days, newest at the bottom. It replaces the
  sources' state line.
- **Settings:** watch list (add, remove, contains or exact); background checks (Windows task on or
  off); notifications; the Android battery help.

## Modules and code

`core/commonMain`:

- `model`: `WatchedEngine`, `Event`, `Alert`.
- `matching`: the rules above.
- `sources/ccrllive`: JSON shapes (kotlinx.serialization, unknown keys ignored) and the detection
  as a pure function: known events and boards and fetched standings in, alerts and new state out.
  No I/O, so every case is a unit test.
- `http`: Ktor client: `User-Agent: porreca/<version>`, timeout (20 s), conditional requests when
  possible.
- `store`: SQLDelight (`watched_engines`, `events`, `alerts`, `http_cache`), migrations from the
  first schema.
- `checker`: one check end to end, handing alerts to a `Notifier` interface.

Platform pieces: Ktor engine and SQLDelight driver in `androidMain` / `jvmMain`.

## Libraries (versions checked on their official sources when applied)

Ktor client (core, content negotiation, kotlinx JSON; OkHttp and Java engines),
kotlinx.serialization, kotlinx.coroutines, SQLDelight (plugin, Android driver, sqlite driver),
AndroidX WorkManager, and whatever the toast spike settles on (JNA: Apache-2.0 or LGPL-2.1, both
AGPL-compatible). NOTICE created with the first of them.

Checked 2026-11-23 on Maven Central and Google Maven, newest stable of each, in
`libs.versions.toml`: Ktor 3.6.1 (Apache-2.0), kotlinx.serialization 1.13.0 (Apache-2.0, built on
Kotlin 2.4.10, released 12 days earlier), kotlinx.coroutines 1.11.0 (Apache-2.0), SQLDelight 2.4.1
(Apache-2.0), WorkManager 2.12.0 (Apache-2.0, minSdk 24, below porreca's 31). The serialization
plugin follows the Kotlin version. The toast spike needs no library (FFM).

## Tests (`commonTest`)

- JSON parsing: hand-written fixtures in the observed shapes, made-up names, with an unknown extra
  field and a missing required one.
- Matching: case, spaces, contains and exact, the " 64-bit" suffix.
- Detection: new event via a current player, via standings, standings refresh after 6 hours, an
  event leaving and coming back (no second alert), two watched engines in one event (two alerts),
  `/broadcasts` failing, `/results` 404.
- Store: no duplicate alert across a simulated restart (in-memory SQLite).

## Contract test

`./gradlew :core:contractTest`, run by hand: one real `/broadcasts` and one `/results`, parsed with
porreca's own code; fails on a shape change.

## Verification on Windows

1. The toast spike passes (header "porreca", click opens the link after exit).
2. `./gradlew check` passes; `./gradlew :core:contractTest` passes against the live site.
3. `:desktopApp:run`, watch an engine in a running ccrl.live event: the Events screen lists it and
   one notification arrives (AWT acceptable in `run`, or the toast if identity is registered).
4. A second check (restart): no second notification.
5. `createDistributable`; enable background checks; the task appears in Task Scheduler; with the
   window closed, the next run notifies for a newly watched engine's event; the toast reads
   "porreca" and its click opens the board.
6. Disable background checks: the task is gone.
7. `./gradlew :androidApp:assembleDebug :androidApp:lintDebug` pass.

## Redesign after the first Windows run (the developer, 2026-11-23)

The first packaged run showed three stacked toasts for one engine in three gauntlets. Changes:

- **Background checks always on, no switch.** The packaged porreca.exe creates (or repairs) its
  hourly task at every start; under `:desktopApp:run` there is no exe, so no task. Settings only
  says that checks run about hourly. `porreca.exe --uninstall` removes the task and the registry
  entries, since without an installer or switch nothing else would.
- **One notification per check.** All new alerts of a check, across sources, go in one
  notification: one alert reads "<engine> is playing in <event>", several "N new events" with up
  to three lines and "and N more". Dedup is unchanged: one alert per (source, event, engine).
- **Clicking the notification opens porreca**, not the board. Windows: porreca registers a
  per-user `porreca:` URL scheme (HKCU, no admin rights) and the toast launches `porreca:events`;
  Close dismisses. A second porreca (from the toast, or started twice) asks the running one to
  come to the front and exits: a lock file and a loopback socket in the data directory. Android:
  the notification opens the app.
- **Events screen: new versus seen.** Alerts get a `seen` flag (migration 2). Events with unseen
  alerts come first, marked "New"; then other running events; then finished ones greyed; the
  check log stays below. Each event has an "Open on <source>" button that opens the board in the
  default browser and marks the event seen; "Mark all seen" clears the rest.

Two more (the developer, 2026-11-23):

- **A check whenever porreca is opened:** at start, when the window is raised (toast click or
  second start), and on Android when the app returns to the foreground; not again within a
  minute of the last one, to stay polite.
- **No notification while porreca is open:** the window's own checks are silent; a background
  check that finds porreca open (Windows: its instance socket answers; Android: the activity is
  resumed) records its alerts without notifying, then tells porreca to reread, so the new events
  appear marked "New".

## Events screen as a state (the developer, 2026-11-23)

The Events screen shows the **current state of each watched engine**, not a list of events.
Past games are not shown: results and history belong to the broadcaster (non-goals), and the
check log keeps porreca's own history.

Final (the developer, 2026-11-23): **one row per (running event, watched engine)**: engine and
event, then "vs <opponent>" with "Watch on <source>" opening the game, or **"off the board"**
(true between rounds, waiting for a pairing, or done while the event goes on) with "Open on
<source>" opening the event. Playing rows first. Names differing only in case or " 64-bit" are
one engine. Finished events are not shown. This replaces the two versions below. No "New"
marker and no "Mark all seen" (the developer, 2026-11-23: porreca is not an inbox); the
`alerts.seen` column stays unused.

Earlier (the developer, 2026-11-23): the main list is the **games** of the watched engines at
the last check (one row per board: players, event, "Watch on <source>"), with a scrollbar; under
it, "Between games" lists watched engines in a running event but on no board (the In event state
below). Idle engines are not listed. The per-engine states below were the first proposal:

- **Playing:** on a board now; one line per board (CCRL runs several at once): opponent, event,
  a button opening that board.
- **In event:** in a running event (standings, or seen on a board earlier) but on no board now,
  between games; a button opening the event. Kept because an engine in a gauntlet spends most
  of its time between games, and a notification saying "is playing in X" must not lead to an
  empty screen.
- **Idle:** in no running event; no link.

"New" marks an engine whose state became Playing or In event since the user last opened one of
its links. "As of <timestamp>" shows the snapshot's age, or that the source was unavailable.
The check log stays below, unchanged. Notifications and dedup stay per (source, event, engine).

Checks, so the state is fresh while it is looked at, without reading move streams:

| porreca | Checks |
|---|---|
| Closed | hourly background check; a notification for new events |
| Open and visible | at opening, then every 5 minutes, and on "Check now"; no notifications |
| Open but minimized, or in the background | hourly background checks only, silent; a fresh check on return |

Five minutes because a CCRL blitz game lasts minutes, so Playing can be briefly wrong at a
game's edges; In event covers the gaps. Lower only if it feels stale. One check is one
`/broadcasts` (about 3 KB) and the occasional `/results`.

Database: a `boards` table with the last snapshot of every board (source, port, white, black,
event), replaced by each successful check.

## Notifications on state changes (the developer, 2026-11-23)

A background check notifies **whenever the state differs from the state after the previous
check**. The state is the Events screen's rows, one per (running event, watched engine), each
playing ("vs" opponents) or off the board. A row appearing, disappearing (the event over), or
changing between playing and off the board, or to another opponent, is a change. One
notification per check lists them all.

- The previous check is any check, the window's (silent) included: after closing porreca, the
  next background check compares with what was last on screen.
- Both sides of the comparison use the current watch list, so editing it never notifies.
- A failed check compares nothing and keeps the old state.
- This replaces "one alert per (source, event, engine), never repeated": an engine leaving a game
  and starting another notifies twice, by design. Hourly sampling sees game starts and ends only
  by chance (the developer chose this knowing it).
- The row logic lives in `core`, shared by the checker and the Events screen.

## Decisions (the developer, 2026-11-22)

- Events only: no game-start or result alerts, no ETAs, no schedules.
- About hourly background checks on both platforms; nothing resident.
- Windows: Task Scheduler task and WinRT toasts, not a service, not a tray app.
- The phone's battery settings are adjusted by the user.
- Background checks hourly, fixed in v1 (no setting).
- Standings re-read every 6 hours while an event runs.
