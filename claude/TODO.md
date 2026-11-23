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

## Resume here (2026-11-23)

ccrl-live-v1.md approved by the developer 2026-11-23. Next: its first step, the Windows toast
spike. Read native-rewrite.md
(goals, platforms, decisions) and ccrl-live-v1.md before anything else. Work happens on branch
`barnaba`.

## Open questions

- **Toast click vs. button** (2026-11-23): the toast and its "Open" button both open the board
  now. The alternatives: the toast opens porreca's Events screen and the button the board, or no
  button. The developer waits for a Lichess notification to see how they handle it, then decides;
  Android follows the same choice.

## Next

- **Phase 1** (ccrl-live-v1.md): ccrl.live events: adapter, watch list, detection and dedup,
  Events and Settings screens, Android job, Windows toast spike then toasts and task, contract
  test.
- **Phase 2:** TCEC, CCC, Lichess, Myracle sources.
- **Phase 3:** the Android pass on the phone.
- **Upcoming events, maybe later:** CCRL's discussion board has working phpBB Atom feeds (forum 7,
  CCRL Public; per-topic feeds) with participants and schedules in Graham Banks' event threads;
  TCEC and CCC publish schedules. Knowing an event before it starts would come from there.
- **App icons:** Android adaptive icon and Windows `.ico` from `logo-*-small.svg`; own small doc.
- **Contract-test workflow:** scheduled in Actions once the repository is public; until then
  `./gradlew :core:contractTest` by hand.
- **Android pass:** one dedicated test pass on the phone, before going public.
- **Myracle, before going public:** the `myracle` adapter's hosts (`myracle.cc`,
  `chessengines.stream`, `xyzzy.me.uk`) and its JSON/SSE feeds came from the pasted CLAUDE.md and are
  unverified. Myracle is Martin Sedlak's tournament GUI, apparently independent of CCRL. Confirm
  before the repository, its About text or the README name it as a broadcaster.
- **NOTICE:** third-party credits, once dependencies bring their own; until then the README's
  Acknowledgments credit Cburnett.
- **Going public:** restore CI's push and pull request triggers in `ci.yml`; announce on the CCRL forum and TalkChess; early testers are CCRL testers and
  engine developers.
- **Later, maybe:** GitHub Releases (phase 4 of native-rewrite.md). Never app stores (the
  developer, 2026-11-23): porreca relies on shaky interfaces of other software.
