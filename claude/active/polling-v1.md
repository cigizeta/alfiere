# polling-v1: background checks every 15 minutes, a pause on Retry-After

Agreed with the developer on 2026-11-29.

## Decisions

- **Every 15 minutes in the background**, on both platforms, for every source, whatever is
  happening. alfiere has one user, so about 400 small requests a day over three servers is fair
  (the developer, 2026-11-29).
- **No schedule-based polling:** the feeds publish no future start times (CCRL's schedules are
  forum posts, Myracle has only `soon`/`idle`, TCEC's `schedule.json` only past starts), the
  load does not need it, and a wrong estimate misses an event.
- **A source that pushes back is paused:** a `429` or `503` pauses that source until its
  `Retry-After`, or for 1 hour without one. The other sources go on. The pause is clamped to
  between 15 minutes and 24 hours, so a broken header neither hammers nor silences a source for
  good. A paused source counts as unavailable on Radar, its state kept, and no false alert.
- **Android:** 15 minutes is WorkManager's minimum; Doze may still batch it further. Nothing
  resident is added.
- **The in-app checks stay as they are:** at start, on each return (not within a minute of the
  last), every 5 minutes while visible, and "Check now". A paused source is skipped by these
  too, "Check now" included.

## Steps

1. **`core/.../http/Http.kt`:** `Fetched.Failed` gains `retryAfterMs: Long?`, the absolute time
   until which to wait, set for `429` and `503` only. `Retry-After` is read in both forms,
   delta-seconds and HTTP-date; unreadable or missing gives 1 hour. Clamp as above. `Http`
   takes a clock for this.
2. **Store:** a `pausedUntil` per source (nullable), with a SQLDelight migration. Set on a
   pushback, cleared by the next successful check of that source.
3. **`core/.../checker/Checker.kt`:** before a source, if `now < pausedUntil`, skip it: state
   kept, `SourceState.UNAVAILABLE`, log line "paused until <time> (HTTP 429)". On a `Failed`
   with `retryAfterMs`, record the pause. The TCEC check, which makes two requests, stops at the
   first pushback.
4. **Windows** (`desktopApp/.../Task.kt`): `/SC MINUTE /MO 15` instead of `/SC HOURLY`. `ensure`
   runs at every start with `/F`, so an existing task is replaced; to verify that the interval
   really changes on an existing task.
5. **Android** (`androidApp/.../Background.kt`): `PeriodicWorkRequestBuilder(15, MINUTES)`, and
   `ExistingPeriodicWorkPolicy.UPDATE` instead of `KEEP`, so the scheduled hourly job takes the
   new interval.
6. **Docs:** CLAUDE.md (Core Goals 4 "about hourly", convention 3 "about hourly in the
   background"; add the Retry-After pause to convention 3), README ("about once an hour"), code
   comments saying "hourly".
7. **Tests** (`commonTest`): `Retry-After` parsing (seconds, HTTP-date, garbage, missing),
   clamping, a paused source skipped and its state kept, the pause cleared after a success, the
   other sources unaffected.

## Verification

- `./gradlew check`.
- Windows: after a start, Task Scheduler shows the task repeating every 15 minutes; the check
  log gains a line per source every 15 minutes.
- Phone: `adb shell dumpsys jobscheduler` (or the log) shows the 15-minute job.
