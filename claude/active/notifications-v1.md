# notifications-v1: notifications pop up, even with alfiere open

Agreed with the developer on 2026-11-29.

## The basis

alfiere is not an app that stays open. It works through notifications: one pops up, the
developer clicks it, alfiere opens on Radar, the developer acts (opens the game or the event)
and closes alfiere. The notification is the main interface.

## What is wrong today

- **Android never pops up:** the "Events" channel is `IMPORTANCE_DEFAULT`, which gives only a
  status bar icon and a sound. A pop-up (heads-up) needs `IMPORTANCE_HIGH`.
- **Android is silent while open:** the notifier fires only for background checks with alfiere
  not in the foreground (`background && !foreground` in `Background.kt`).
- **Windows is silent while open:** the window's own checks use `silentNotifier`, and a
  `--check` that finds the window open hands it the update and shows no toast. Toasts do pop up
  otherwise (`scenario="reminder"`, they stay until acted on).

## Decisions

- **Every check that finds a change notifies**, whether alfiere is open or not, on both
  platforms. "Notify changes only" stays: a state the previous check already had never
  notifies.
- **Clicking** opens Radar, or brings an open alfiere to the front on Radar, as today.
- **Android channel:** `IMPORTANCE_HIGH`, still named "Events". Android never raises the
  importance of an existing channel, so the channel gets a new id (`events-popup`); the old
  `events` channel is deleted at startup, so Settings lists only one.
- **Windows Do Not Disturb or Focus** can keep a toast in the Notification Center without
  popping it up. That is Windows' choice, not alfiere's; nothing in code.

## Steps

1. **Android** (`androidApp/.../Background.kt`, `MainActivity.kt`):
   - The channel: new id, `IMPORTANCE_HIGH`, name "Events"; `deleteNotificationChannel("events")`
     where the channel is created.
   - The notifier: drop the `background && !foreground` condition; foreground checks notify too.
   - `Radar.foreground` stays only if something else still reads it; otherwise removed.
2. **Windows** (`desktopApp/.../Main.kt`):
   - The window's checks (`checkNow`) use the toast notifier; `silentNotifier` removed.
   - `backgroundNotifier`: send `Instance.UPDATE` to an open window and show the toast as well,
     instead of returning after the send.
   - A toast click with the window open: raises it on Radar (already the case through the
     `alfiere:` scheme and `Instance`; to verify).
3. **Docs:** CLAUDE.md (User Interfaces: "it stays until acted on"; nothing says silent while
   open, check again), README ("none is shown while alfiere is open" removed), and the comments
   in `Main.kt`, `Background.kt`, `Platform.kt` that describe silence while open.
4. **Tests:** none of this is in `core/`, so `./gradlew check` only guards against breakage.

## Addendum, 2026-12-05: a new notification replaces the previous one

Agreed with the developer on 2026-12-05. A notification describes the state at one check, so
an older one is stale once a newer one arrives; apps that report state replace, only apps
whose notifications are separate items (messages, mail) stack them.

- **Android:** already the case: every notification is posted with the same id.
- **Windows:** every toast gets the same `Tag` and `Group` (`IToastNotification2`, set before
  `Show`), so Windows removes the previous one from the Notification Center and pops up the new
  one. The release and dev copies have different AppUserModelIDs, so neither replaces the
  other's toast.
- **Verify:** two checks with changes in a row leave one alfiere toast in the Notification
  Center, the newer.

## Addendum 2, 2026-12-05: a check the user asked for does not pop up

Agreed with the developer on 2026-12-05, after a pull on the phone and "Check now" on Windows
both popped up a notification over the Radar that already showed the game.

- **Automatic checks** (the 15-minute job, the task) pop up a new game, as before, whether
  alfiere is open or not.
- **Checks the user asked for** ("Check now", a pull) post the notification quietly: no pop-up,
  no sound, but listed in the Notification Center or the shade, so it still shows every game
  once alfiere is left. Superseded, see notification-names.md: they never create one, and
  `QUIET` is gone.
- **The notifier's deliveries:** `POP_UP`, `QUIET`, `UPDATE` (games ended: only if still
  showing). Android's quiet first post: a group alerting only for its summary, never posted.
  Windows': `SuppressPopup`.

## Verification

- Windows, dev build: with the window open, a check that finds a real change (a watched engine
  starting or ending a game) pops up a toast; adding an engine to the watch list is no change,
  since both sides of the comparison use the current list; clicking it brings the window to Radar. With
  the window closed, the hourly task still pops one up.
- Phone, `installDebug`: the same with alfiere open and closed; the notification slides down
  from the top; Settings, Notifications lists one "Events" channel.
