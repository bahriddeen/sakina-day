# Mindful (Android) — design

Date: 2026-10-12 · Status: approved

## 1. Intent

A personal, offline-only rebuild of the mindful.so day planner as a native
Android app. One user (the owner). The goal is a polished, smooth app: the
original mindful.so look even better , rebuilt with Todoist-grade responsiveness and
Todoist-style smart task entry. No backend, no account.

Success means:
- Every interaction responds within one frame. Nothing waits on a network.
- The screens match the reference screenshots in `docs/reference/`, with polish
  added (animation, haptics, gestures).
- Data survives clearing the cache and cleaner-app "deep clean". Google-account
  backup and a manual export file protect against uninstall, "Clear storage" and
  a new phone.
- Prayer and task notifications fire on time, including after a reboot.

Out of scope for the first build: iOS, login/sync, invites, billing, home-screen
widget, dark mode, importing data from mindful.so (the app starts empty). New
features are decided after the first build.

## 2. Platform and stack

- Android only, minSdk 26, compileSdk/targetSdk 37. applicationId `so.mindful.app`
  (differs from the original `com.mindful.so`, so both can be installed side by side).
- Kotlin, Jetpack Compose, Material 3 restyled to the design tokens (§8).
- Room (SQLite) for user data; Preferences DataStore for settings.
- Kotlin coroutines + Flow: every screen observes the database.
- `com.batoulapps.adhan:adhan:1.2.1` (Java) for offline prayer times;
  `java.time.chrono.HijrahDate` (Umm al-Qura) for Hijri dates, with a
  user Hijri adjustment of −2…+2 days (default 0) for local moon sighting.
- Hilt for dependency injection; Navigation Compose for the 5 tabs plus the
  entry editor.
- Custom-drawn Canvas components: prayer dial, habit strip, radar chart,
  sparklines. No chart library.
- Light theme only. English and Uzbek (Latin) strings via Android resources;
  in-app language switch through per-app locales (`AppCompatDelegate`).

## 3. Code layout (single module)

```
app/src/main/java/so/mindful/
  data/      Room entities, DAOs, database, migrations, settings store, backup/
  prayer/    PrayerTimesProvider (adhan wrapper), IslamicDay, Hijri formatting
  planner/   RecurrenceRule, OccurrenceExpander, DayPlanner (time placement),
             SmartAddParser, CategoryClassifier, HabitStats, StatsCalculator
  notify/    AlarmScheduler, receivers (alarm, boot, time change), NotificationFactory
  ui/        theme/, components/, today/, entry/, quickadd/, habits/, stats/,
             books/, settings/
```
`planner/` and `prayer/` are pure Kotlin with no Android UI dependencies, so
they can be unit-tested on the JVM.

## 4. Domain rules

### 4.1 Day boundary (revised 2026-10-13)
- Days are calendar days, midnight to midnight, like Todoist and the phone's calendar.
  (The first build used Maghrib-to-Maghrib; the owner chose calendar days because they are easier to use.)
- The Today list is ordered Fajr, Dhuhr, Asr, Maghrib, Isha. Fixed-time tasks before Fajr appear in a
  "Night · before Fajr" group at the top. Sunrise shows on the dial but is not a list row and never notifies.
- Named nights keep their Islamic meaning as labels on the evening before: Thursday's Maghrib row shows
  "Friday night"; in Ramadan, the evenings of the 20th–28th show "Night 21…29 · Qadr?".
- The week starts on Monday. The Hijri date shown is that of the calendar date (± the user's adjustment).
- Research behind this choice: /Users/bahriddin/project/reports/Islamic day start Maghrib or Fajr.md

### 4.2 Task placement
- An activity is anchored either to a prayer or to a fixed clock time.
- Prayer-anchored tasks: the first starts at prayer time + 20 min, and each
  next one starts 10 min after the previous one ends. The constants are fixed,
  not user-adjustable. Example: Isha 19:03 → task A 19:23 (30 min) → task B 20:03.
  (The original app placed tasks on its server, which used a different offset —
  19:27 in `today.jpeg`; that logic is not recoverable from the APK.)
- Order within an anchor is a per-activity `sortOrder`, with optional per-date
  overrides from reordering. Dragging recomputes times live.
- Fixed-time tasks show under the prayer period they fall in, at their own time.

### 4.3 Recurrence
Rules: Once(date) · Daily · Weekdays (Mon–Fri) · Weekly(days set) ·
Monthly(sameDate | firstWeekday(weekday) | lastDay) · EveryN(n, days|weeks).
Optional end date. The expander turns rules + exceptions into dated occurrences
for any range. Dates are Islamic-day dates.

### 4.4 Habits
- Habits = activities with a repeating rule.
- Completion % = done ÷ scheduled occurrences in the window (60 days by default).
- Streak = consecutive scheduled occurrences done. Unscheduled days neither
  count nor break it. The best streak is kept over all history.

### 4.5 Stats
- Minutes = the sum of durations of occurrences marked done, grouped by
  category. Prayers are not counted as minutes.
- Windows: 7, 30 or 90 days, compared with the same-length window before it.
- Tiles: sessions (done occurrences), minutes, daily average.
- Radar: 5 axes, solid line for this window and dashed for the previous one.
  Score per axis is 0–10, scaled so the largest axis in either window = 10.
- "Notable shifts": % change per category, sorted by size. "new" when the
  previous window was 0.
- Per-category card: daily-minutes sparkline, score, % change. Tapping it lists
  that category's activities ranked by minutes.

### 4.6 Categories
Physical, Social, Financial, Educational, Spiritual. The category comes from an
explicit `#tag` if one is given; otherwise from keyword lookup on the title (the
keyword table recovered from the original app, plus Uzbek keywords); otherwise
the last category used for the same title; otherwise Spiritual.

## 5. Data model (Room)

- `activity`(id, title, category, anchorType[PRAYER|FIXED], anchorPrayer?,
  fixedMinuteOfDay?, durationMin, rule(JSON), startDate, endDate?, sortOrder,
  createdAt, archived)
- `occurrence_override`(activityId, date, status[DONE|SKIPPED]?, doneAt?,
  movedToDate?, sortOrderOverride?) — primary key (activityId, date)
- `prayer_log`(date, prayer, prayedAt) — primary key (date, prayer)
- `book`(id, title, totalPages, currentPage, startedAt, finishedAt?)
- DataStore settings: displayName, locationMode[GPS|MANUAL], city, country,
  lat, lng, timezone, method, highLatRule, madhhab, hijriOffset, language, per-prayer
  reminder {mode OFF|ON_TIME|LEAD, leadMin, sound ADHAN1|ADHAN2|VIBRATE},
  taskRemindersEnabled (default true), lastAutoBackupAt.

Room migrations are written for every schema change; destructive migration is
never enabled.

## 6. Screens

Common: white top bar with a title and a grey subtitle, then a hairline
divider; an off-white page with white bordered cards; 5-tab bottom bar (Today,
Habits, Stats, Books, Settings) with outline icons, active tab black. Each tab
keeps its scroll state. The original's bug/feedback button is removed. Edge-to-
edge layout with correct status-bar insets (fixes the overlap in
`new-entry-1.jpeg`).

### 6.1 Today (`today.jpeg`, `today-calendar.jpeg`)
- Title "Today · Tue 1 Jumada al-Awwal", city as subtitle, black "+" button
  (opens Quick add).
- Prayer dial: a ring coloured by time of day (night slate → dawn → day cream →
  dusk brown at Maghrib → navy after Isha), prayer markers with icons, a moving
  "now" sun marker, and in the centre "NEXT · FAJR / 6h 04m / AT 05:16". It
  updates every minute.
- Calendar dropdown: month popup; picking a date shows that day's plan, and a
  "Today" button returns.
- Prayer rows: a circle to toggle prayed (haptic + check animation), the time in
  monospace, and a red "NOW" badge on the current prayer period.
- Task rows under their prayer: drag handle, square checkbox, title, and
  "19:27 · 30m · Spiritual" meta in monospace. Tap opens the editor. Swipe right
  = done. Swipe left = Skip today / Delete, with an Undo snackbar. Long-press the
  handle to reorder.
- Done tasks under past prayers collapse behind "show N done".
- A dashed "+ add task after {prayer}" row opens Quick add pre-anchored.
- Empty state: "Nothing scheduled yet. Tap + Add to log your first activity."
- No location yet: a card "Set your city to see prayer times" → Settings.

### 6.2 Quick add (`quick-add.jpeg`) — smart entry
Bottom sheet; the keyboard opens immediately.
- Inline highlighting: recognised tokens are coloured inside the text field and
  removed from the saved title. Tapping a highlight turns it back into title
  text and disables that match.
- Recognised in English and Uzbek (Latin):
  - Date: today, tomorrow, weekday names, next week, "15 Oct", "in N days" /
    bugun, ertaga, dushanba…juma, keyingi hafta, "N kundan keyin".
  - Prayer anchor: after Fajr/Dhuhr/Asr/Maghrib/Isha (and common spellings) /
    bomdoddan, peshindan, asrdan, shomdan, xuftondan keyin.
  - Fixed time: "at 7pm", "19:30" / "soat 7 da".
  - Duration: "20 min", "1h", "1.5h" / "20 daqiqa", "1 soat".
  - Repeat: every day, weekdays, every Mon Wed, every other week, every month
    on the 1st, every 1st Friday / har kuni, har dushanba, ish kunlari.
  - Category: #physical #social #financial #educational #spiritual (with
    autocomplete when `#` is typed).
- Autocomplete: "after " suggests the 5 prayers.
- Preview line: "Next: Tue 14 Oct · 20:07 · 90 min · Physical · repeats Tue Thu Sat".
- Defaults: no time → after the next upcoming prayer; no duration → the last
  duration used for this title, else 30 min; no repeat → once.
- Enter = Log. "Edit details" opens the full editor pre-filled.

### 6.3 Entry editor (`new-entry-1.jpeg`, `new-entry-2.jpeg`)
Cards: title · When (prayer chips ordered Maghrib→Asr, or "Fixed time" with a
time picker) + duration · Repeat (Once/Daily/Weekdays/Weekly/Monthly/Custom;
Weekly shows a Sat-first day picker, Monthly shows sameDate/1st weekday/last
day, Custom shows every N days|weeks) · Preview (next occurrence, count this
month, duration; live) · Category (dropdown with coloured dots). Save is
disabled until there is a title. Editing a repeating activity asks "This day
only / All future".

### 6.4 Habits (`habits.jpeg`)
"Tracking N routines" card with legend "filled = done · faint = not scheduled".
Per routine: name, cadence · %, current streak "0 d" (green when > 0), "best N",
and a 60-cell strip (done = near-black, scheduled-not-done = mid, not scheduled
= faint, today outlined). Swipe the strip to see older days; tap a cell to
toggle done for that day.

### 6.5 Stats (`stats-1.jpeg`, `stats-2.jpeg`)
A 7d/30d/90d segmented control in the top bar; 3 tiles; radar card with notable
shifts; per-category sparkline cards. The radar animates between windows.

### 6.6 Books (`books.jpeg`)
Title "Learning · knowledge". "Currently reading" card with +; each book has a
purple left accent bar, "90 / 176 · 51%", a purple progress bar, and +1 / +5 /
+10 buttons. Tapping the count allows exact entry. At 100% the book moves to a
collapsible "Show finished · N" list with a success haptic. Swipe left = delete
with undo.

### 6.7 Settings (`settings-1.jpeg`, `settings-2.jpeg`)
Cards:
1. Profile: display name.
2. Location & prayer: city + "Use current location", coordinates line in
   monospace, timezone (auto from location), method chips (MWL, ISNA, Egyptian,
   Karachi, Umm al-Qura, Dubai, Moonsighting Committee, Kuwait, Qatar,
   Singapore; horizontally scrollable), high-latitude rule (Middle of night,
   One-seventh, Angle-based; the original's "None" is dropped because adhan
   always applies a rule), madhhab ("affects Asr time"), Hijri adjustment
   (−2…+2).
3. Language: English / Oʻzbekcha.
4. Reminders: "Prayer times · 5 of 5 prayers on" → per-prayer screen (off / on
   time / N min before, adhan 1 / adhan 2 / vibrate only; "Sunrise never
   notifies"); "Task reminders" switch (on by default).
5. Permissions status: notifications, exact alarms, battery optimisation, each
   with a fix button when it is off.
6. Backup: last automatic backup time, Export, Import.
7. Reset all data: hold-to-confirm, brown danger style.

## 7. Notifications

- Prayer alarms: exact alarms (`setExactAndAllowWhileIdle`) at the prayer time
  or the lead time, on a channel per sound (adhan1, adhan2, vibrate). Action:
  "✓ Prayed" writes `prayer_log` directly.
- Task reminders (default on): at each task's start. Actions "✓ Done" and
  "Snooze 10 min".
- The scheduler keeps only the next 48 hours of alarms and reschedules on: app
  start, a daily maintenance alarm, BOOT_COMPLETED, TIME_SET /
  TIMEZONE_CHANGED, settings changes, and activity edits.
- Permissions requested on first launch: POST_NOTIFICATIONS and the exact-alarm
  permission. If either is denied, the app still works and Settings shows the
  status.
- The adhan audio ships as compressed Opus/OGG (instead of the original
  ~23 MB of duplicated WAV).

## 8. Design tokens (sampled from `docs/reference/`)

| Token | Value |
|---|---|
| page background | `#FAFBF6` |
| card / top bar | `#FFFFFF` |
| card border / hairline | `#EDEEE9` / `#E5E6E1` |
| inset panel / shift row | `#F5F4EF` |
| text primary | `#161614` |
| text secondary / labels | `#9B9C97` / `#AFB0AB` |
| selected chip / primary button | `#1F1E1B` (white text) |
| habit strip done / mid / faint | `#2A2722` / `#DCD8CC` / `#F4F0EF` |
| category physical / social / financial / educational / spiritual | `#7F8E6C` / `#5F6E84` / `#8C7660` / `#76688A` / `#878668` |
| book progress / track | `#6B4B7C` / `#E4DFDC` |
| danger (reset) | `#83573C` |
| "NOW" badge | red, sampled exactly at implementation time |
| dial marker gold | `#F0AE4E` |
| dial ring | night slate `#A8B4C2`, day cream `#F7F0DD`/`#F5E1C6`, dusk brown and Isha navy sampled from `today.jpeg` |

Type: a neutral sans for text and a monospace for times and numbers, both
bundled as font resources. Corner radius about 12 dp on cards and fully rounded
on chips. Exact sizes are matched against the references during implementation.

## 9. Backup and data safety

- `android:allowBackup` with `dataExtractionRules` covering the Room database
  and DataStore. This is Android Auto Backup to the user's Google account
  (about daily, on Wi-Fi and charging); data is restored on reinstall or a new
  phone.
- Export: a versioned JSON (`schemaVersion`, every table, settings) written
  through the Storage Access Framework to a location the user picks.
- Import: validate the whole file first. Show a summary (counts, export date).
  On confirmation, replace all data in one transaction.
- Before any import or reset, an internal snapshot is saved, and "Undo last
  import/reset" is offered once.
- An invalid file changes nothing and shows a clear error.

## 10. Error handling

- No location: prayer-dependent UI shows a set-location card; fixed-time tasks
  still work.
- GPS denied or unavailable: fall back to the manual city.
- Permissions denied: the app is fully usable; Settings shows the gaps.
- Every write is a single Room transaction. The UI is driven only by database
  Flows, so on-screen state can't drift from stored state.

## 11. Testing

- JVM unit tests: Islamic-day boundary (before, at and after Maghrib), task
  placement (20/10 rule, reorder, fixed-time mix), every recurrence rule and its
  end date, streaks and completion %, stats windows and shifts, category
  classification, the smart-add parser (a table of 60+ English and Uzbek phrases
  → expected title, date, anchor, time, duration, repeat, category), and a
  backup round-trip (export → import produces identical data).
- Room tests: DAOs and a migration check.
- Compose UI checks on the emulator: each screen is screenshotted and compared
  by eye with `docs/reference/` before it counts as done.
- Manual on-device check: notification firing, the "Prayed"/"Done" actions,
  reboot rescheduling.

## 12. Delivery

- A release APK signed with a personal keystore kept outside the repo (path
  recorded in `~/.gradle/gradle.properties`); the keystore must be kept, since
  every update has to be signed with it.
- Installed over USB with `adb install -r`, which keeps data across updates.
