# Logo -- v2

Status: approved by the developer on 2026-11-23 and applied the same day. Supersedes logo.md (the
two-chip logo), whose files are kept in `logo/archive/`.

## The problem

The two-chip logo looked small and unreadable as an icon: in the title bar and the taskbar
(16 to 32 px) its two chips filled only a strip of the square, and their pins, borders and pieces
blurred.

## What was tried, and why it failed

- **A radar** (scope, sweep, a piece as the blip; a hostile contact; a stripped-down radar): any
  piece on a scope read as a picture pasted on a picture; arcs from a corner read as a
  broadcaster, the opposite of a radar.
- **A bell, a spyglass, a watchtower, an eye, binoculars, a dish, a TV antenna, a target with a
  piece or a board, a spider chart, an owl:** either too detailed, or a symbol of something else
  (an eye is surveillance; arcs are sending).
- **Tall chips, a two-square board, one chip with a piece, an empty chip:** better, but every
  detail (pins, outlines) vanished at 16 px, and the pins kept the body from filling the square.
- **A whole bishop:** at 16 px it read as a king, a warrior, or a pawn, depending on its details.

## The rule learned

At 16 px only one bold shape survives. Crop it to its distinctive part (as a horse-head icon is
only the head) and keep a single detail that cannot turn into something else.

## The logo

The head of a bishop: ball, and mitre with an open diagonal slit, white with one outline, filling
the square's height, on a transparent background. Drawn by hand for porreca on a 45-unit box
(no piece set or font traced), so no third-party credit. The slit is part of the outline path
(the mitre's curve split at t = 0.25 and 0.5), so its corners join cleanly.

- Four files, as before: `logo-{light,dark}-{small,large}.svg`, `viewBox="16 16 224 224"`.
  Light outline `#0f172a`, dark `#94a3b8`; small outline 1.2 units, large 0.8.
- The Windows icons are rendered from the small files at build time (iconGen), unchanged.
- The Android icons are hand translations: adaptive foreground (white head with outline on
  `#f1f5f9`), monochrome and notification (one solid colour, slit cut out).

## Meaning

A nod to Marco Girolamo Vida, Bishop of Alba, whose *Scacchia Ludus* (1527) sang of chess. The
developer plans a name inspired by him; that is a separate design (TODO.md).
