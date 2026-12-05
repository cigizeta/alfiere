# status-v1: one status line per source on the Radar

Agreed with the developer on 2026-12-05.

## Today

One line above the rows: "Last checked at <time>", plus "; unreachable: <sources>" in the
error colour when some failed.

## Decisions

- **One line per source**, always, in the order alfiere checks them (ccrl.live, myracle.cc,
  tcec-chess.com), named by their ids as on the row buttons. One fixed shape: a problem shows by
  wording and colour, never by a different layout.
- **The wording:**

| State | Line | Colour |
|---|---|---|
| fine | `ccrl.live checked at 09:42` | neutral |
| failed | `myracle.cc unreachable at 09:42` | error |
| feed changed | `tcec-chess.com format changed at 09:42` | error |
| paused (429, 503) | `tcec-chess.com paused until 10:42` | neutral: the broadcaster asked |
| never checked | `ccrl.live not checked yet` | neutral |

- "at <time>" for today, "on <date and time>" for earlier days. The time in the system's short
  format on both platforms: Windows drops its "2026-11-23 09:42:07 CET", heavy three times over.
- **No last-success time** on failure lines: it would wrap them to two lines on a phone.
- **Windows' "Check now"** stays right of the block, level with its first line, its right edge
  with the row buttons'. On Android, pulling the list down, as before.

## Steps

1. `ui/.../Platform.kt`: `timestamp(at)` gives the time alone today, date and time otherwise;
   `isToday(at)` picks "at" or "on".
2. `ui/.../RadarScreen.kt`: the header, one line per source of `DEFAULT_SOURCES`, from
   `store.sources()`.
3. `desktopApp/.../Main.kt` and `androidApp/.../MainActivity.kt`: the two functions, the
   system's short formats on both.
4. CLAUDE.md, User Interfaces: the header.

## Verification

- Windows, `run`: three lines; a source with no network (unplug) shows "unreachable" in the
  error colour; a paused source "paused until".
- Phone: the three lines fit one line each in portrait.
