# Decisions made during the overnight build (2026-10-13)

> **Update 2026-10-13 (afternoon):** at your request the app now uses **calendar days (midnight to midnight)**
> instead of Maghrib-to-Maghrib, weeks start on **Monday**, and Quick add follows Todoist's conventions
> ("next week" = next Monday, "next friday" = Friday of next week, "tonight", "in the morning", "tom", "ev",
> "until 31 oct", "for 3 weeks", "starting 2 nov"). Items 5, 8, 9 and 15 below are superseded by this.

Each line: what I decided · why · what it costs if it's wrong. Tell me any you want changed.

## Look and feel
1. **Fonts** — the phone's own system font plus system monospace, exactly like the original (it bundled no fonts) · cost: swap later if you want a specific font.
2. **Tapping a recognised word in Quick add** — you tap its chip under the text box (not the coloured word inside the box) to turn it back into plain text · tapping inside a text box is unreliable · cost: one glance down.
3. **Swipe left on a task = "Skip today"** (with Undo); **Delete** is inside the task editor with a confirm · prevents accidental deletes · cost: delete is 2 taps away.
4. **Drag to reorder** works only inside one prayer's "after prayer" tasks; fixed-time tasks keep their clock time.
5. **Calendar pop-up starts on Sunday, weekly day picker starts on Saturday** — both copied from the original.
6. **Default calculation method on a fresh install is MWL** — you used ISNA; pick it once in Settings.
7. **"Reset all data" also resets settings** (one-step Undo is offered).

## Smart task entry
8. **"tomorrow", "next week", dates** count from today's calendar date, then go to the right Islamic day (e.g. "tomorrow after Isha" = tomorrow evening).
9. **"next friday"** = the Friday after today; a bare "friday" = the coming one (today counts).
10. **No time typed** → after the next prayer; **no duration** → what you used last time for the same title, else 30 min.
11. **Enter on the keyboard logs the task** (found and fixed on the emulator).

## Planner rules
12. **Task times: first task 20 min after the prayer, then 10-min gaps** — as agreed. The original app put Night Dhikr at 19:27 after Isha 19:03 (24 min); its server logic can't be recovered.
13. **Editing one day of a repeating task ("This day only")** creates a one-off for that day and skips the routine's occurrence.
14. **Editing "All future"**: changing only title, duration or category edits in place (history and streaks kept); changing the schedule starts a new series from that day.
15. **Hijri date** uses the Umm al-Qura calendar with a −2…+2 day adjustment in Settings. The original showed 1 day earlier for today (local moon sighting) — set **−1** if you want to match it.

## Location & prayer times
16. **Your old app used Tashkent coordinates (41.31°N 69.28°E), not Andijon.** Andijon prayer times are ~12 min earlier (e.g. Maghrib 17:35 vs 17:47). The new app uses real Andijon coordinates when you pick Andijon or tap "Use current location".
17. **Offline city list** (17 Uzbek cities + 12 world cities) plus the phone's geocoder for others; no internet permission needed.
18. **High-latitude "None"** option dropped (the prayer library always applies a rule; irrelevant at Uzbekistan's latitude).

## Notifications
19. **Exact alarms are auto-allowed** (`USE_EXACT_ALARM`, meant for alarm/prayer-type apps) — you won't be asked for that permission.
20. **Adhan sounds** are the two recordings from your original app, compressed from 23 MB to 0.7 MB (30 s each). Choose per prayer: Adhan · Qassas / Adhan · Yarrahi / vibrate only.
21. **Task reminders are on by default**, with "✓ Done" and "Snooze 10 min" buttons.
22. **The next 48 hours of alarms** are kept scheduled and refreshed after reboot, time/zone change, app update, any edit, and every 12 h.

## Data & backup
23. **Automatic backup** to your Google account (Android Auto Backup) covers all tasks, prayer log, books and settings; **Export/Import** in Settings writes/reads a JSON file you choose.
24. **App id is `so.mindful.app`**, so it installs *next to* the old mindful.so app — you can compare them, then uninstall the old one.

## Release
25. **Signing key** created at `~/.android/mindful-release.jks`, password in `~/.gradle/gradle.properties`. **Back both up** (e.g. to a USB drive or password manager). Every future update must be signed with this key; without it you'd have to uninstall and restore from backup.

## Fixed on 2026-10-13 (follow-up)
- Snoozed reminders are saved, so they ring after a reboot (if the snooze was missed while off, it rings right away, up to 30 min late).
- Drag-reorder keeps your new order on screen until it's saved — no flash back.
- Travelling: in "current location" mode the app re-locates when the phone's timezone changes; with a manually picked city, Today shows a card asking you to update.
- Deleting a task (in the editor) returns to Today with "Task deleted · Undo"; Undo works even if tapped instantly. The old confirm dialog is gone.
- Found while fixing: two fast "+1" taps on a book could count as one — page changes are now atomic.

## Still open
- Quick add accepts a fixed time that already passed today without warning.
