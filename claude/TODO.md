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
  Done.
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

## Resume here (2026-12-05)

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

**Housekeeping:** plans finished but still in `active/` (logo-v2, icons-v1 for Windows,
myracle-v1, tcec-v1, msi-v1) can move to `done/` once the developer agrees; TODO's "Next"
still lists releases, announcements and testers, superseded on 2026-11-29.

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
and same-version reinstall; Add and Remove in Settings still a fixed 104 dp (measure them like
the row buttons?); README status line outdated.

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
  finding an engine means reading every broadcast's players. Ask in the public announcement
  whether anyone follows engine events there; build it when someone names a real one.
- **TCEC, when its next event starts:** run `./gradlew :core:contractTest` and read its
  "unfinished:" lines, to confirm how a future game and a game in progress look in
  `schedule.json` (assumed: no `Result`, or `""`/`"*"`; a `Start` once started). Only finished
  games had been seen on 2026-11-24.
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
- **Android pass:** one dedicated test pass on the phone, before going public.
- **Myracle's other hosts:** `myracle.cc` verified 2026-11-23 (Myracle Broadcast, run by a CCRL
  tester, showing games from Martin Sedlak's Myracle GUI). `chessengines.stream` serves the same
  app, maybe the same data: add it only if someone needs it. `xyzzy.me.uk` was down: unverified.
- **NOTICE:** third-party credits, once dependencies bring their own.
- **Going public:** restore CI's push and pull request triggers in `ci.yml`; announce on the CCRL forum and TalkChess; early testers are CCRL testers and
  engine developers.
- **Tell the broadcasters, before announcing** (the developer, 2026-11-23): let each operator whose
  feed alfiere reads know what it reads, how often, and its `User-Agent`, so a change on either
  side is no surprise and they can object first. ccrl.live (`/broadcasts`, `/broadcasts/{port}/
  results`), Myracle Broadcast (`/api/overview`), TCEC (`schedule.json`, `crosstable.json`), and
  every source added later.
- **Custom node-tlcv servers, postponed** (the developer, 2026-11-23): no server other than
  ccrl.live is known to test against, and nobody has asked. In the public announcement, ask
  whether anyone runs a node-tlcv server they would like alfiere to watch; build the Settings
  section (a list of URLs, stored in the database) when a real one comes with a request. The
  checker already takes a list of `TlcvServer`s, so the cost stays low.
- **Windows releases: a per-user MSI from our own WiX source** (msi-v1.md, the developer,
  2026-11-29), replacing the zip below; with it, the dev build gets its own identity
  (`io.github.cigizeta.alfiere.dev`, "alfiere (dev)"). Windows built and installed with dialogs,
  uninstall clean (2026-11-29); still to see per msi-v1.md: the two toasts side by side with a
  real event. Android's `.dev` debug id comes with the phone pass. Maybe later: the dialogs'
  banners drawn from the logo instead of WiX's stock ones.
- **Superseded by msi-v1.md: a zipped folder, no MSI** (the developer, 2026-11-24; replaces the MSI
  plan of 2026-11-23; the reason restated 2026-11-25). Compose's `packageMsi` cannot run
  `alfiere.exe --uninstall` when alfiere is removed from Windows Settings, so an MSI would leave
  the Task Scheduler task and the registry entries behind, a clean uninstall it promises but
  cannot deliver; running it needs our own WiX build, which the developer rules out. A zip
  promises no more than it does. Smart App Control is no argument either way: it blocks any
  unsigned exe, and the audience (CCRL testers, engine developers running unsigned engines)
  very likely has it off. A release is `createDistributable`'s folder (`alfiere.exe` plus its Java runtime),
  zipped, with the README explaining: unzip anywhere, run `alfiere.exe` (it registers the
  background task and toast identity itself), and `alfiere.exe --uninstall` before deleting the
  folder. Release builds use `%LOCALAPPDATA%\io.github.cigizeta.alfiere`, not `data/`.
- **Toasts seen working** (the developer, 2026-11-24): background toasts appeared on real events
  several times. Still to note when it happens: a click with alfiere closed opens it, and no
  toast while it is open.
- **Signing** (the developer, 2026-11-23, the format updated 2026-11-24): the first release is an
  **unsigned zip on GitHub Releases**, with its SHA-256 in the notes; no money is spent on
  signing, ever. Unsigned means SmartScreen's "Windows protected your PC" (More info, Run anyway)
  on every new release, and an outright block where Windows 11's Smart App Control is on (the exe
  and the hourly `--check` alike). The free way out, once the repository is public: SignPath Foundation's free
  signing for open source projects, built in CI from the public repository. The Microsoft Store
  would also sign for free, but no store is planned: only if the community asks for one.
- **Later, maybe:** GitHub Releases (phase 4 of native-rewrite.md). App stores only if the
  community welcomes or asks for them (the developer, 2026-11-23); alfiere relies on shaky
  interfaces of other software, so store review would slow its fixes.
