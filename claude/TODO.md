# TODO

Loose, running list of outstanding action items -- not full designs (those live in
`active/`/`done/`/`archived/`), just things not to forget.

## 2026-11-21: repository set up, before the first commit

- **CLAUDE.md:** the two pasted files unified into one, with the rules that fit porreca taken from
  Fattorini's CLAUDE.md. Done.
- **README:** in Fattorini's style: logo, title, license badge, prose. A release badge comes with the
  first release. Done.
- **The logo** (logo.md): `logo/logo-{light,dark}-{large,small}.svg`, checked in a browser by the
  developer, the old `logo.svg` gone. Done; logo.md to move to `done/`. The favicon waits for the
  web cockpit.
- **Repository files:** `.gitattributes` (LF stored, `*.sh` LF, Windows scripts CRLF), `.gitignore`
  (`/data/`, dependencies, build output, `.env`, Claude's local settings), `.vscode/settings.json`
  (Git Bash terminal, workspace TypeScript), `.claude/settings.json` (Bash, PowerShell,
  NotebookEdit and Monitor denied; Edit and Write ask; WebSearch and VS Code diagnostics allowed).
  Done.
- **The name and logo for forks:** as Fattorini, a term under AGPLv3 section 7(e) grants no right to
  the name or logo for a modified version (the developer, 2026-11-21). In the README's License
  section, CLAUDE.md and the logo files' comments. Done.
- **TypeScript execution:** compile with `tsc`, or run `.ts` directly with Node's type stripping
  (which would raise the minimum Node). Decides `scripts`, `bin`, `tsconfig.json` and `engines`. A
  design before any code.

## Next

- **Version:** CalVer `YYYY.M.N`, `2026.11.0` now; bump to `2026.12.0` in December.
- **Toolchain:** `package.json` written (`porreca`, `2026.11.0`, `AGPL-3.0-or-later`, `"type": "module"`,
  `"private": true` until release, `engines.node` `>=22`; no `bin`, `scripts` or dependencies yet).
  `mise.toml` with Node's current Active LTS (`mise use node@lts`) still to create.
- **NOTICE:** third-party credits, once bundled dependencies (`chessground`, `chess.js`) bring their
  own; until then the README's Acknowledgments credit Cburnett.
- **CI:** `.github/workflows/ci.yml`, Windows, Linux and macOS, Node through `jdx/mise-action`, plus
  Node 22 as the users' minimum.
- **Myracle, before going public:** the `myracle` adapter's hosts (`myracle.cc`,
  `chessengines.stream`, `xyzzy.me.uk`) and its JSON/SSE feeds came from the pasted CLAUDE.md and are
  unverified. Myracle is Martin Sedlak's tournament GUI, apparently independent of CCRL. Confirm
  before the repository, its About text or the README name it as a broadcaster.
- **Wire formats:** inspect the live payloads of each broadcaster and rating list before writing its
  adapter (CLAUDE.md, convention 6). A design document in `active/` first.
