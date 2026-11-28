# Duha and Tahajjud reminders (28 Nov 2026)

Small change.

## Intent

A notification reminder for each of two voluntary prayers, Duha and Tahajjud. A notification is all the owner needs.

## Goals and non-goals

- **Goal:** each reminder follows the sun as it shifts through the year.
- **Goal:** they have their own place in the Reminders section of Settings.
- **Non-goals:** tracking or ticking these prayers, showing them on Today, the dial or the widget, Qazo, an adhan, a sound picker, alarm-clock behaviour.
- **Anti-goal:** anything that changes how the five prayers or task reminders behave.

## Approaches

| | How the time is set | Trade-off |
|---|---|---|
| A | Minutes after sunrise (Duha) or before Fajr (Tahajjud) | Predictable, but no "last third" |
| B | Automatic: halfway to Dhuhr, start of the last third | Nothing to set, but the last third can be very early (about 01:30 in Tashkent in late November) |
| **C (picked)** | A's choices and B's, in one list | Most flexible, slightly longer list |

The owner picked C.

## Design

### Screens

- Settings › Reminders gets a row **Duha and Tahajjud** between "Prayer reminders" and "Task reminders". It opens its own screen.
- The screen has two rows, Duha and Tahajjud, each showing its current choice. Tapping one opens a sheet with a single "When" choice:
  - **Duha:** Off · 20 min after sunrise · 45 min after sunrise · 60 min after sunrise · Halfway to Dhuhr
  - **Tahajjud:** Off · 30 min before Fajr · 60 min before Fajr · 90 min before Fajr · Last third of the night
- It looks like the Prayer reminders screen and its sheet, without the sound list.
- Both start **Off**.

### Times

Worked out for each date from that day's prayer times.

- **Duha, minutes:** sunrise plus the minutes. **Halfway:** midway between sunrise and Dhuhr. No reminder if the result is at or after Dhuhr.
- **Tahajjud, minutes:** Fajr minus the minutes. **Last third:** the night runs from the previous day's Maghrib to this day's Fajr; the reminder comes when two thirds of it have passed. It may fall before midnight. No reminder if the result is at or before that night's Isha.

### Notification

- Title "Duha" or "Tahajjud", with one line saying it is time to pray. Tapping it opens the app. No buttons.
- Plays the phone's default notification sound on a new channel of its own, so Android's settings can change it separately. Silent mode and Do Not Disturb apply.

### Data and scheduling

- Two new `AppSettings` fields, both defaulting to Off, so older backups still import. Their stored names are never renamed.
- Not added to the `Prayer` enum, which would reach Today, Qazo and tracking.
- `NotificationPlanner` plans them in the same 48-hour window as the prayer reminders; the times are pure functions with unit tests. Reboot, city and method changes reschedule them like the others.

### Languages

English, Uzbek (`values-uz`, then regenerate the 2026 alphabet) and Russian. Uzbek calls Duha "Zuho".

### Checks

- Unit tests for each time rule, including the two "no reminder" cases, and for the planner.
- A screenshot scene for the new screen.
- Full test suite and lint. A check of the notification on the emulator.
- Record the decision in `docs/DECISIONS.md`.

## Left to the builder

File layout, class names, exact wording of strings, and what the new Settings row shows on its right side.
