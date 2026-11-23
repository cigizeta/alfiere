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
  2026-11-23): the "Open" button opens the board; a click on the toast's body only dismisses it
  (the toast has no `launch`), verified. Android does the same: tapping the body dismisses, an
  "Open" action opens the link.
- The database: `data/` from `run`, `%LOCALAPPDATA%\porreca` otherwise; the window and the task
  share it (SQLite handles two processes; each check is short).

**Android**

- A periodic WorkManager job, hourly, network required; one check per run.
- Opening the app runs a check.
- Notification channel "Events"; an "Open" action opens the link (`PendingIntent` with
  `ACTION_VIEW`); tapping the body only dismisses it, as on Windows.
- First launch asks `POST_NOTIFICATIONS` with one sentence of explanation. Settings explains and
  links to battery optimization and "pause app activity if unused".
- `INTERNET` permission. Untested until the Android pass.

## Screens (`ui/commonMain`)

- **Events:** running events of the watched engines (engine, event, source, link), then finished
  ones greyed; the source's state and the last check's time.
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

## Decisions (the developer, 2026-11-22)

- Events only: no game-start or result alerts, no ETAs, no schedules.
- About hourly background checks on both platforms; nothing resident.
- Windows: Task Scheduler task and WinRT toasts, not a service, not a tray app.
- The phone's battery settings are adjusted by the user.
- Background checks hourly, fixed in v1 (no setting).
- Standings re-read every 6 hours while an event runs.
