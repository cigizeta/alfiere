# Scaffold v1

Status: done and verified 2026-11-21: typecheck and tests pass locally, CI green on Windows, Linux
and macOS. Branch: `achille`.

## Progress (resume here)

Paused 2026-11-21. Done so far, on `achille`:

- Developer machine: mise installed (winget), Volta uninstalled and gone from PATH, Node 26.13.1
  installed through mise.
- `mise.toml` pins `node = "26.13.1"`.
- CalVer switched to `YY.M.N` (`package.json` at `26.11.0`) for MSI compatibility.
- `engines.node` raised to `>=26`; CLAUDE.md records the toolchain (type stripping, `tsc --noEmit`,
  `node:test`).
- Per-file license headers dropped (CLAUDE.md, *Licensing & Dependency Hygiene*).

Steps 1 to 6 applied: `.gitattributes`, `.gitignore` and `TODO.md` already existed and were
brought in line with this plan; typecheck and the smoke test pass locally. Step 7 written with
`actions/checkout@v6` and `jdx/mise-action@v4`, the current majors on 2026-11-21. Next: a green CI
run on all three operating systems.

## Goal

Turn the repository from docs-only into a project where `npm test`, `npm run typecheck` and
`npm start` run on Windows, Linux and macOS, locally and in CI, before any feature code exists.

## Decisions already taken

- Node is pinned with mise in `mise.toml` (`node = "26.13.1"`, committed); `engines.node` is `>=26`.
- `.ts` files run directly through Node's built-in type stripping: no build step, no `tsx`, no `dist/`.
- `tsc` only type-checks (`noEmit`). Relative imports name the real file (`./db.ts`).
- Tests use the built-in `node:test`, colocated as `src/**/*.test.ts`.
- The frontend bundler (esbuild or Vite) is decided later, with the web slice, along with a second
  tsconfig for `public/` (DOM types).

## Steps

Each step is one commit. Claude writes the files after approval; the developer runs the commands.

### 1. `.gitattributes`

As CLAUDE.md prescribes: LF in the repository, native endings on checkout, with fixed exceptions.

```
* text=auto

*.sh   text eol=lf
*.bat  text eol=crlf
*.cmd  text eol=crlf
*.ps1  text eol=crlf

*.png  binary
*.ico  binary
*.db   binary
*.sqlite binary
```

SVGs stay text (they are XML and diff well). After committing, `git add --renormalize .` checks
that nothing already committed changes; with only Markdown, JSON, TOML and SVG so far, nothing
should.

### 2. `.gitignore`

```
node_modules/
data/
coverage/
*.log
.env
.claude/settings.local.json
```

`data/` holds the developer's SQLite database, saved PGNs and real config (CLAUDE.md,
*Development Environment*). `.env` is listed defensively, although nothing reads one yet.

### 3. Dev dependencies

```bash
npm install --save-dev typescript @types/node@26
```

This creates `package-lock.json`, which is committed (CI uses `npm ci`).

Installed 2026-11-21: `typescript` 7.0.2 (the native Go port, now the standard `tsc`) and
`@types/node` 26.6.6. TypeScript 7 dropped `target: es5`, `baseUrl`, `downlevelIteration` and the
`amd`/`umd`/`systemjs` modules; the tsconfig below uses none of them, and `erasableSyntaxOnly`
dates from 5.8. Running `tsc` in step 5 confirms it accepts the options.

### 4. `tsconfig.json`

```json
{
  "compilerOptions": {
    "target": "esnext",
    "module": "nodenext",
    "moduleResolution": "nodenext",
    "lib": ["esnext"],
    "types": ["node"],
    "strict": true,
    "noUncheckedIndexedAccess": true,
    "noEmit": true,
    "allowImportingTsExtensions": true,
    "erasableSyntaxOnly": true,
    "verbatimModuleSyntax": true,
    "skipLibCheck": true,
    "forceConsistentCasingInFileNames": true
  },
  "include": ["src"]
}
```

Why the less common options:

- `allowImportingTsExtensions`: lets imports say `./db.ts`, which is what Node itself resolves.
- `erasableSyntaxOnly`: rejects `enum`, `namespace` and parameter properties, which type stripping
  cannot run. Use union types and plain objects instead of enums.
- `verbatimModuleSyntax`: forces `import type` for type-only imports, which stripping needs to
  drop them safely.
- `noUncheckedIndexedAccess`: parsers index into arrays and records a lot; this makes a missing
  element a type error instead of a runtime `undefined`.

### 5. `package.json` scripts

```json
"scripts": {
  "start": "node src/index.ts",
  "typecheck": "tsc",
  "test": "node --test \"src/**/*.test.ts\""
}
```

The glob is quoted so Node expands it itself, the same way on every OS and shell (npm runs
scripts through `cmd.exe` on Windows). `start` has nothing to run until the first slice adds
`src/index.ts`.

A placeholder `src/smoke.test.ts` (one trivial `node:test` assertion) proves
the pipeline end to end; it is deleted once real tests exist.

### 6. `claude/` folders

- `claude/TODO.md`: the backlog (below).
- `claude/active/`: this file.
- `claude/done/` and `claude/archived/`: no `.gitkeep` (the developer, 2026-11-21); an empty
  folder simply appears in Git with its first document.

Initial `TODO.md`:

- First slice: `tlcv` adapter for `ccrl.live`, SQLite pairing deduplication, one OS toast when a
  watched engine starts a game. Inspect the live Socket.IO payloads first.
- Web cockpit: server choice (Hono or `node:http`), frontend bundler, `public/` tsconfig.
- Rating lists adapter.
- `NOTICE` file with third-party attributions.
- Release packaging, including the MSI that motivated `YY.M.N` versioning.

### 7. CI: `.github/workflows/ci.yml`

```yaml
name: ci

on:
  push:
  pull_request:

jobs:
  test:
    strategy:
      fail-fast: false
      matrix:
        os: [windows-latest, ubuntu-latest, macos-latest]
    runs-on: ${{ matrix.os }}
    steps:
      - uses: actions/checkout@v6
      - uses: jdx/mise-action@v4
      - run: npm ci
      - run: npm run typecheck
      - run: npm test
```

`mise-action` reads `mise.toml`, so CI runs exactly the pinned Node. Check the current major
versions of both actions before committing; pinning them by commit SHA can come later with the
release workflow.

## Verification

Done when, on `achille`:

- `npm run typecheck` and `npm test` pass locally in Git Bash.
- The CI run for the pushed branch is green on all three operating systems.

Then this file moves to `claude/done/`.
