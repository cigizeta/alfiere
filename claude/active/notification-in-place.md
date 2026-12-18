# The notification updates in place

Decided with the developer, 2026-12-17.

## Why

On the phone the notification once vanished while the developer was reading it: a background
check had found no game left and removed it, as the rule says. Alfiere cannot know the user is
looking. Looking at it showed a worse, more frequent case: a silent update makes the
notification blink (below).

## The group fix (Android)

Today a silent update moves the notification into a `quiet` group (alerts only for a summary
that is never posted), while a pop-up has no group. Android treats a group change as a new
notification: it removes the old one and posts the new one, so in the shade it blinks, jumps
and collapses. This happens on every game ending while others go on, and on every new game
after such an update.

Common practice (downloads, music, live scores, rides): the same id and the same group on every
post, and `setOnlyAlertOnce(true)` on the updates that must not alert.

- `Delivery.UPDATE` only touches a notification still showing (checked first), so
  `setOnlyAlertOnce(true)` alone keeps it silent. The `quiet` group goes; every post has no
  group, and every replacement changes the text in place.
- A pop-up does not set `setOnlyAlertOnce`, so a new game still alerts.
- Windows needs no change: every toast already has the same tag and group.

## Removal stays

When no watched engine plays any more, the notification is still removed (the developer,
2026-12-17). Rejected: replacing it silently with a final state ("Games over", the names, gone
after an hour), as live scores and deliveries do. A notification still there when the user
expects none is as bad as one vanishing while read, and removal under the reader needs a check
to land in those very seconds.

## Code

- `androidApp/` (`Background.kt`): the `quiet` group and its constant removed;
  `setOnlyAlertOnce(true)` on `Delivery.UPDATE`; the comment says why.

## Verification

- `./gradlew :androidApp:assembleDebug`.
- Phone pass: a game ending while another plays changes the text in place, with no blink or
  sound; a new game after that still pops up with a sound.
