# porreca's logo

**Status:** design approved by the developer (`logo/`, not `assets/`). The four files are written and
the README is updated. The developer checked all four in a browser and found them acceptable.
`logo/logo.svg` is gone. The favicon waits for the web cockpit.

## Current state

`logo/logo.svg`, a single file. It is the dark drawing: two IC chips on a dark slate badge, the Cburnett
White Bishop on a dark chip (left), the Cburnett Black Knight on a light chip (right). Problems:

- One colouring only: on a dark GitHub theme the dark badge merges with the page.
- The attribution text lost its `<metadata>` element and sits loose in the SVG.
- No `<title>`, no copyright line, colours repeated inline instead of named once.
- `README.md` and `CLAUDE.md` point to `assets/logo.svg`, which does not exist.

## Proposal (modelled on Fattorini's `logo/`)

### Files

Four plain files in `logo/`, `logo-{theme}-{size}.svg`, `theme` `light` or `dark`, `size` `large`
or `small`. No `@media` inside any file: every renderer must draw a file the same, and switching
happens outside (the README's `<picture>`, the web cockpit's CSS). `logo/logo.svg` is removed.
`logo/` stays the folder (not `assets/`), as in Fattorini; `README.md` and `CLAUDE.md` follow.

Each file carries `<title>porreca</title>`, a copyright and AGPL-3.0-or-later comment, a
`<metadata>` block with the Cburnett attribution, and a `<style>` naming each colour once by class.
Light and dark share the drawing exactly; only the `<style>` differs.

### Colourings

The chips keep their meaning in both themes: White's engine is the dark chip with the white bishop,
Black's engine the light chip with the black knight. Only the badge and the lines around the chips
change.

| Role | Dark | Light |
| --- | --- | --- |
| Badge | `#0f172a` | `#f1f5f9` |
| Pins | `#94a3b8` | `#64748b` |
| Left chip body / border / dot | `#1e293b` / `#10b981` / `#10b981` | `#1e293b` / `#10b981` / `#10b981` |
| Right chip body / border / dot | `#f8fafc` / `#94a3b8` / `#0f172a` | `#ffffff` / `#0f172a` / `#0f172a` |

The light colouring is the default, used wherever the theme is unknown (favicon, social preview).

### Sizes

- **Large:** the current drawing (three pins per side, full Cburnett detail). README, anything at
  200 px or more.
- **Small:** two thicker pins per side, thicker piece outlines, a square canvas with the drawing
  centred. Favicon of the web cockpit, anything under about 100 px.

### Where it goes

1. `README.md`: `<picture>` with `logo-dark-large.svg` for `prefers-color-scheme: dark`,
   `logo-light-large.svg` otherwise.
2. Web cockpit favicon: `logo-light-small.svg`, served locally (later, with `src/web/assets.ts`).
