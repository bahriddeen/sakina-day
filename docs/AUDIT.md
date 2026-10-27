# Sakina pre-release audit

Running log of the full pre-release audit. A new session should be able to continue from this file alone.

- **Branch:** `audit/full-review` (from `main` @ 360ed0e). Do not merge or push until the owner approves.
- **Rules:** CLAUDE.md, plus the audit brief: one fix per commit (`fix(AUD-NNN): …`), a failing test first where practical, stage by name, check `docs/DECISIONS.md` before calling something a bug, and stop and ask before DB/migration, backup format, AppSettings fields, documented decisions, Notes look and behaviour, dependencies, R8 or widget classes, or any change across more than 3 files.
- **Severity:** Critical (crash, data loss, broken core flow) · High (wrong results, common-case breakage) · Medium (edge cases, error handling, slowness) · Low (quality, minor UX).

## Summary

_Filled in at Phase 6._

## Progress

| Phase | Status |
|---|---|
| 0 Baseline and map | Done (2026-10-27) |
| 1 Architecture and wiring | Done (2026-10-27): AUD-001…004, R1–R3 |
| 2 Domain logic | Not started |
| 3 Database and settings | Not started |
| 4 Backup, import, export | Not started |
| 5 Android platform | Not started |
| 6 Final verification | Not started |

## Baseline (main @ 360ed0e, 2026-10-27, before any change)

| Check | Result |
|---|---|
| `./gradlew testDebugUnitTest --rerun` | **731 tests in 115 classes, 0 failures, 0 errors, 0 skipped** (38 s) |
| `./gradlew lintDebug` | **0 errors**, 90 warnings, 2 hints |
| `./gradlew assembleRelease` | Succeeds; APK 12.0 MB, v2-signed with the release key |
| Build config | compileSdk 37, minSdk 26, targetSdk 37, versionCode 7, versionName 1.0.0 |
| Emulator | `emulator-5554` (sdk_gphone64_arm64) is running |

Lint warnings by id: PluralsCandidate 29, UnusedResources 18, UseKtx 16, UnusedAttribute 7, NewerVersionAvailable 5, ComposableNaming 4, LocalContextResourcesRead 3, ExifInterface 2, ModifierParameter 2, AndroidGradlePluginVersion 1, GradleDependency 1, InlinedApi 1, ObsoleteSdkInt 1; hints AutoboxingStateCreation 2. No `NewApi`. To triage in Phase 1: `InlinedApi` (`ui/settings/Location.kt:41`, `LocationManager.FUSED_PROVIDER` is API 31), `ExifInterface` (`notes/platform/NoteMedia.kt:9,50`, platform class has known bugs before API 24-ish; minSdk 26 so likely fine), `LocalContextResourcesRead` (3 screens), `PluralsCandidate` (29 strings that may need plurals, Russian especially). `UnusedAttribute` (localeConfig, widget targetCell*) are harmless on older APIs.

Earlier QA (`qa/`): 2026-10-14 pass found no base defects; Notes pass fixed NOTES-001…004 and the open items were fixed later (`qa/NOTES_QA.md`). Untested then: backup/import, habit and QUIT flows, notifications, widgets, Uzbek, themes, process death. Known flaky test noted then (`MoreViewModelTest.cardsShowLiveStatus`) was fixed (TEST-1).

Docs drift noticed: CLAUDE.md names `appicon/AppIconSwitcher`; the class lives in `appicon/AppIcons.kt` (`AppIconSwitcher` at line 76). Not a bug.

## Architecture map

Package root `app/src/main/java/uz/sakina/` (160 Kotlin files, ~27k lines; 101 test files).

**Pure domain (JVM-tested, no Android types)**
- `prayer/`: `AdhanPrayerTimesSource` (adhan lib behind `PrayerTimesSource`), `DaySchedule` (one calendar day), `Hijri` (Umm al-Qura + adjustment), `PrayerSettings`.
- `planner/`: `Model` (Activity, Anchor, OccurrenceOverride, HabitKind…), `RecurrenceRule`, `DayPlanner` (Today's blocks), `HabitStats` / `HabitAnalytics` / `StatsCalculator`, `CategoryClassifier`, `WeekStart`; `parse/SmartAddParser` + `QuickAddResolver`.
- `focus/FocusEngine` (Pomodoro state machine), `qazo/QazoEstimator`.
- `notes/doc/`: `NoteDoc`, `Spans`, `DocEditor` (all editing rules), `Markdown`, `NoteHtml`, `NoteMath`, `NoteTools` (Find, overview).

**Data**
- Room `data/db/MindfulDatabase` v8, schemas 1–8 in `app/schemas/`, `ALL_MIGRATIONS` 1→8 registered by `di/DataModule`. Tables: activity, occurrence_override, prayer_log, book, book_log, day_note; qazo_profile/counter/log/period/reminder; focus_settings/state/session; notes_folder/note/settings.
- Writers: `data/PlannerRepository`, `BookRepository`, `NoteRepository` (day notes), `qazo/data/QazoRepository`, `focus/data/FocusRepository`, `notes/data/NotesRepository`.
- Settings: `data/settings/AppSettings` (one JSON blob in DataStore) via `SettingsRepository`.
- Backup: `data/backup/BackupManager` (JSON export/import, core tables + mini-app `extras` via `MiniAppBackup`), `MindfulBackupAgent` + `res/xml/backup_rules.xml` / `data_extraction_rules.xml` (Auto Backup).

**UI**
- `MainActivity` (singleTask, `EXTRA_OPEN` deep links, onboarding gate) → `ui/MindfulAppRoot` (single NavHost, `ui/nav/Routes`).
- Tabs: `ui/today` (TodayScreen/VM, PrayerDial, suggestions), `ui/habits` (list, detail, reorder, suggestions), `ui/stats`, `ui/books`; plus `ui/upcoming`, `ui/entry` (task/habit editor), `ui/quickadd`, `ui/settings` (settings, theme, app icon, widgets, prayer reminders, location, travel), `ui/onboarding`.
- Shared: `ui/state/DayState` (DayStateSource: today in settings TZ + week start), `UndoBus`, `ui/components`, `ui/icons` (Cupertino, IconCatalog, HabitPalette), `ui/theme` (ThemeCatalog, Tokens, Type).

**More hub (`more/`)**: `MiniApp` / `MiniAppLifecycle` / `MiniAppBackup` bound `@IntoSet` by `qazo/QazoModule`, `focus/FocusModule`, `notes/NotesModule` (all three bind all three).
- Qazo: `qazo/data`, `qazo/ui`, `qazo/notify/QazoReminders`.
- Pomodoro: `focus/data`, `focus/platform/FocusController` + `FocusReceiver` (exact alarm, chronometer notification, no service), `focus/ui`.
- Notes: `notes/data`, `notes/doc`, `notes/platform` (NoteExport, NoteMedia, QuickNoteTileService), `notes/ui`, `notes/ui/editor`.

**Platform**
- `notify/`: `NotificationPlanner` → `AlarmScheduler` (48 h of exact alarms, `"code|action"` keys), `Receivers` (Alarm, Action, Boot: BOOT_COMPLETED, TIME_SET, TIMEZONE_CHANGED, MY_PACKAGE_REPLACED), `RescheduleObserver`, `Channels`.
- `widget/`: Today (`HabitsWidgetReceiver`), Next prayer, Pomodoro widgets (Glance), `WidgetTickReceiver`, `WidgetPinnedReceiver`, gallery and pins.
- `appicon/AppIcons.kt` (`AppIconSwitcher`, 18 activity-aliases), `sound/` (UiSounds, SoundPreview), `util/` (MindfulJson, Serializers).

## Review checklist

Status: ☐ not started · ◐ in progress · ☑ done. Phase in brackets.

| Area | Phases | Status |
|---|---|---|
| Wiring: pure domain, repository-only writes, transactions, time sources, Hilt, Compose patterns, lint | 1 | ☑ |
| Prayer times (TZ, DST, high latitude, Hijri boundary) | 2 | ☐ |
| Planner / Today (midnight, after-Isha past midnight, recurrence, overrides) | 2 | ☐ |
| Habits and series (split, stop/restart, delete/restore, QUIT) | 2 | ☐ |
| Stats (zero division, >100%, streaks over splits and gaps, boundaries) | 2 | ☐ |
| Quick Add parser (en, ru, uz both alphabets, match positions, 12am/pm) | 2 | ☐ |
| Books | 2, 3 | ☐ |
| Qazo (estimator ranges, counts) | 2 | ☐ |
| Pomodoro (pause/resume, clock change, process death, alarm) | 2, 5 | ☐ |
| Notes model and editor (SENTINEL, DocEditor, undo) | 2 | ☐ |
| Notes export (Markdown, HTML, file names, FileProvider) | 2, 4 | ☐ |
| Database (schemas, migrations, indexes, orphans, nullability) | 3 | ☐ |
| Settings (defaults, corrupt blob, unknown keys) | 3 | ☐ |
| Backup / import / export (round trip, old files, bad input, transaction, after-import refresh) | 4 | ☐ |
| Google Auto Backup rules and restore | 4, 5 | ☐ |
| Onboarding | 5 | ☐ |
| Notifications and alarms (permission, Doze, refill, boot/time/TZ/update) | 5 | ☐ |
| Widgets (midnight, edits, import, R8) | 5 | ☐ |
| Themes (contrast, literals) | 1, 5 | ☐ |
| Languages (format args, plurals, both Uzbek alphabets, Russian) | 5 | ☐ |
| App icon aliases | 5 | ☐ |
| Process death, config changes, deep links | 5 | ☐ |
| Performance (main-thread DB/JSON, recomposition) | 5 | ☐ |

## Phase 1 notes (what was checked and found clean)

- **Pure domain:** `prayer/`, `planner/` (+ `parse/`), `focus/FocusEngine`, `qazo/QazoEstimator`, `notes/doc/` import nothing from Android, AndroidX, Dagger or coroutines. They use `util/MindfulJson` and `util/Serializers`, which are plain kotlinx-serialization.
- **Writers:** DAOs are touched only by the six repositories, `BackupManager` and the three `MiniAppBackup` classes (in their modules). No ViewModel, composable or receiver calls a DAO, and there are no WorkManager workers. Multi-step repository writes are in `db.withTransaction`. Backup restore runs core tables and every mini-app's `restore` in one transaction (`BackupManager.kt:143`); settings are written after it commits.
- **Hilt:** Qazo, Focus and Notes each bind `MiniApp`, `MiniAppLifecycle` and `MiniAppBackup` `@IntoSet`.
- **Time sources:** "today" comes from `DayStateSource` (settings zone) everywhere it decides a day. Direct phone-zone uses are deliberate: geocoder places (decision 106), the auto-backup time shown next to the phone clock, Qazo reminder and Pomodoro clock times (decision 111). Initial `stateIn` values in the Notes and Qazo ViewModels use the phone date until the first emission (same tick); not worth a finding. Phone-zone capture in the `Clock` singleton: AUD-002.
- **Compose:** screens use `collectAsStateWithLifecycle` (75 places). Only the Glance widgets use `collectAsState`, which is right for Glance. `remember { mutableStateOf(param) }` cases are sheets and dialogs seeded once on open. Settings and onboarding re-read permissions on resume. Lazy lists without keys are only static lists (widget kinds, years, labels). Material icons are only in `IconCatalog` (allowed) and Notes' `Icons.Rounded.Code` (text-format key, allowed). Colour literals are in places the decisions allow: onboarding's photo palette, the widgets backdrop (131), the dial's sun and moon and the streak flame (74), white ticks on fixed habit colours, the scrim, and Quick Add token tints passed through `.readable`. Non-tab scrolling screens pad for the navigation bar (`screenPadding()` or insets). Upcoming uses a fixed 96 dp bottom padding, and sheets inset themselves.
- **Lint warnings triaged:** `InlinedApi` `FUSED_PROVIDER` is safe (it's a string constant, used only on API 30+ and inside `runCatching`, and only once `isProviderEnabled` returned true). Platform `ExifInterface` is fine at minSdk 26. `LocalContextResourcesRead` (3) is cosmetic, because an in-app language change recreates the activity. `UnusedAttribute` attributes are ignored on older APIs. `PluralsCandidate`: AUD-003. While reading that code: AUD-004.

## Findings

### AUD-001 [Critical] Notification "Done" on a task that no longer exists crashes the app
- Location: `app/src/main/java/uz/sakina/notify/Receivers.kt:178` (ActionReceiver `ACTION_DONE`) → `app/src/main/java/uz/sakina/data/PlannerRepository.kt:167` (`setStatus`)
- Problem: `setStatus` upserts an `occurrence_override` row without checking the activity exists. The table has a foreign key to `activity` (`Entities.kt:54`) and Room turns foreign keys on (`PRAGMA foreign_keys = ON` in the generated `MindfulDatabase_Impl`), so the insert throws `SQLiteConstraintException`. The receiver runs it in `receiverScope` (`SupervisorJob`, no exception handler, `Receivers.kt:27`), so the exception reaches the thread's default handler and kills the process. `AlarmReceiver` checks `isOccurrenceOpen` before showing a reminder, but nothing checks again when the button is pressed.
- Impact: "Sakina keeps stopping". The task reminder stays in the shade after the task is deleted (deleting cancels alarms, not posted notifications), and tapping its ✓ Done crashes the app. The same happens after a backup import or reset that removed that task.
- Reproduce: get a task reminder → open the app and delete that task → tap ✓ Done on the reminder still in the shade.
- Fix: `setStatus` does nothing when the activity is gone (checked inside its transaction). Test `PlannerRepositoryTest.markingADeletedTaskDoneDoesNothing` failed first with `SQLiteConstraintException: FOREIGN KEY constraint failed`, passes after. Full suite 732/732, lint 0 errors.
- Status: Fixed (5c6aa8a)

### AUD-002 [Medium] The app clock keeps the phone's old timezone after a timezone change
- Location: `app/src/main/java/uz/sakina/di/DataModule.kt:31` (`Clock.systemDefaultZone()`); used at `qazo/notify/QazoReminders.kt:103-106` and `focus/platform/FocusController.kt:127`
- Problem: `Clock.systemDefaultZone()` captures `ZoneId.systemDefault()` once, when the singleton is created. Android updates the default zone when the phone's zone changes, but the captured clock keeps the old one until the process dies. `BootReceiver` reschedules Qazo reminders on `TIMEZONE_CHANGED` (`notify/Receivers.kt:214`) in the same live process, and `QazoReminders.nextTime` computes the wall time with `clock.zone`. Decision 111 says these reminder times follow the phone's clock.
- Impact: after flying from Tashkent (UTC+5) to Istanbul (UTC+3) a 20:00 Qazo reminder rings at 18:00 local time until the app process is restarted; Pomodoro's "ends at" in its notification shows the old zone's time.
- Reproduce: app running, set a Qazo reminder, change the phone's timezone in system settings, check `adb shell dumpsys alarm` for the reminder's trigger time.
- Fix: `DataModule.clock()` now provides a `Clock` whose zone is read from `ZoneId.systemDefault()` on every call (instant and millis unchanged). Test `di/AppClockTest` failed first (`expected: Europe/Istanbul but was: Asia/Tashkent`), passes after. Full suite 733/733, lint 0 errors.
- Status: Fixed (2113179)

### AUD-003 [Low] English counts without plurals ("1 minutes", "1 pages a day", "1 pomodoros")
- Location: `app/src/main/res/values/strings.xml` lines 83-85, 135-136, 164, 193, 258, 264, 308, 359, 367, 430-451, 470, 536-538, 573, 630-631, 666-669; `strings_widget.xml` 15, 29 (lint `PluralsCandidate`, 29 strings)
- Problem: these English strings hard-code a plural noun after `%d`. Russian and Uzbek avoid the problem on purpose (abbreviations like "мин", "стр.", "Книг: %d"; Uzbek nouns don't take a plural after numbers), and `books_count` already has a `_one` twin. Only a few can actually show 1: `book_avg_pages` (1 page a day), `focus_notif_goal_reached` (goal of 1), `qazo_line_average`, `notif_prayer_lead`/`reminders_note_lead` if a 1-minute lead exists.
- Impact: cosmetic English grammar.
- Fix: deferred to Phase 5 (strings), converting only the ones that can show 1.
- Status: Not fixed

### AUD-004 [Medium] "Locate me" on Android 8–10 uses only the last known location
- Location: `app/src/main/java/uz/sakina/ui/settings/Location.kt:39-40`
- Problem: `freshLocation()` returns null below API 30 (`getCurrentLocation` is API 30+), so `current()` falls back to `getLastKnownLocation`, which is null on a phone where no app asked for a location recently. There is no `requestSingleUpdate` path for API 26–29.
- Impact: on older phones "Locate me" (setup and Settings) can fail with "couldn't find location" while location is on and allowed; the user has to pick a city by hand.
- Reproduce: Android 8–10 device or emulator with no recent location fix → setup › Locate me.
- Fix: proposal for Phase 5: on API < 30 request one update (`requestSingleUpdate`, deprecated but available) with the same 15 s timeout.
- Status: Needs verification (old device) · fix proposed for Phase 5

## Questions for owner

_None yet._

## Recommendations (not implemented)

- **R1 Ticks keep running in the background.** 15 ViewModels share `stateIn(..., SharingStarted.Eagerly, ...)` over `DayStateSource.state`, which is a cold flow with its own per-minute `delay` loop for every collector. They run for as long as the ViewModel lives, even while the app is in the background. Consider `WhileSubscribed(5_000)` with lifecycle-aware collection, or one shared ticker (`shareIn`). `delay` also doesn't count deep sleep, so refreshing on `ON_START` would guarantee a fresh "now" after waking (in practice the app is frozen while cached and the overdue tick runs on unfreeze).
- **R2 Dead `BookRepository.delete(id)` / `restore(book)`.** Only tests use them; `delete(id)` would leave the book's day notes behind (`day_note` has no foreign key). Remove them, or route them through `deleteWithSnapshot`.
- **R3 `EntryViewModel.save` writes in two transactions** (split/save, then `updateHabitLook`), so observers can see the in-between state for a frame and a process death between them leaves the look unapplied. One repository method doing both in one transaction would be cleaner.
