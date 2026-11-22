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
- **Skeleton** (skeleton-v1.md): phase 0, being applied.

## Next

- **Phase 1, first slice:** `tlcv` adapter for `ccrl.live` (inspect the live Socket.IO and HTTP
  payloads first), watch list, SQLite dedup, the Android live job, a game-start notification that
  opens the official viewer, its contract test. Check the Windows notification header in a
  `createDistributable` build.
- **Phase 2:** Home and Alerts screens, results.
- **Phase 3:** TCEC, CCC, Lichess, Myracle adapters.
- **App icons:** Android adaptive icon and Windows `.ico` from `logo-*-small.svg`; own small doc.
- **Contract-test workflow:** scheduled, daily, separate from `ci.yml`; with the first adapter.
- **Android pass:** one dedicated test pass on the phone, before going public.
- **Myracle, before going public:** the `myracle` adapter's hosts (`myracle.cc`,
  `chessengines.stream`, `xyzzy.me.uk`) and its JSON/SSE feeds came from the pasted CLAUDE.md and are
  unverified. Myracle is Martin Sedlak's tournament GUI, apparently independent of CCRL. Confirm
  before the repository, its About text or the README name it as a broadcaster.
- **NOTICE:** third-party credits, once dependencies bring their own; until then the README's
  Acknowledgments credit Cburnett.
- **Going public:** restore CI's push and pull request triggers in `ci.yml`; announce on the CCRL forum and TalkChess; early testers are CCRL testers and
  engine developers.
- **Later, maybe:** GitHub Releases (phase 4 of native-rewrite.md); app stores only if the
  community welcomes porreca.
