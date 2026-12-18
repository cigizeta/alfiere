# TODO

Loose, running list of outstanding action items -- not full designs (those live in
`active/`/`done/`/`archived/`), just things not to forget.

## 2026-11-21: repository set up

- **CLAUDE.md:** the two pasted files unified into one, with the rules that fit porreca taken from
  Fattorini's CLAUDE.md. Done.
- **README:** in Fattorini's style: logo, title, license badge, prose. A release badge comes with the
  first release. Done.
- **The logo** (logo.md, in `done/`): `logo/logo-{light,dark}-{large,small}.svg`, checked in a
  browser by the developer. Done.
- **Repository files:** `.gitattributes`, `.gitignore`, `.vscode/settings.json`,
  `.claude/settings.json`. Done.
- **The name and logo for forks:** a term under AGPLv3 section 7(e) grants no right to the name or
  logo for a modified version (the developer, 2026-11-21). Done.
- **Version:** CalVer `YY.M.N`, `26.11.0` now; bump to `26.12.0` with the first change in December.
  Done. Superseded on 2026-12-18 by one fixed version, `3.1.4`.
- **Node scaffold** (scaffold-v1.md): done, then replaced on 2026-11-22.

## 2026-11-22: native rewrite

- **The rewrite** (native-rewrite.md): Kotlin Compose Multiplatform for Windows and Android, the
  phone working on its own; porreca narrowed to a radar (no board, no PGN, no rating lists). Design
  agreed.
- **Release design** (release-v1.md): archived, superseded by native-rewrite.md.
- **Skeleton** (skeleton-v1.md): phase 0, done.
- **Goal narrowed again:** never miss an event a watched engine is in; one alert per event, about
  hourly background checks, nothing resident (Windows: Task Scheduler and WinRT toasts). Per-game
  alerts, ETAs and schedules dropped after finding that blitz needs fast polling and schedules live
  in hand-written forum posts.

## Resume here (2026-12-18)

`dante` squash-merged into `main`; work continues on branch `ettore`. Done on 2026-12-18,
`./gradlew check` passes, seen on Windows (release MSI) and the phone (dev build):

- **One fixed version, `3.1.4`** (fixed-version.md), forever, after Knuth: `versionCode` 314.
  Same-version reinstalls upgrade on both platforms (the MSI through `AllowSameVersionUpgrades`).
  The phone's dev app and the old 26.x release MSI were uninstalled once for the downgrade.
- **Windows runs the release MSI**; the dev task and registrations removed with
  `alfiere.exe --uninstall`. Background checks seen running (notifications arrive).
- **Off the board, by watch-list entry** (radar-off-board-and-disc.md, off-board-one-row.md):
  CCRL's standings name and the engine's UCI name on the board share no key, so they are compared
  with the watch list, never with each other, per event. No off-board row for an engine playing
  in the same event; off-board spellings matching the same entries are one row (standings name
  preferred); a row is dropped when another matches a subset of its entries (`lc0` in
  Fattorini's build string). Colour discs level with a wrapped name's first line.
- **Gauntlets without standings** (the developer, 2026-12-18): ccrl.live's Maharajah gauntlet
  answers 404 on `/results`, so its engines are only those seen on its board, kept for the
  event's life. Correct: a gauntlet's opponent is still in it between games. A fresh install
  learns them only by seeing them play; no change.
- **TCEC verified live:** Season 30 Entrance League, a game in progress shown and linked. The
  wire format of unfinished games settled (see Next).
- **Watch-list additions** need no check: the Radar re-reads the stored boards. A game already
  running when its engine is added does not notify; its next opponent does.
- **Myracle's nulls:** an event with `"done":null` failed the whole feed ("format changed"); null
  optional fields now read as absent.
- **One notification per opponent** (pairings-v1.md), not per game: written, to verify with
  `./gradlew check` and then with real games.

## Earlier (2026-12-17)

Work on branch `dante`. Done on 2026-12-17 (built, `assembleDebug` passes):

- **Radar:** "Playing now" and "Off the board" headers larger (`titleLarge`) and medium weight.
  Seen on Windows.
- **Settings:** Remove asks first, in a dialog titled "Remove <entry>?" (at most three lines),
  Cancel and Remove. Seen working on Windows.
- **Android notification updates in place** (notification-over.md): silent updates no longer
  move it into a `quiet` group, which made Android remove and repost it (a blink in the shade);
  `setOnlyAlertOnce(true)` instead. To verify in the phone pass: a game ending while another
  plays changes the text with no blink or sound; a new game after that still pops up.
- **Removal stays** (the developer, 2026-12-17): when nothing is playing the notification is
  removed, even if the user is reading it. A silent "Games over" final state was rejected: a
  notification still there when none is expected is as bad.

Also seen: on the machine used that day, the dev build's Radar said every source was last
checked on 2026-11-26, so its background task is missing or failing there. Look in Task
Scheduler for the dev task and at `data/check-error.log`; start the packaged dev build once to
register it.

Not done: `./gradlew check` after these changes (only `assembleDebug` ran).

## Earlier (2026-12-05)

Done on 2026-12-05, all on branch `barnaba`, committed and pushed; `./gradlew check` passes:

- **Version 26.12.0.**
- **One notification at a time:** each Windows toast replaces the previous one (a fixed tag and
  group); Android already did (notifications-v1.md, addendum).
- **Checks with the screen off** (screen-off-v1.md): the Windows task from an XML definition,
  running on battery and catching up after sleep, never waking the PC (seen in Task Scheduler);
  Android asks once for the battery optimisation exemption.
- **A notification per new game** (games-v1.md): the rule, the game identities per source
  (inspected on the live feeds), "Engines playing now" with starred watched engines, at most two
  games then "and N more", silent updates as games end, removed when none is left. CLAUDE.md
  and the README rewritten for it.

**Still to verify, with real games:**

- games-v1.md on Windows, packaged dev build: a new game pops up the toast; an ending game
  updates it silently; nothing playing removes it; a dismissed toast stays dismissed. The toast
  history calls were written from memory of the SDK headers: a `WinError` in
  `data/check-error.log` names a wrong one.
- games-v1.md on the phone: the same, plus long names wrapping when expanded.
- The first check after the upgrade notifies every running TCEC and Myracle game once: expected.
- screen-off-v1.md: task runs on battery (laptop history); the phone's battery dialog, once.
- The two open questions in games-v1.md (watch-list additions, the click) keep their defaults
  until the developer says otherwise.

**Settled the same day** (the developer, 2026-12-05): a check the user asks for ("Check now",
a pull) no longer pops up a notification (notifications-v1.md, addendum 2). Since 2026-12-06 it
never creates one either, not even silently: it only updates one still showing
(notification-names.md). Automatic checks still pop up, even with alfiere in front. If that grates too: no
pop-up while alfiere is in front (Android resumed, the Windows window focused).

**Housekeeping:** logo-v2, myracle-v1, tcec-v1 and msi-v1 moved to `done/`; icons-v1 stays
in `active/` until the phone pass checks its Android icons.

## Earlier (2026-11-29)

**Next session runs on the second machine** (the developer, 2026-11-29). Read release-v2.md
first, then msi-v1.md. Work stays on branch `barnaba`.

Done on 2026-11-29 (committed and pushed, except this note and release-v2.md if not yet):

- **Windows MSI** (msi-v1.md): per-user, our own WiX v7 source, dialogs, clean uninstall. Dev
  builds have their own identity (`io.github.cigizeta.alfiere.dev`, "alfiere (dev)").
- **Android, first pass on the phone:** a `.dev` debug build; edge to edge with readable system
  bars; bottom navigation bar with drawn icons (bishop, gear); fixes for a check left stuck by
  the permission prompt and for taps lost under the status bar; no help section; phones locked
  to portrait at runtime, tablets free.
- **Shared UI:** watch list matches substrings only (no exact mode); three-line rows (engine,
  event, status) with the button top right, on both platforms; buttons show only the source and
  are sized by measuring their labels; content at most 600 sp wide, centred, scrollbar at the
  window's edge.

**Where it stopped:** no releases at all (the developer, 2026-11-29): alfiere is for the
developer alone, work lands on `main` by squash merges, the repository goes public as-is, with
no announcement. release-v2.md is archived. Next: the open checks below.

**Setting up the second machine** (nothing here is in Git):

- Clone the repository; any Java 17+ starts `./gradlew`, which fetches JDK 25 itself.
- Android SDK through Android Studio. Then `local.properties` (gitignored, at the repository's
  root) needs `sdk.dir=`, with forward slashes: Android Studio's default is the folder
  `Android/Sdk` under `%LOCALAPPDATA%`. Claude may write this file (it asks first, like every
  write): find the SDK there (it holds `platform-tools/`), write the line, and never quote the
  resulting path in chat or in any committed file, since it contains the user name.
- `data/` starts empty there: a fresh watch list for the dev build.
- WiX v7 and the .NET SDK only if building the MSI there.
- **Tablet emulator, sanity only** (the developer, 2026-11-29): one tablet profile, both
  orientations: Radar, Settings, notifications. It does not block the release; Android is used
  by the developer alone, on the phone, as the debug installation.

**Still open:** polling-v1.md implemented (15-minute background checks, Retry-After pause),
to verify; notifications-v1.md implemented, to verify (pop-ups on both platforms, open
or not); phone background notification, icons, dark mode, keyboard over the Settings field; Windows toasts from both copies
and same-version reinstall. Add and Remove in Settings now measured like the Radar's buttons
(2026-12-05): to look at on Windows and the phone.

## Earlier (2026-11-24)

**Next session: the Android pass on the phone** (the developer, 2026-11-24). The developer uses
alfiere themselves first, on Windows and the phone; the broadcasters are told only before the
public announcement, not now.

Done on 2026-11-24, all on branch `barnaba`, pushed or ready to commit:

- **Radar screen:** the Events tab renamed Radar (`RadarScreen`, `showRadar`); rows by engine,
  then playing first, then event; a green dot before playing engines, none off the board; a
  filled tonal "Watch" button for live games, outlined "Open" otherwise.
- **TCEC source** (tcec-v1.md): `schedule.json` plus `crosstable.json`, conditional requests,
  never `live.json`. `check` and `contractTest` pass; TCEC shows nothing because the Cup final is
  over.
- **Sources settled:** CCC out (chess.com's terms), Lichess postponed; see Next.
- **Releases:** an unsigned zip of `createDistributable`'s folder, no MSI.
- **Toasts** seen working on Windows with real events.
- After the folder rename, a stale build broke `assembleDebug` (classes under the old
  `C:\dev\porreca` path): `./gradlew --stop` then `./gradlew clean` fixed it.

For the phone pass, the commands:

- `./gradlew :androidApp:installDebug`
- `adb logcat --pid=$(adb shell pidof -s io.github.cigizeta.alfiere.dev)` (the debug build's id,
  since 2026-11-29)

What to check, in order: (1) first start: the notification permission prompt, Radar filled from
the sources; (2) Settings: watch list (the help section was removed, the developer, 2026-11-29);
(3) background: with alfiere closed, a real change gives one notification on the "Events"
channel, a tap opens Radar, "Close" or a swipe dismisses it; WorkManager may take an hour or
more for the first run; (4) no notification while alfiere is in the foreground; (5) icons:
launcher, themed (monochrome), and above all whether the 24 dp notification icon is readable;
(6) dark mode: the green dot and the Watch button.

## Earlier (2026-11-23)

**The rename to alfiere** (rename-v1.md, in `done/`): repository renamed on GitHub, old Windows
identities uninstalled, folders moved, code, identities, README and CLAUDE.md swept. The older
`active/` plans keep "porreca" as history, by the developer's choice. Also fixed: the packaged exe
lost the data folder's backslashes in its `.cfg` (`C:devalfieredata`); `devDataDir` now uses
forward slashes. The archived logo is deleted, with its references updated. If not yet seen:
`alfiere.exe` started from the repository creates no `devalfieredata/`, and any stray
`devalfieredata` or `devporrecadata` the background task left in its start folder is deleted.

ccrl-live-v1.md approved and built on Windows the same day: toast spike (FFM), core (matching,
detection, HTTP, SQLDelight, checker), Events as a state, one notification per check opening
alfiere, `alfiere:` scheme, single window, background task always on, 5-minute checks while
visible, contract test. `check`, `contractTest`, `assembleDebug` and `lintDebug` pass. Not yet:
the full Windows verification since the last redesign (toast with alfiere closed, click opens
alfiere, silence while open), left to happen on its own with the next real event (the developer,
2026-11-23); and the Android pass on the phone, "much much later". Read native-rewrite.md
(goals, platforms, decisions) and ccrl-live-v1.md before anything else. Work happens on branch
`barnaba`.

## Next

- **No releases** (the developer, 2026-11-29): alfiere is for the developer alone; squash merges
  to `main`, the repository public as-is. The older items below about releases, announcements
  and testers are superseded. Windows is almost done; once alfiere stabilizes, the developer's
  PCs run only the MSI build, dev builds stay for development.

- **Phase 1** (ccrl-live-v1.md): ccrl.live events: adapter, watch list, detection and dedup,
  Events and Settings screens, Android job, Windows toast spike then toasts and task, contract
  test. Done on Windows; the phone pass is next.
- **Phase 2:** Myracle done (myracle-v1.md, `/api/overview`); TCEC done (tcec-v1.md,
  `schedule.json` and `crosstable.json`, never `live.json`). Phase 2 is complete for now.
- **CCC: not supported** (the developer, 2026-11-24). chess.com's terms forbid automated access
  outside its Published-Data API without written permission (user agreement 2.B, 4.C, 4.D); the
  API has no CCC data (checked 2026-11-24); CCC has no feed or relay outside chess.com. chess.com
  is not to be asked. Revisit only if chess.com publishes CCC data openly.
- **Lichess: postponed** (the developer, 2026-11-24): its broadcasts are mostly human events, and
  finding an engine means reading every broadcast's players. Build it if a real engine event
  there is ever worth following.
- **TCEC unfinished games: verified** (2026-12-18, Season 30 Entrance League). In progress:
  `"Result": "*"`, a `Start`, `"Termination": "in progress"`; future: only `White`, `Black`,
  `Game`. The parser's assumptions hold, and the Radar showed the live game.
- **Radar screen** (the developer, 2026-11-24): the Events tab renamed Radar; rows sorted by
  engine, then playing before off the board, then event; a green dot for playing engines; a
  filled tonal "Watch" button for live games, outlined "Open" for events. Done.
- **Radar header with several sources** (the developer, 2026-11-23): one line, "Last
  checked at <timestamp>", naming only the unreachable sources; each row's button names its source. Done.
- **Phase 3:** the Android pass on the phone.
- **Tablets, unverified** (the developer, 2026-11-29): phones are locked to portrait at runtime
  (smallest width under 600 dp); tablets and unfolded foldables rotate freely, relying on the
  600 sp content width limit, checked only on Windows at similar widths. Check once with a tablet
  emulator on the second machine, if the developer allows an emulator for that.
- **Upcoming events, maybe later:** CCRL's discussion board has working phpBB Atom feeds (forum 7,
  CCRL Public; per-topic feeds) with participants and schedules in Graham Banks' event threads;
  TCEC and CCC publish schedules. Knowing an event before it starts would come from there.
- **App icons** (icons-v1.md): Windows done and verified (window, exe, toast; `.ico` rendered by
  the build); Android written (adaptive, monochrome, notification), to check in the Android pass,
  especially whether the 24 dp notification icon is readable.
- **New logo** (logo-v2.md, the developer, 2026-11-23): the bishop head with the open slit, in
  all four files and the Android icons. Done.
- **A new name** (rename-v1.md, the developer, 2026-11-23): **alfiere**, Italian for the bishop,
  replacing "porreca". Repository renamed, code, identities and docs swept; to verify: `check`,
  `contractTest`, `createDistributable`, then a run.
- **Contract-test workflow:** scheduled in Actions once the repository is public; until then
  `./gradlew :core:contractTest` by hand.
- **Android pass:** one dedicated test pass on the phone.
- **Myracle's other hosts:** `myracle.cc` verified 2026-11-23 (Myracle Broadcast, run by a CCRL
  tester, showing games from Martin Sedlak's Myracle GUI). `chessengines.stream` serves the same
  app, maybe the same data: add it only if someone needs it. `xyzzy.me.uk` was down: unverified.
- **NOTICE:** third-party credits, once dependencies bring their own.
- **Going public:** restore CI's push and pull request triggers in `ci.yml`. No announcement.
- **Custom node-tlcv servers, postponed** (the developer, 2026-11-23): no server other than
  ccrl.live is known to test against. Build the Settings section (a list of URLs, stored in the
  database) if a real one is ever wanted. The checker already takes a list of `TlcvServer`s, so
  the cost stays low.
- **The Windows MSI** (msi-v1.md, the developer, 2026-11-29): the build the developer's PCs run
  once alfiere stabilizes; dev builds have their own identity (`io.github.cigizeta.alfiere.dev`,
  "alfiere (dev)"). Built, installed and uninstalled cleanly on 2026-11-29; still to see: the
  two copies' toasts side by side with a real game. Maybe later: the dialogs' banners drawn
  from the logo instead of WiX's stock ones.
- **Toasts seen working** (the developer, 2026-11-24): background toasts appeared on real events
  several times. Still to note when it happens: a click with alfiere closed opens it.
- **Superseded on 2026-11-29 by "No releases"** (kept in Git history): the zipped-folder release,
  telling the broadcasters before an announcement, the announcement on the CCRL forum and
  TalkChess with CCRL testers as early testers, unsigned GitHub Releases and free signing
  through SignPath, app stores.
