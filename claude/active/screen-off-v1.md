# screen-off-v1: background checks keep running with the screen off

Agreed with the developer on 2026-12-05.

## The problem

A notification is posted fine with the screen off; what fails is the check that would post it.

- **Windows:** `schtasks /Create` with command-line flags takes Task Scheduler's defaults,
  among them "start only on AC power" and "stop if the computer switches to battery". An
  unplugged laptop runs no check at all. A check missed while the PC slept is not caught up
  either.
- **Android:** Doze (screen off, phone still) defers WorkManager jobs to maintenance windows,
  spaced further and further apart, an hour and more.

## Decisions

- **Windows: the task from an XML definition** (`schtasks /Create /XML`), the only way to set
  these options without admin rights or COM: every 15 minutes, indefinitely; runs on battery and
  keeps running when the power is unplugged; `StartWhenAvailable`, so a start missed while asleep
  runs at wake-up; **no** `WakeToRun` (waking the PC every 15 minutes is too much; an event is
  long enough to be caught at wake-up); `MultipleInstancesPolicy` `IgnoreNew`; a 5-minute
  execution limit, so a stuck check never blocks the next ones. Runs as the current user,
  interactive, least privilege, as today. The XML goes to a temporary file (UTF-16, as
  schtasks expects), deleted right after.
- **Android: ask once for the battery optimisation exemption**
  (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, permission
  `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`; allowed for an app outside Google Play). Asked at
  start, after the notification permission prompt has been answered, and only once: a
  declined request is remembered and not repeated (the user can still change it in the
  system's settings). Doze still slows jobs somewhat even then; exact alarms would go against
  "nothing resident" and are not used.

## Steps

1. `desktopApp/.../Task.kt`: `ensure` writes the XML and runs `schtasks /Create /F /TN <task>
   /XML <file>`.
2. `androidApp/src/main/AndroidManifest.xml`: the permission.
3. `androidApp/.../MainActivity.kt`: after the notification prompt (or at once if already
   granted), the exemption request, if not already exempt and not asked before.
4. CLAUDE.md, Core Goals 4: one line on battery and sleep.

## Verification

- Windows: `./gradlew :desktopApp:createDistributable`, then start its `alfiere.exe` (`run`
  has no exe, so it never touches the task); in Task Scheduler the dev task's Conditions tab
  shows "Start only if on AC power" unchecked, Settings shows "Run task as soon as possible
  after a scheduled start is missed" checked. Seen on 2026-12-05. Still to see: on a laptop,
  unplugged, the task's history shows runs.
- Phone: `installDebug` on a fresh install: the notification prompt, then the battery dialog,
  once; Settings, Apps, alfiere (dev), Battery shows "Unrestricted".
