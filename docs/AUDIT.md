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
| 1 Architecture and wiring | Not started |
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
| Wiring: pure domain, repository-only writes, transactions, time sources, Hilt, Compose patterns, lint | 1 | ☐ |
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

## Findings

_None yet._

## Questions for owner

_None yet._

## Recommendations (not implemented)

_None yet._
