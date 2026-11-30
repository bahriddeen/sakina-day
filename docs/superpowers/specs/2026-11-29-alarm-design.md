# Alarm mini-app (29 Nov 2026)

A project, about the size of Pomodoro and Qazo together.

## Intent

An alarm clock in More, laid out like the iPhone's. Any alarm can be made a **hard alarm**, which stops only after
tasks such as shaking the phone, scanning a barcode or solving math. The owner's reason: to wake up for Fajr, and to
use it for other things too.

## Goals

- It rings. A missed Fajr because of the phone's state (silent, asleep, restarted overnight, app closed) is the failure
  that matters most.
- A hard alarm can't be ended half asleep, and can never trap someone.
- Alarms can follow a prayer ("20 min before Fajr") and move with it every day.
- It looks and works like the iPhone's alarm.

## Non-goals

Blocking power-off, force stop or uninstall (it needs accessibility access); photo matching and finding household
items; squats (phones count them badly); sleep tracking; streaks and history; friends; a "skip next" button; timers,
stopwatch and world clock; a widget; printing QR codes; anything that needs internet.

## Anti-goals

- Ringing with no way to end it.
- Full volume nobody chose. The level is the owner's, per alarm.
- Any change to prayer reminders, task reminders, Pomodoro or backups, apart from the adhan rule below.
- A crash at start-up before the phone is first unlocked: it would take the whole app's alarms with it.

## Approaches

| | How the alarm rings and survives | Trade-off |
|---|---|---|
| 1 | Extend the prayer reminders | Least code. They play at notification volume, obey silent mode, and can't run before unlock |
| 2 | Move the whole database to storage readable before unlock | One copy. Notes and habits lose that protection; every backup path changes |
| **3 (picked)** | Own player, plus a small copy of only the alarms, readable before unlock | Two copies to keep in step; nothing else at risk |

The owner left the how to the builder, who picked 3. The owner picked the way out (below) from three options.

## What the owner decided

- iPhone alarm design; hard alarms with shake, barcode, math and other tasks; for Fajr and everything else.
- **Way out B:** after 2 minutes on a task, "I can't do this" offers math problems instead. 15 was too many: **4 to 10**.

Everything else here is the builder's proposal.

## Screens

Like Notes, Alarm has its own look rather than the app's: the iPhone Clock's layout and the Pretendard font already in
the app. Light and dark follow Appearance. The accent is the Clock's orange with the Ink theme and the theme's accent
with a colour theme (as decision 79 did for Notes). Times are 24-hour, like the rest of the app.

### Alarms (list)

```
 ‹  Edit                        +
 Alarms
 ┌ ! Alarms may not ring ────── › ┐     only when something blocks them
 PRAYER
 05:42                         (●)
 Fajr, 20 min before · every day
 hard: shake, barcode
 OTHER
 07:30                         (○)      off = grey
 Work · weekdays
```

- Prayer alarms first, then the others, each by time. A prayer alarm shows its next actual time.
- Tap a row to edit. Swipe left or use Edit to delete (no confirm, as on iPhone; a snackbar offers Undo).
- Saving or switching on says when it rings: "Rings in 7 h 12 min".
- Empty: "No alarms", with a + and a one-tap "Wake up for Fajr" suggestion (20 min before Fajr, every day, not hard).

### Edit alarm

A sheet with × and ✓, as on iPhone: the wheel, then rows.

- **Time | Prayer** switch above the wheel. Time: hour and minute wheels. Prayer: Fajr, Sunrise, Dhuhr, Asr, Maghrib,
  Isha or Last third of the night, and minutes before or after (0 to 120, steps of 5), with the resulting time shown.
- **Repeat** (days; none = once, then it switches itself off), **Label**, **Sound**, **Snooze**.
- **Hard alarm** switch. On, it shows Tasks, Are you up?, and Way out.
- **Volume** (10 to 100 %, default 80) and **Rise** (none, 30 s, 1 min, 5 min; default 30 s), **Vibrate** (on).
- **Test this alarm** rings it in 5 seconds with an End test button. **Delete alarm** in red for an existing one.

Snooze: on or off, 1 to 15 minutes (default 9). Ordinary alarms: no limit. Hard alarms: at most 1 to 3, default 1.

Without a saved location, Prayer is dimmed with "Set your city in Settings". Days for a prayer alarm are the prayer's
date, so a last third that falls on Sunday night counts as Monday's.

### Ringing (always black, over the lock screen)

```
        Fajr, 20 min before                  Fajr, 20 min before
              05:42                                05:42

        (    Snooze 9 min   )                (   Start: shake   )
        (  ›  slide to stop )                   Snooze · 1 left
           ordinary                                hard
```

- TalkBack gets a Stop button in place of the slider.
- Volume keys do nothing while it rings. Back and Home don't end it.
- On an unlocked phone in use, Android shows a heads-up notification instead of the page; tapping it opens the page. A
  hard alarm's notification has no Stop, and comes back if swiped away.

### Are you up?

After stopping a hard alarm, 3, 5 or 10 minutes later (default 5; can be Off): a soft chime and a page with a 100-second
countdown and "I'm up". No answer, and it rings again with every task.

### Sound

Three groups, each previewable at the alarm volume: **Sakina** (three tones made for this app), **Adhan** (the app's
recordings, Fajr version for Fajr alarms), **Phone** (the phone's alarm sounds). Plus None (vibrates only). The sound
loops. If it can't be opened, the first Sakina tone plays.

### What blocks alarms

The card opens a page listing only what is wrong, each with a button to fix it: notifications off, full-screen alarms
off (Android 14+), exact alarms off (Android 12), battery optimisation on, Do Not Disturb on total silence, and on
Xiaomi, Redmi and POCO the phone's "Show on lock screen" and "Open new windows while running in the background", and
on every maker's phone that has it Autostart (asked once each, since they can't be read reliably). Settings › Reminders
leads here too when exact alarms, the battery or Autostart may hold reminders back.

## Tasks

Up to three per alarm, in order. Each can be tried from its settings. A task's settings:

| Task | Choices (default) | Done when |
|---|---|---|
| Math | Easy, Medium, Hard (Medium); 1–10 problems (3) | All answered right. A wrong answer clears the field, same problem |
| Shake | 10–200 (30); Gentle, Normal, Strong (Normal) | That many shakes |
| Barcode / QR | One or more saved codes | Any one of them is scanned. Has a torch button |
| Steps | 10–100 (20) | That many steps, counted from the motion sensor (no permission needed) |
| Memory | 3×3, 4×4, 5×5 (4×4); 1–5 rounds (2) | Tiles shown for 3 s, then tapped. A mistake shows a new pattern |
| Typing | A phrase, 1–5 times (1) | Typed the same; capitals, apostrophe shapes and Uzbek spelling ignored |

- Math has its own number keys, so it needs no keyboard. Easy is like 14 + 8, Medium 7 × 8 + 13, Hard 23 × 7 − 38;
  answers are never negative.
- Memory lights 3, 5 or 7 tiles on the 3×3, 4×4 and 5×5 boards.
- Typing phrases are at most 80 characters.
- Typing's phrase starts as "Prayer is better than sleep", in the app's language; it can be edited.
- **Codes** are scanned and named in the task's settings ("Bathroom soap"). A code used by an alarm says so before it
  is deleted; an alarm left with no code falls back to math.
- The camera permission is asked for there, never while ringing.
- **Quiet while you work:** during a task the sound drops to a fifth, and returns to full after 20 s without progress.
- Progress on finished tasks is kept through snooze, leaving the page and a restart. The current task starts over.
- A hard alarm needs at least one task. Switching Hard on adds Math, so it is always valid.

**The way out.** Two minutes after a ring's first task page opens, "I can't do this" appears (not on
Easy or Medium math, which is no harder than the way out). Leaving the page doesn't stop the count; a new ring (after a
snooze, pause or "Are you up?") starts it again. It replaces everything left with Medium math: **4 to 10 problems, set
per alarm, 6 by default**. If a task can't run at all (no camera permission, camera or sensor missing or failing, no
saved code), it becomes that same math at once. "Are you up?" still follows.

## Rules of ringing

- **How long:** an ordinary alarm rings 15 min, then snoozes if it may, otherwise ends with a "Missed alarm"
  notification. A hard alarm rings 20 min, pauses 5 min and rings again, up to 60 min of ringing altogether, then ends
  as missed.
- **Silent and vibrate** don't matter: it plays on the alarm channel. Do Not Disturb lets alarms through unless it is
  set to block them (the list warns). The phone's alarm volume is put back afterwards. While a hard alarm rings the
  level is put back within a second if it is turned down.
- **During a call** it vibrates and shows; the sound starts when the call ends.
- **Power-off or restart while it rings, is snoozed or waits for "Are you up?":** it carries on when the phone is back,
  if that is within 60 min. Finished tasks stay finished.
- **An alarm due while the phone was off** rings on start-up if it is at most 30 min late; otherwise "Missed alarm".
- **Restarted but not unlocked yet:** it rings, with its label, tasks and language. A phone sound that can't be read
  falls back to a Sakina tone.
- **While snoozed or paused** a notification says when it rings again. An ordinary alarm can be dismissed from it; a
  hard one offers "Start tasks" to finish early. "Are you up?" can't be answered before its time.
- **Opening the app while an alarm rings** (or "Are you up?" is asking) opens the ringing page. So it can always be
  reached, even with notifications or full-screen alarms turned off.
- **Two at once:** the second rings when the first is ended or snoozed.
- **While a hard alarm is ringing, snoozed or waiting,** it can't be switched off, edited or deleted. An ordinary one
  can, which ends it.
- **Importing a backup, Reset all and their Undo** don't end a running alarm: it carries its own copy of its settings.
- **Moving the clock back** can't stretch a snooze beyond its length.
- **Adhan:** while an alarm rings, an adhan that is playing stops, and prayer reminders come without sound. The
  reminder itself still shows. Snoozed and waiting alarms change nothing.
- **Time zone:** fixed alarms use the phone's clock. Prayer alarms use the saved city's prayer times.
- **The app force-stopped:** Android cancels its alarms until it is next opened. The app can't prevent this.

## Data

- Schema v9 adds two tables, `alarm` and `alarm_code`, and nothing else. Task settings are stored as JSON in `alarm`.
- `MiniAppBackup` key `alarm`: alarms and codes. Not the ringing state, not the copy. Backups without it import as
  before and leave alarms alone (like the other mini-apps, "Reset all" clears them).
- The copy and the ringing state live in device-protected storage as one JSON file: enabled alarms with their task
  settings, codes and sound, each alarm's next 14 days of ring times, the language, and the running sessions. It is
  rewritten after every change to alarms, settings or location, at boot, on time or zone change, at every ring, and
  daily. Writes are atomic. A file that can't be read is rebuilt from the database, and the app never crashes on it.
- A once-only alarm that rings before unlock is marked in the copy and switched off in the database after unlock.

## How it is built

- Package `uz.sakina.alarm`; a mini-app like the others, with no changes to the bottom bar or NavHost. It comes last in
  More, after Notes. Icon: Cupertino `Alarm`. Its card shows "Next 05:42, tomorrow" or "No alarms on".
- Pure and unit-tested: next ring times, `RingEngine` (the session state machine, like `FocusEngine`), the task
  engines (math, shake, steps, memory, typing) and the fallback rules.
- `AlarmManager.setAlarmClock` for every alarm's next ring, snooze and check, so Doze can't hold it and the status bar
  shows it. A foreground service of type `systemExempted` (allowed to apps with exact alarms) plays the sound with
  `USAGE_ALARM`, the one case Android 17 lets play from the background. A watchdog alarm a minute ahead restarts it if
  the process dies.
- A separate activity shows over the lock screen, opened by a full-screen notification.
- Receiver, service and activity are `directBootAware`. `MindfulApp` must not touch settings, the database or ordinary
  preferences until the user has unlocked; that work moves behind `dagger.Lazy` and runs at unlock.
- Barcodes: CameraX 1.7.0 and ZXing core 3.5.4, both offline. No Google ML Kit, no internet permission.
- New permissions: `USE_FULL_SCREEN_INTENT`, `FOREGROUND_SERVICE_SYSTEM_EXEMPTED`, `CAMERA` (optional hardware).
- English, Uzbek and Russian for everything, including plurals.
- At most 50 alarms and 50 codes.

## Order of work

1. **Proof on the emulator** (throwaway, not merged): a service started by `setAlarmClock` plays on Android 17, opens
   over the lock screen, sets the alarm volume, and does all of it after a restart with a PIN before unlock. If any of
   these fails, stop and change the design.
2. Ordinary alarms end to end: data, schedule, list, editor, sounds, ringing page, snooze.
3. Tasks and hard alarms, the way out, "Are you up?".
4. Surviving restarts, before-unlock ringing, two at once, the adhan rule, what-blocks page.
5. Languages, backups, full suite, lint, release build on the emulator.

## What the proof showed (30 Nov, Android 17 emulator, throwaway app)

All passed: ringing with the app in the background, killed, in battery saving, on silent and in Do Not Disturb; setting
the alarm volume; opening over the lock screen; and after a restart with a PIN, before unlock, all of that plus the
camera, the keyboard and noticing the unlock. The sound goes on when the power button turns the screen off. It found
four rules the build must keep:

- The service's notification needs `FOREGROUND_SERVICE_IMMEDIATE`, or Android holds the heads-up back for 10 s.
- Under total silence the alarm volume reads 0 and the sound is muted. The volume must not be saved or set then, or it
  would be put back to 0.
- Before unlock CameraX can't find its configuration; it must be given `Camera2Config.defaultConfig()` explicitly.
- Ordinary preferences throw before unlock, so nothing built at start-up may open them.

## Checks

- Unit tests for ring times (repeat days, DST gap, polar days, last third before midnight, once-only, no location),
  for every `RingEngine` rule above, and for each task engine, with sensor traces for shake and steps.
- Robolectric: scheduling and cancelling, the copy staying in step, an unreadable copy, start-up before unlock touching
  nothing it can't read, the adhan rule, backup round trip and older backups, migration 8→9.
- Screenshots of every screen in the app's themes, light and dark, and in three languages at 200 % text.
- On the emulator, with the release build: locked, unlocked, silent, Do Not Disturb, app swiped away, PIN and restart
  before unlock, power-off while ringing, each task, the way out, rotation, the Fajr adhan at the same minute.
- **Only the owner's phone can show** whether Xiaomi lets it over the lock screen, how shaking and steps feel, barcode
  scanning in the dark, and a real night. The emulator proves none of these.

## Before a Google Play release

Play asks for declarations for exact alarms, full-screen intents, the `systemExempted` service and the camera. An alarm
clock is a stated use for the first two. Nothing needs doing until then. The adhan recordings remain personal use only,
also as alarm sounds.

## Left to the builder

File layout, class names, wording, the tones, animation, sensor thresholds, and the look of the task pages beyond this.
