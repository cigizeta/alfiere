# TODO

Loose, running list of outstanding action items -- not full designs (those live in
`active/`/`done/`/`archived/`), just things not to forget.

## 2026-11-21: repository set up

- **CLAUDE.md:** the two pasted files unified into one, with the rules that fit porreca taken from
  Fattorini's CLAUDE.md. Done.
- **README:** in Fattorini's style: logo, title, license badge, prose. A release badge comes with the
  first release. Done.
- **The logo** (logo.md, in `done/`): `logo/logo-{light,dark}-{large,small}.svg`, checked in a
  browser by the developer. Done. The favicon waits for the web cockpit.
- **Repository files:** `.gitattributes`, `.gitignore`, `.vscode/settings.json`,
  `.claude/settings.json`. Done.
- **The name and logo for forks:** a term under AGPLv3 section 7(e) grants no right to the name or
  logo for a modified version (the developer, 2026-11-21). Done.
- **Version:** CalVer `YY.M.N`, `26.11.0` now (an MSI `ProductVersion` caps major and minor at 255);
  bump to `26.12.0` with the first change in December. Done.
- **Toolchain:** Node 26.13.1 pinned in `mise.toml`, `engines.node` `>=26`; `.ts` run through Node's
  type stripping, `tsc --noEmit` type-checks, tests on `node:test`. Done.
- **Scaffold** (scaffold-v1.md): `tsconfig.json`, scripts, smoke test, CI green on Windows,
  Linux and macOS. Done.

## Next

- **First slice:** `tlcv` adapter for `ccrl.live`, SQLite pairing deduplication, one OS toast when a
  watched engine starts a game. Inspect the live Socket.IO payloads first.
- **Web cockpit:** server choice (Hono or `node:http`), frontend bundler, `public/` tsconfig.
- **Rating lists adapter.**
- **NOTICE:** third-party credits, once bundled dependencies (`chessground`, `chess.js`) bring their
  own; until then the README's Acknowledgments credit Cburnett.
- **Release packaging** (release-v1.md): design agreed, applied after the first slice; the MSI later,
  on top of it.
- **Myracle, before going public:** the `myracle` adapter's hosts (`myracle.cc`,
  `chessengines.stream`, `xyzzy.me.uk`) and its JSON/SSE feeds came from the pasted CLAUDE.md and are
  unverified. Myracle is Martin Sedlak's tournament GUI, apparently independent of CCRL. Confirm
  before the repository, its About text or the README name it as a broadcaster.
- **Wire formats:** inspect the live payloads of each broadcaster and rating list before writing its
  adapter (CLAUDE.md, convention 6). A design document in `active/` first.
