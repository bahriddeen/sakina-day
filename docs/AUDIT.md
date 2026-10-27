# Sakina pre-release audit

Running log of the full pre-release audit. A new session should be able to continue from this file alone.

- **Branch:** `audit/full-review` (from `main` @ 360ed0e). Do not merge or push until the owner approves.
- **Rules:** CLAUDE.md, plus the audit brief: one fix per commit (`fix(AUD-NNN): …`), a failing test first where practical, stage by name, check `docs/DECISIONS.md` before calling something a bug, and stop and ask before DB/migration, backup format, AppSettings fields, documented decisions, Notes look and behaviour, dependencies, R8 or widget classes, or any change across more than 3 files.
- **Severity:** Critical (crash, data loss, broken core flow) · High (wrong results, common-case breakage) · Medium (edge cases, error handling, slowness) · Low (quality, minor UX).

## Summary

Audit of `main` @ 360ed0e on branch `audit/full-review`, 27 Oct 2026. **28 findings: 26 fixed, 2 open (both Low).** Each fix is its own `fix(AUD-NNN)` commit with a test that failed first. On the tip: 772 tests pass (731 at the start), lint 0 errors (unchanged), the release build is signed and smoke-tested on the emulator. `main` hasn't moved since the branch was made.

| Severity | Found | Fixed | Open |
|---|---|---|---|
| Critical | 2 | 2 | 0 |
| High | 3 | 3 | 0 |
| Medium | 14 | 14 | 0 |
| Low | 9 | 7 | 2 |

**The ones that mattered most**
- Crashes: the notification's Done on a deleted task (AUD-001); launch above the Arctic Circle in polar day and night (AUD-005, decision 195); every launch after importing a file with a sunrise anchor (AUD-011); an import the database refuses (AUD-012); an export that can't be written (AUD-014); a Notes export on a full phone (AUD-022).
- Data loss and wrong data: Notes pictures and recordings missing from phone-to-phone transfers (AUD-019, decision 198); one unknown settings value wiping every setting (AUD-009); an import stopped half-way by Back or a rotation (AUD-015); a rotation throwing away edits in the task, habit and book editors (AUD-024); a split habit losing its end date or restarting (AUD-007).
- Wrong results: a permanent "phone is on Asia/Tashkent" card for 9 Uzbek cities (AUD-006); the Habits ring missing a habit rescheduled from a later day (AUD-008); the clock keeping the old timezone (AUD-002).
- Silent failures: a restored phone never asking for notifications (AUD-020); Locate me on Android 8–10 (AUD-004); the adhan sound's resource number, pinned so no future build can silence it on installed phones (AUD-027, decision 199).

**Open**
- **Not fixed (Low):** AUD-025 (rotating closes Quick Add and loses its text), AUD-026 (the dial's labels at 200% text, a look decision).

**Top recommendations** (not implemented; see Recommendations)
1. **Before publishing anywhere:** replace Todoist's completion sound (decision 193 says Todoist owns it). On Google Play, `USE_EXACT_ALARM` is reserved for alarm-clock and calendar apps, so expect to justify it (decision 19).
2. **Add one line to CLAUDE.md:** never edit `app/adhan-resource-ids.txt` or rename `raw/adhan1`/`adhan2` (decision 199); that's where future sessions look.
3. **R5:** raise `CURRENT_SCHEMA_VERSION` when a new enum value can reach a backup, so older versions say "newer version" instead of "damaged".
4. **R1:** share one minute ticker instead of 15 eager ones that keep running in the background.
5. **R6:** keep editor drafts in `SavedStateHandle`, so unsaved typing survives Android freeing the app.

**Manual test checklist for real phones** (one current, one Android 8–9, API 26–28)
- [ ] Install the release APK over the existing app (same key): data and the chosen icon stay.
- [ ] Fresh install: the setup; **Locate me** with location on and no recent fix (on Android 8–10, the AUD-004 fix); allow notifications and the battery exemption.
- [ ] A prayer reminder at its time plays **the adhan you picked**, overnight in Doze too (Fajr). Then once after installing an update (AUD-027).
- [ ] A task reminder: ✓ Done and Snooze 10 min from the shade; reboot with a snooze pending, and it still rings.
- [ ] Don't open the app for 3 days: reminders keep coming.
- [ ] Change the phone's timezone (travel): the reminders and Today's travel card behave; a city in Samarqand or Buxoro shows no card (AUD-006).
- [ ] Rotate in the task editor after a change, and after opening the Quick Note tile: the change stays, and Back doesn't go through extra editors (AUD-023, AUD-024).
- [ ] Backup: Export to Downloads and to Drive, Import, Undo. Importing a damaged or non-backup file gives a message, not a crash. Back right after Replace still imports all of it.
- [ ] Notes: Export PDF, HTML and Markdown and share each; export on a nearly full phone shows "Couldn't export the note." (AUD-022); share text containing "/" into Notes.
- [ ] Phone-to-phone transfer to a new phone: Notes pictures and recordings arrive (AUD-019). Google restore: the app asks for notifications and battery again (AUD-020).
- [ ] Widgets (Today, Next prayer, Pomodoro) on the home screen in the release build: each shows its own content and rolls over at midnight.
- [ ] Settings › App icon: switch, and the launcher shows exactly one Sakina.
- [ ] A phone in Russian with no language picked: Settings › Language shows Русский (AUD-018). Both Uzbek alphabets in Settings.
- [ ] Android 8–9 only: notifications without a permission prompt; exact alarms; pictures in Notes are upright (platform `ExifInterface`); Notes search finds Cyrillic and ʻ words in any case (SQL `LIKE`, Phase 2e); widgets draw.
- [ ] A city above 66° (Murmansk) in June or December: the app opens with prayer times (AUD-005).

## Progress

| Phase | Status |
|---|---|
| 0 Baseline and map | Done (2026-10-27) |
| 1 Architecture and wiring | Done (2026-10-27): AUD-001…004, R1–R3 |
| 2 Domain logic | Done (2026-10-27): AUD-005…008; Q1–Q3 answered |
| 3 Database and settings | Done (2026-10-27): AUD-009, AUD-010 |
| 4 Backup, import, export | Done (2026-10-27): AUD-011…023; Q4, Q5 answered |
| 5 Android platform | Done (2026-10-27): AUD-018, AUD-004, AUD-023…027 fixed; AUD-025, AUD-026 Low open; AUD-003 waiting (Q7) |
| 6 Final verification | Done (2026-10-27): suite, lint, release, smoke test; AUD-028 |

**Resuming in a new session:** every phase is done (see Summary). Next: the owner's go-ahead to merge into `main` as CLAUDE.md says (`--no-ff`, then the full suite and lint on the merged tip, then push). Open: AUD-025, AUD-026 (Low). The manual checklist in the Summary is for real phones. Run `lintDebug` and `assembleRelease` as separate Gradle commands (5a notes).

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
| Prayer times (TZ, DST, high latitude, Hijri boundary) | 2 | ☑ |
| Planner / Today (midnight, after-Isha past midnight, recurrence, overrides) | 2 | ☑ |
| Habits and series (split, stop/restart, delete/restore, QUIT) | 2 | ☑ |
| Stats (zero division, >100%, streaks over splits and gaps, boundaries) | 2 | ☑ |
| Quick Add parser (en, ru, uz both alphabets, match positions, 12am/pm) | 2 | ☑ |
| Books | 2, 3 | ☐ |
| Qazo (estimator ranges, counts) | 2 | ☑ (backup values → Phase 4) |
| Pomodoro (pause/resume, clock change, process death, alarm) | 2, 5 | ◐ logic done; device check in 5 |
| Notes model and editor (SENTINEL, DocEditor, undo) | 2 | ☑ |
| Notes export (Markdown, HTML, file names, FileProvider) | 2, 4 | ☑ |
| Database (schemas, migrations, indexes, orphans, nullability) | 3 | ☑ |
| Settings (defaults, corrupt blob, unknown keys) | 3 | ☑ |
| Backup / import / export (round trip, old files, bad input, transaction, after-import refresh) | 4 | ☑ |
| Google Auto Backup rules and restore | 4, 5 | ☑ rules; a real restore and transfer on the Phase 6 checklist |
| Onboarding | 5 | ☑ (5c) |
| Notifications and alarms (permission, Doze, refill, boot/time/TZ/update) | 5 | ☑ (5b); a firing on the emulator in Phase 6 |
| Widgets (midnight, edits, import, R8) | 5 | ☑ (5c) |
| Themes (contrast, literals) | 1, 5 | ☑ (literals in Phase 1; contrast by `ThemeCatalogTest`, passing) |
| Languages (format args, plurals, both Uzbek alphabets, Russian) | 5 | ☑ (5d; AUD-003 waiting) |
| App icon aliases | 5 | ☑ (5c) |
| Process death, config changes, deep links | 5 | ☑ (5a) |
| Performance (main-thread DB/JSON, recomposition) | 5 | ☑ (5d) |

## Phase 1 notes (what was checked and found clean)

- **Pure domain:** `prayer/`, `planner/` (+ `parse/`), `focus/FocusEngine`, `qazo/QazoEstimator`, `notes/doc/` import nothing from Android, AndroidX, Dagger or coroutines. They use `util/MindfulJson` and `util/Serializers`, which are plain kotlinx-serialization.
- **Writers:** DAOs are touched only by the six repositories, `BackupManager` and the three `MiniAppBackup` classes (in their modules). No ViewModel, composable or receiver calls a DAO, and there are no WorkManager workers. Multi-step repository writes are in `db.withTransaction`. Backup restore runs core tables and every mini-app's `restore` in one transaction (`BackupManager.kt:143`); settings are written after it commits.
- **Hilt:** Qazo, Focus and Notes each bind `MiniApp`, `MiniAppLifecycle` and `MiniAppBackup` `@IntoSet`.
- **Time sources:** "today" comes from `DayStateSource` (settings zone) everywhere it decides a day. Direct phone-zone uses are deliberate: geocoder places (decision 106), the auto-backup time shown next to the phone clock, Qazo reminder and Pomodoro clock times (decision 111). Initial `stateIn` values in the Notes and Qazo ViewModels use the phone date until the first emission (same tick); not worth a finding. Phone-zone capture in the `Clock` singleton: AUD-002.
- **Compose:** screens use `collectAsStateWithLifecycle` (75 places). Only the Glance widgets use `collectAsState`, which is right for Glance. `remember { mutableStateOf(param) }` cases are sheets and dialogs seeded once on open. Settings and onboarding re-read permissions on resume. Lazy lists without keys are only static lists (widget kinds, years, labels). Material icons are only in `IconCatalog` (allowed) and Notes' `Icons.Rounded.Code` (text-format key, allowed). Colour literals are in places the decisions allow: onboarding's photo palette, the widgets backdrop (131), the dial's sun and moon and the streak flame (74), white ticks on fixed habit colours, the scrim, and Quick Add token tints passed through `.readable`. Non-tab scrolling screens pad for the navigation bar (`screenPadding()` or insets). Upcoming uses a fixed 96 dp bottom padding, and sheets inset themselves.
- **Lint warnings triaged:** `InlinedApi` `FUSED_PROVIDER` is safe (it's a string constant, used only on API 30+ and inside `runCatching`, and only once `isProviderEnabled` returned true). Platform `ExifInterface` is fine at minSdk 26. `LocalContextResourcesRead` (3) is cosmetic, because an in-app language change recreates the activity. `UnusedAttribute` attributes are ignored on older APIs. `PluralsCandidate`: AUD-003. While reading that code: AUD-004.

## Phase 3 notes: database and settings (2026-10-27)
- **Schema and migrations:** `DB_VERSION` 8, `ALL_MIGRATIONS` 1→8, schemas `1.json`–`8.json`. `MigrationRegistrationTest` checks that every `MIGRATION_x_y` is in the list, that they chain from 1 to the latest, that every schema file exists, and that the app's own builder (`DataModule.database`) opens a version-1 file and keeps its rows. `MigrationTest` runs each step with `runMigrationsAndValidate` against the exported schema (so an upgraded database matches a fresh one) and checks rows survive. Every migration only adds: columns with defaults (`kind DEFAULT 'BUILD'`, `trackHabit DEFAULT 1`, matching the entities' `@ColumnInfo` defaults) or new tables and indexes. Builds leave `8.json` unchanged, so the entities match it. There's no `fallbackToDestructiveMigration`, so a missing step fails loudly instead of wiping data.
- **Indexes:** occurrence_override PK `(activityId, date)` plus `date` and `movedToDate`; book_log PK `(bookId, date)`; day_note `(ownerType, ownerId, date)`; notes_note `folderId` and `deletedAt`; notes_folder `parentId`; qazo_log `at`; focus_session `startedAt`. Unindexed lookups (`status = 'DONE'` across overrides, `seriesId` across activities) are on small tables.
- **Whole-table reads:** Habits and habit pages read every DONE, SKIPPED and SLIPPED mark (they need the whole history for streaks and best). Stats reads every DONE mark but uses at most 180 days (R4). Notes list rows leave out the body. Qazo totals are aggregated in SQL. Today, Upcoming and the Today widget read a date range.
- **Orphans:** activity → overrides `ON DELETE CASCADE`; book → book_log `ON DELETE CASCADE`. Day notes have no foreign key, but every app delete path removes them (`PlannerRepository.deleteWithSnapshot` by series key, `BookRepository.deleteWithSnapshot`). Ids are AUTOINCREMENT, so a new row never picks up an old one's notes. Notes purge deletes attachment files with the rows. The plain `PlannerRepository.deleteActivity` and `BookRepository.delete` (which would leave day notes) are only used by tests (R2).
- **Nullability:** entity → domain mapping is safe for anything the app writes. Two shapes only a backup file could carry would throw in `ActivityEntity.toDomain()` on every read: `anchorPrayer = SUNRISE` (`Anchor.AfterPrayer` requires a salah) and `fixedMinuteOfDay` outside 0–1439 (`Anchor.Fixed` requires it). `BackupManager.parse` doesn't check them. Carried to Phase 4. The unused `locked`/`sealed` columns stay harmless (`clearLocks` on start and after import).
- **AppSettings:** every field has a default, unknown keys are ignored (`MindfulJson.ignoreUnknownKeys`), and a missing reminder entry is read null-safely. A single unknown enum value wiped everything (AUD-009, fixed), and an unreadable settings file crashed every launch (AUD-010, fixed).

## Phase 6: final verification (2026-10-27)
- **Branch tip `7a929f7`:** `testDebugUnitTest --rerun` 768 tests in 124 classes, 0 failures, 0 errors, 0 skipped (49 s); `lintDebug` 0 errors, the same 90 warnings by id as the baseline; `assembleRelease` builds, v2-signed with the release key (`CN=Mindful`), `0x7f100000 raw/adhan1`, `0x7f100001 raw/adhan2`, and the dex has the new code (`requestSingleUpdate`).
- **Every fix re-checked:** all 24 fixed findings' commits are ancestors of the tip, and every test their entries name passed in that run (a script over the JUnit results).
- **Smoke test** (emulator API 37, the tip's release APK installed over the existing data): Today (prayer card, tasks), Habits (8 habits, quit-habit clean days), Stats, Books, More › Qazo (4,115 left, estimate), Pomodoro and Notes (7 notes in 3 folders) all open. Settings › Export through the system picker → "Backup saved" (112 KB in Downloads); Import of that file → the confirm dialog (AUD-028) → Replace → "Backup imported"; afterwards the same counts, the theme kept, alarms registered again. A task added with Quick Add ("Audit smoke test at 16:40") rang at 16:40:05 with ✓ Done and Snooze; Done from the shade ticked it on Today and removed the notification; the task was then deleted (Undo offered) and its alarm went with it. The crash buffer stayed empty the whole session. Earlier in Phase 5 on the same emulator: rotations (AUD-023, AUD-024), 200% font (AUD-026), widgets in release, the adhan preview (AUD-027).
- **Left on the emulator:** its data is as it was (the import put back identical data; the test task is deleted, so one activity id is used up), plus `Download/sakina-backup-2026-10-27.json` and the app's undo snapshot of the import.

## Phase 5 notes: Android platform (2026-10-27)

### 5a Links, configuration changes, process death
- **`EXTRA_OPEN` and `singleTask`:** a link reaching the running app goes through `onNewIntent` (seen: Qazo opens). An unknown mini-app id (`nosuchapp/x/y`) is ignored; an unknown Notes path opens Notes' first screen (`deepLink` returns null); a blank shared text is ignored. A recreated activity replayed its launch link: AUD-023, fixed and checked on the emulator.
- **Configuration changes:** rotation, a dark-mode switch and an in-app language change all recreate `MainActivity` (no `configChanges`). Navigation and view models survive; the editors' `LaunchedEffect` loads didn't (AUD-024, fixed; Quick Add AUD-025). Today, Habits, Stats, Books and the mini-apps derive everything from flows, so they come back as they were. The setup keeps its step (`rememberSaveable`) and `setupAtLaunch` (saved state).
- **Process death:** navigation restores its back stack; Notes saves as you type and keeps its note id in `SavedStateHandle`; the add-book sheet and setup use `rememberSaveable`. The task, habit and book editors reload the saved item, so unsaved typing is lost but nothing wrong is saved (R6).
- **200% font:** AUD-026 (cosmetic).
- **Tooling:** running `lintDebug` and `assembleRelease` in one Gradle call made lint crash once while analysing `OneTodayTest.kt` (`Unexpected failure during lint analysis … FirRegularClassImpl`, a lint/Kotlin analysis bug); each passes on its own. Run them as separate commands.

### 5b Notifications and alarms (2026-10-27)
- **Window and refill:** `AlarmScheduler.reschedule` plans 48 h of prayer and task alarms (`NotificationPlanner`, quit habits excluded) and always ends by arming a maintenance alarm at the next midnight + 1 min or in 12 h, whichever is sooner; the maintenance alarm runs `reschedule` again, so the window keeps rolling with the app never opened. Emulator (`dumpsys alarm`): 10 prayer alarms (48 h of five prayers), 16 task alarms, the Qazo reminder, the widget tick and `MAINTENANCE` at 00:01, all `RTC_WAKEUP`.
- **Re-planning:** `RescheduleObserver` (settings, activities, nearby overrides; debounced 800 ms, `runCatching`) while the process lives; `BootReceiver` on `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED` and `MY_PACKAGE_REPLACED` (manifest matches; all four may reach a manifest receiver on API 26+), which also re-arms Qazo reminders and reconciles Pomodoro. DST needs no broadcast: alarms are instants from the zone-aware schedule, and the maintenance run re-plans daily.
- **Doze:** `setExactAndAllowWhileIdle` with `USE_EXACT_ALARM` (decision 19), `SCHEDULE_EXACT_ALARM` up to API 32, and `setAndAllowWhileIdle` if exact alarms aren't allowed. On Android 12 a user who revokes "Alarms & reminders" stops the app and cancels all its alarms, the maintenance one included, until the app is opened again; Android doesn't allow more than that.
- **Cancelling:** keys are stored as `"code|action"` and cancelled with the same component, action and code (`FLAG_NO_CREATE`). Snoozes are saved, dropped once 30 min overdue or no longer open, and the scheduler keeps their keys. Qazo reminders all use one action, so the code alone identifies them.
- **Request codes:** `String.hashCode` of `p:<day>:<prayer>`, `t:<id>:<day>` and `s:<id>:<day>`. Tasks and snoozes share an action, so a collision between them would overwrite an alarm. A brute force over 800 days with task ids 1–3,000 found no collision inside any 3-day window, none among prayer codes, and no task notification id equal to a prayer one. Notification buttons use the notification's code with their own action (Prayed) or `code xor action.hashCode()` (Done, Snooze).
- **Permission denied:** `post` checks `areNotificationsEnabled`, Qazo and Pomodoro check `POST_NOTIFICATIONS`, so nothing crashes and nothing posts. The setup and the first launch ask; every step can be skipped (decisions 121–122); Settings shows notifications off with a fix button. Today doesn't, which is the documented design. A restored phone now asks again (AUD-020).
- **Buttons:** Done on a task that no longer exists (AUD-001, fixed); a reminder for a task done or skipped meanwhile isn't shown (`isOccurrenceOpen`); a button cancels its notification first.
- **Channels:** created at every start (names follow the language); sounds are fixed at creation, which is AUD-027.

### 5c Widgets, app icon, setup (2026-10-27)
- **Widgets:** a non-waking `RTC` alarm redraws every placed widget at the start of each minute (`WidgetTicker`, cancelled when none is placed; with the screen off it waits until the screen comes on), which also covers midnight; edits, settings changes and imports refresh them through `RescheduleObserver`, the Pomodoro widget on every timer step, and the maintenance alarm, boot, time and update broadcasts refresh them too. Release build on the emulator (with the branch's changes): the two Today widgets, the Pomodoro widget and the Next prayer widget each draw their own content, so the R8 keep rules still separate the widget classes. `proguard-rules.pro` is untouched by the audit.
- **App icon:** the system resolves exactly one launcher entry and one text-share target, `uz.sakina.app/uz.sakina.AppIconInk` (`cmd package query-activities`). `AppIconSwitcher` enables the target before disabling the rest, follows the setting at every start and after a restore or import, and falls back to Ink for unknown keys; `AppIconsTest` covers a fresh install, a pick and a restored setting. Component states survive updates, and no alias was renamed.
- **Setup:** shown only when the setup was never finished and there's no city (`needsOnboarding`), decided once per launch and kept in saved state, so picking a city mid-way doesn't end it; its step is `rememberSaveable`. Location denied or unavailable says so and offers the city list (Android 8–10: AUD-004). Skipping every step leaves the app without a city, as decided (122). If the app is closed for good after a city was picked, the next launch skips the setup and the first-launch prompt asks for notifications instead (the setup didn't mark them asked). A restored phone: AUD-020. Covered by `OnboardingTest` (6 cases); not run on the emulator, since that needs wiping the app's data.

### 5d Strings, location, performance (2026-10-27)
- **Format arguments:** a script compared every `<string>` and `<plurals>` in `values`, `values-uz`, `values-uz-rXN` and `values-ru` (873 strings, 23 plurals): every key exists in all four, every placeholder has the same position and conversion (`%1$s`, `%2$d` …) in each, every Russian plural has one/few/many/other and every Uzbek one one/other. No mismatch, so no runtime `UnknownFormatConversionException` from a translation. Russian "one" forms all keep the number (they also cover 21, 31 …); the English and Uzbek "one" forms that drop it ("Delete Note?") are right, since there "one" means exactly 1.
- **English plurals:** AUD-003 narrowed to five strings, waiting for approval (Q7). **Language row:** AUD-018, fixed. **Locate me on Android 8–10:** AUD-004, fixed.
- **Performance:** Room isn't allowed on the main thread in the app (no `allowMainThreadQueries` outside tests), so any such query would crash at once. Backup JSON: AUD-013. Notes saves 600 ms after the last change and encodes inside Room's transaction. Today ticks once a minute (`DayStateSource`); the only per-frame or sub-second loops are the Pomodoro screen's countdown, a one-frame wait before focusing a Notes line, and the recording meter (80 ms, only while recording). `MainActivity` reads settings once with `runBlocking` before the first frame, a small DataStore file, so the app opens in its theme. The 15 eager per-minute tickers are R1.

## Phase 4 notes: backup, import, export (2026-10-27)

### 4a Backup file (validation, round trip, bad input, threading)
- **Round trip:** importing `docs/demo/sakina-day-demo.json` with all three mini-apps and exporting again gives back every table and every `extras` section field for field. The only differences are `exportedAt` and the defaults newer versions add (`trackHabit` on 21 activities; `todayShortcuts`, `appIcon`, `onboardingDone` in settings). Now a test: `DemoBackupTest.sakinaDayDemoSurvivesExportAndImportFieldByField`, which also re-imports the export on a fresh phone and gets it back byte for byte (b7c432a).
- **Encoding:** Cyrillic, both Uzbek alphabets (ʻ ʼ ş ç ö ğ), curly apostrophes, emoji, quotes, backslashes, tabs and `\r\n` survive the file as Settings writes it (`toByteArray`, UTF-8) and reads it (`decodeToString`): `BackupManagerTest.textInEveryScriptSurvivesTheFile` (b7c432a). A leading BOM was refused: AUD-017.
- **Old files:** `mindful-demo-backup.json` imports (`DemoBackupTest`). A file without a mini-app's section leaves that mini-app alone (decision 40, `MiniAppBackupTest`). Unknown keys are ignored (`MindfulJson.ignoreUnknownKeys`), and an unknown `extras` key (a future mini-app) is skipped.
- **Bad input (probe):** empty text, `[]` and a truncated file → "not a Sakina backup"; `{"schemaVersion":1}` alone → "damaged"; `schemaVersion` 99 → "from a newer version". Parsing never writes. A read that fails or runs out of memory is caught (`runCatching` in the screen and in `parse`), so a huge file gets an error, not a crash. Export builds the whole file in memory (one string with every attachment in Base64), so a library of hundreds of pictures could run out of memory there; changing that would need a streamed or zipped format (a backup format change), so it's only noted. Threading: AUD-013. A write that fails: AUD-014.
- **Import behaviour:** a database failure crashed the app (AUD-012), and leaving the screen could stop an import half-way (AUD-015). Replace only, as the dialog says. Ids are kept, so `seriesId`, overrides, book logs and day notes (keyed by series key) still point at the right rows; importing the same file twice gives the same data. The core tables and every mini-app's `restore` run in one transaction; a failure rolls everything back (seen in the probe).
- **Values the app never writes but a file can carry:** a sunrise anchor or minute 1440 imports and then breaks every read (AUD-011). Duplicate ids pass the check and fail in the database (AUD-012). A note whose folder isn't in the file shows under All Notes without a folder name, with nothing broken. A latitude of 200 gives prayer times through the AUD-005 fallback, again with nothing broken. Qazo and Pomodoro goals: AUD-016.
- **A newer version's values (carry-over e):** an enum value this build doesn't know (a new category, calculation method, Qazo kind …) makes the whole file "damaged" (probe: `"category":"HEALTH"`, `"method":"TEHRAN"`). No such version exists yet, so this isn't a bug today: R5.
- **`exportJson` outside a transaction (carry-over f):** each DAO read is its own query, so an edit landing between them could give an export where, say, an override has no activity. Then `parse` would refuse that file as damaged. It needs an edit during the few milliseconds of an export (from a notification button or the deadline alarm), so it's left as a note.

### 4b After an import, and Google Auto Backup (2026-10-27)
- **After an import:** `RescheduleObserver` (settings + activities + nearby overrides, debounced) re-plans prayer and task alarms and refreshes every widget; Qazo's `afterRestore` re-arms its reminders; Pomodoro's `afterRestore` reconciles the timer (the live timer isn't in backups, so an import stops it and cancels its alarm and notification) and refreshes its widget; Notes' `afterRestore` deletes attachment files no note uses. The theme (`ThemeCatalog.byKey`) and app icon (`AppIconSwitcher` follows the setting) change at once, and unknown keys fall back to Ink. Today, Habits, Stats and the rest read Room and settings flows, so they update without a restart. A note locked in an early build comes back unlocked (`withoutLock`, decision 61).
- **Auto Backup scope:** database, `files/datastore/` and preferences; `cache/` (including `cache/exports`) is never backed up; the undo snapshot (`files/pre-import-snapshot.json`) and the AppCompat language file stay on the phone. Notes attachments: AUD-019 (now in phone-to-phone transfers, decision 198). Per-phone preferences: AUD-020.
- **After a restore on a new phone:** the setup is skipped because the city came back, and the prompts now ask again when needed (AUD-020). Alarms start when the app is first opened (`MindfulApp` → `RescheduleObserver`, mini-app `restore()`), as for any newly installed app. Restored `alarm_codes.xml` and `qazo_reminders.xml` only list old request codes; cancelling them with `FLAG_NO_CREATE` finds nothing, and old snoozes are dropped as overdue. A Pomodoro that was running when the backup ran finishes at its old deadline on first open (same as a late alarm).
- **Language after a restore (Low, with AUD-018):** on Android 13+ the system restores the per-app language. On Android 8–12 AppCompat keeps it in a file under `files/` that isn't backed up, so the restored app follows the phone's language, while `AppSettings.language` came back with the old choice; Settings then shows the wrong one (AUD-018, Phase 5).

### 4c Notes export files and shared text (2026-10-27)
- **FileProvider:** `${applicationId}.notes.files` (not exported, `grantUriPermissions`) with `cache/camera/`, `cache/exports/` and `files/notes/`, which are the only folders the app shares from. Export intents set `FLAG_GRANT_READ_URI_PERMISSION` and `ClipData`, and `createChooser` passes the grant on (checked in `NoteExportTest`). The camera writes into one reused `cache/camera/shot.jpg`.
- **File names:** `NoteExport.fileName` replaces `\ / : * ? " < > |` and line breaks with spaces, cuts to 60 characters and falls back to "Note", so Cyrillic and Uzbek titles keep their letters and a name stays under the 255-byte limit even in emoji (60 × 4 bytes). Two notes with the same title share one export file; the second overwrites the first, which matters only if the first is still being read. If the 60th character is half of an emoji, the name ends in a stray "?" (Low, cosmetic, left alone). Cleanup: AUD-021. Write failures: AUD-022.
- **Text shared into the app:** `MainActivity.requestOf` takes `EXTRA_TEXT` from a `text/*` share, ignores blank text, and cuts it at 20,000 characters, silently (it travels as a navigation argument and in saved state, so the cap is deliberate). "/" in the text is safe: the request is split at its first "/" only (`substringAfter`), and Notes takes the rest after "share/". The share clears itself so a rotation doesn't add it twice; other links don't (AUD-023).
- **Off the main thread:** all four exports write on `Dispatchers.IO`; backup export and import: AUD-013.

## Phase 2 notes

### 2a Time and prayers (2026-10-27)
- **Day boundaries:** `DaySchedule` runs midnight to midnight via `atStartOfDay(zone)`, so a DST day is 23 or 25 hours. Prayer times are instants. Fixed-time tasks go through `LocalDateTime.atZone`, which moves a time in a DST gap forward and picks the earlier offset in an overlap, without crashing. Today follows the date at midnight unless another day was picked, and picking today goes back to following it (`TodayScreen.kt:122`). Books, Notes, Qazo and Pomodoro "today" follow `DayStateSource.day`.
- **After Isha past midnight:** chained tasks get instants after midnight and stay on the calendar day they belong to (the documented calendar-day model). `DayScheduleFactory.next()` doesn't look back at yesterday's Isha when it falls after midnight. That only happens with a hand-picked "middle of the night" rule at 46–48°, so it's left as is.
- **Settings zone ≠ phone zone:** schedules, "today" and times shown use the settings zone. Travel detection: AUD-006.
- **High latitudes:** the decision-109 default (one-seventh above 48°) works. Above about 65.7° in polar day or night the library returns no times: AUD-005.
- **Hijri:** the civil date plus the offset (decisions 15 and the calendar-day update), so there's no boundary issue. `HijrahDate` only covers 1882–2174, which no screen can reach.
- **Pomodoro:** remaining time is always `endsAt − now`. Pause stores what's left and resume sets a new `endsAt`. A late alarm finishes at the deadline and auto-starts from now. The screen clamps to the planned length when the clock is set back. Daily counts use the settings zone (sessions since today's start).

### 2b Planner, habits and stats (2026-10-27)
- **RecurrenceRule:** a monthly date beyond the month's length uses the last day (31st → 30 Apr, 29th → 28 Feb in a common year), which is documented on the rule. The end date is inclusive and the start date bounds every rule. `EveryN` counts from the part's start, so a schedule change restarts the cadence from that day. Weekly days are ISO numbers, and only display order follows `LocalWeekStart` (`weekOrder`). `Weekdays` is Mon–Fri.
- **Overrides:** "This day only" skips the routine's day and adds a one-off in one transaction. A split moves marks from the split day on to the new part. DONE on a day off is allowed (decision 153) and is left out of streaks and rates, which only look at scheduled days. Overrides for a deleted activity cascade away (FK `ON DELETE CASCADE`).
- **Series:** an edit on the first day, or a second edit on the same day, is saved in place (`editing.startDate >= s.day`). An edit on the last day keeps the end date (after AUD-007). Stop then Restart on the same day starts the new part today, or tomorrow if today was done. Delete and Undo bring back every part, its overrides and its notes (`deleteWithSnapshot`/`restoreActivity`, tested). `habitOrder` and look carry over through `build(keep = editing)` and `updateHabitLook`. Notes are keyed by the series key.
- **QUIT habits:** filtered out of `DayPlanner` (so Today, the Today widget and Upcoming), `NotificationPlanner`, the Habits ring and Stats (which only count DONE marks; quit habits record SLIPPED). Clean days start at the habit's start date; a slip today removes today; an unmarked today counts as clean (decision 49).
- **Stats:** `StatsCalculator` guards every division (`max == 0`, `prev == 0`, `activeDays` at least 1). Habit percentages are done ÷ counted scheduled days, so never above 100%. Streaks treat gaps between a habit's parts as unscheduled, so a stopped gap doesn't break them (decision 42). Week progress uses the user's week start; Stats windows are rolling.
- **Left alone (Low):** stopping a quit habit on a day it was marked slipped leaves that slip on a day after the part's end, so it no longer shows. A habit row shows its newest part's title and cadence while an older part is still running (after a future-dated reschedule).

### 2c Quick Add (2026-10-27)
- **Match positions:** `SmartAddParser` matches on `normalizeApostrophes(input)`, which maps one character to one (`lowercaseChar`, apostrophes to `'`), so ranges index the original text. The 2026 alphabet is handled by widening each pattern (`sh` → `(?:sh|ş)`, `ch` → `(?:ch|ç)`) rather than rewriting the text, so `ş`/`ç` (1 char) and `sh`/`ch` (2 chars) both report their own true ranges. A probe of 27 inputs (both alphabets, uppercase `ÇORŞANBA`, Turkish `İ`, `ʼ`/`ʻ` apostrophes, emoji, Russian) found no range that didn't cut out exactly its token's text. Disabled ranges are dropped when the text changes (`QuickAddViewModel.onTextChange`).
- **Times:** `clock()` maps 12am → 00:00, 12pm → 12:00, "в 12 ночи" → 00:00, "в 12 дня" → 12:00; "at 0am", "24:00", "25:00" are left as text, so no minute 1440 reaches `Anchor.Fixed`. Durations 1–1440.
- **Today:** recomputed from `DayStateSource` on every keystroke; a draft typed before midnight and added after keeps the day it showed. Empty or blank input gives no draft (Add disabled); emoji-only is a valid title. An end date before the start is dropped.
- **Left alone (Low):** "29 feb" in a non-leap year isn't recognised and stays in the title (safer than guessing 28 Feb 2027 or 29 Feb 2028). A fixed time already past today is accepted without warning (already listed under "Still open" in DECISIONS).
- **Question for owner (Q2):** Quick Add opened for another day (Today showing Friday, or Upcoming's +) counts typed relative words from that day: "tomorrow" means the day after Friday (`QuickAddViewModel.kt:87`). Decision 8 says relative words count from today's calendar date. Owner: the current behaviour is right (decision 197).

### 2d Qazo and Pomodoro (2026-10-27)
- **QazoEstimator:** periods are inclusive on both ends (`QazoPeriod.days`). `paint` clamps every period to the window, so periods outside it, or with the end before the start, add nothing. Each day is counted once (prayed before hayz and nifas). Hayz over 10 days and nifas over 40 are clamped, with a note. Someone younger than the puberty age gets 0 days. A start age far in the future counts until today (with a note). Puberty age is checked against 9–18, and start before puberty is refused. Birth dates centuries back stay within `Int` (`ByteArray(days)` is at most ~1 MB).
- **Counts:** the count sheet caps each prayer at 999,999 (`QazoScreen.kt:500-501`), so `baselineFor` and the six-prayer total can't overflow from the UI. Made-up and missed counts are refused at 0 or less, and `setRemaining` floors at 0. A negative baseline after "set to 0" is consistent (`remaining` floors at 0).
- **Pomodoro (with 2a):** the deadline is an exact `RTC_WAKEUP` alarm that survives the process being killed. `FocusReceiver` runs `onDeadline` with `goAsync`. App start, boot, update, clock and timezone changes call `restore()` → `reconcile`, which finishes a session past its deadline or re-arms a running one. All actions go through one mutex and one transaction (`FocusRepository.update`). An import stops a live timer (its state isn't backed up) and cancels its alarm and notification.
- **For Phase 4:** a backup's Qazo `dailyGoal` and Pomodoro `dailyGoal` aren't checked by `isValid` or clamped on read (`FocusSettingsEntity.toDomain()` skips `sanitized()`), so a file with 0 would make the More cards' progress `done / 0`. Counter baselines from a file are unbounded.

### 2e Notes (2026-10-27)
- **SENTINEL:** added and stripped only in `NoteEditorViewModel` (`field()`, `applyFieldChange`). Stored blocks, `NoteText.summary`/`plain`, search, Find, Summarize counts and both exports read the block text, never field values. A caret placed before the sentinel (a tap at the start of a line) is moved back to 1 on the same change (`applyFieldChange`; tested at `NoteEditorViewModelTest:113`). The sentinel can only reach stored text if a key lands in the same frame as that correction, which is the known machine-speed limit (decision 71, CLAUDE.md).
- **DocEditor:** Enter splits a line, or ends an empty list item (un-nesting first) or code line. Enter at the start opens a line above. Backspace at the start un-nests, then turns the line into text, then joins it with the line above, removing a divider in between and moving above an attachment when the line is empty. Multi-line paste goes through `Markdown.parse` (`\r\n` and `\r` handled). `toggleChecked` index arithmetic with Sort Checked holds. `normalize` always keeps a text line last, so an empty document still has a line to type in. Undo is whole-document snapshots, typing bursts coalesced within 1.5 s, capped at 200. 36 `DocEditorTest` cases.
- **Exports:** HTML escapes `& < > "` in text, titles, link targets and colour keys, nests inline tags properly, and turns runs of list lines into nested lists. Markdown keeps markers nested and balanced (italic after a closing `*` uses `_`). Cyrillic, ʻ, emoji and quotes survive both (probe).
- **NoteMath:** "1,5 + 1,5 =" → 3; "1,000 + 1 =" → 1001 (thousands, documented on `parseNumber`); "10 / 0 =" → "—"; "0 / 0 =" and "sqrt(-1) =" → no answer; anything that throws in the recursive parser, even a 5,000-deep expression, is caught by `runCatching` (probe).
- **Find:** `indexOf(ignoreCase = true)` compares character by character, so ranges stay exact. Cyrillic (москва/МОСКВА → Москва), ç/Ç and emoji match. **Global search** is SQL `LIKE`; I checked on the emulator's own SQLite (API 37, a dex run through `app_process`) that `LIKE` ignores case for Cyrillic, `ʻ` words and `ç`, so it isn't a bug there. Older Android is on the manual checklist.
- **Left alone (Low):** Math answers always use a decimal point ("€5 + €2,5 =" → "€7.5"). Markdown export doesn't escape a plain line that looks like Markdown ("* not a list" comes back as a bullet). Neither is a regression; both match the reference app's simple export.
- **Question for owner (Q3, Low):** Find and Notes search treat the Uzbek apostrophes as different characters. "o'zbekiston" (typed `'`) doesn't find "Oʻzbekiston" (written `ʻ`, as the Uzbek keyboard and the app's own strings do). With Whole Words, "qish" matches inside "o'qish", because `'` isn't a letter while `ʻ` is. Quick Add, the category guess and city and icon search already treat them alike (`normalizeApostrophes`); decision 113 left Notes search unchanged for the ş/ç alphabet. Should Notes treat `'`, `ʻ`, `’` and `‘` alike? It's a Notes behaviour change, so I've left it. Owner: leave it as is.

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
- Phase 5 check, which of the 29 can actually show a 1 with a plural noun in English: `repeat_every_n_days` / `repeat_every_n_weeks` ("every 1 days", "every 1 weeks": the editor's Custom stepper and Quick Add both allow 1, `EntryViewModel.kt:117`, `SmartAddParser.kt:246`), `book_avg_pages` ("1 pages a day", `BookDetail.kt:278`), `focus_notif_goal_reached` and `focus_today_line` ("1 pomodoros" with a daily goal of 1, `FocusController.kt:153`, `FocusScreen.kt:310`). The rest can't: lead times start at 5 min, hayz at 3 days, streak goals are fixed lengths, totals are thousands, and "%d done", "%d left", "%1$d of %2$d" read fine at 1.
- Fix (approved by the owner 2026-10-27): the five are `<plurals>` in `values`, `values-uz` and `values-ru`, `values-uz-rXN` regenerated, and the four call sites use `pluralStringResource` / `getQuantityString` (`focus_today_line` by the goal, since it reads "of N"). English: "every day", "every week", "1 page a day", "Daily goal reached: 1 pomodoro", "0 of 1 pomodoro". Russian gets real forms where the noun changes ("каждый 21 день", "каждые 3 дня", "2 помидора", "из 8 помидоров"); "стр." stays as it was. Uzbek keeps one text for both, as Uzbek doesn't pluralise after a number. Test `PluralWordingTest`: `everyNDaysOrWeeks` failed first (`expected: every day but was: every 1 days`); `pagesAndPomodoros` and `russianFormsFollowTheNumber` cover the rest. Lint's `PluralsCandidate` went from 29 to 24 (the rest can't show 1). Full suite 771/771, lint 0 errors.
- Status: Fixed (b24b505)

### AUD-004 [Medium] "Locate me" on Android 8–10 uses only the last known location
- Location: `app/src/main/java/uz/sakina/ui/settings/Location.kt:39-40`
- Problem: `freshLocation()` returns null below API 30 (`getCurrentLocation` is API 30+), so `current()` falls back to `getLastKnownLocation`, which is null on a phone where no app asked for a location recently. There is no `requestSingleUpdate` path for API 26–29.
- Impact: on older phones "Locate me" (setup and Settings) can fail with "couldn't find location" while location is on and allowed; the user has to pick a city by hand.
- Reproduce: Android 8–10 device or emulator with no recent location fix → setup › Locate me.
- Fix: below Android 11 `freshLocation` requests one update (`requestSingleUpdate` on the main looper, the same 15 s limit, removed if cancelled), with a listener that overrides all four methods: before API 30 `LocationListener` has no default bodies, so a missing `onStatusChanged` or `onProviderDisabled` would throw `AbstractMethodError` on those phones. A provider turned off answers null. The SDK level comes through an internal constructor (Hilt uses the one with `Build.VERSION.SDK_INT`), so a test can take the old path on Robolectric's API 35; the guard also checks `SDK_INT` so lint's `NewApi` sees it. Test `LocateMeTest.android8To10AskForAFreshFixWhenThePhoneHasNoRecentOne` (no last known location, a GPS fix simulated after the request) failed first (`expected not to be: null`), passes after. Full suite 768/768, lint 0 errors.
- Status: Fixed (7077fce). Needs a real Android 8–10 phone (Phase 6 checklist); only an API 37 emulator is set up.

### AUD-005 [Critical] The app crashes on launch above about 65.7° latitude during polar day and polar night
- Location: `app/src/main/java/uz/sakina/prayer/AdhanPrayerTimesSource.kt:32-40`
- Problem: when the sun doesn't rise or set, adhan 1.2.1 can't compute sunrise or sunset and returns `null` for **every** time, whatever the high-latitude rule. `compute()` calls `t.fajr.toInstant()` and the other five without a null check, so it throws `NullPointerException`. It runs from `DayState.from` → `DayScheduleFactory.schedule`, which Today (the start screen), the widgets, the alarm planner and Upcoming all use. I checked it against the library with a probe (`scratchpad/adhan/P.java`): for 21 Jun and 21 Dec, Norilsk 69.35°N and Murmansk 68.97°N give `fajr=null sunrise=null … isha=null` with all three rules. Arkhangelsk 64.5°N is fine all year. The cut-off is about 65.7°N: at 66°, the sun's lowest point on 21 June is −0.56°, and sunset needs −0.83°.
- Impact: anyone whose saved place is above the Arctic Circle (Murmansk, Norilsk, Vorkuta, Salekhard, Novy Urengoy, Tromsø …, many of them Russian-speaking Muslims, including Central Asian workers) can't open the app for weeks to months each summer and winter. The city can come from "Locate me" or a place search. Decision 18 ("the prayer library always applies a rule") isn't true at these latitudes.
- Reproduce: Settings › location search "Norilsk" (or set lat 69.35, lng 88.2) with the phone's date in June or December → Today crashes.
- Fix (proposal, **waiting for approval**, because it changes how prayer times are found (decision 18 / 109)):
  - **A (recommended): nearest latitude.** When adhan returns null for a day, compute that day again at the same longitude with the latitude clamped to ±65° (the nearest latitude where every time exists, close to the "nearest city where day and night are distinct" rule many fatwas use). It's one function in `AdhanPrayerTimesSource`, plus a test for Norilsk in June and December. Reminders and the dial keep working.
  - **B: no prayer times on those days.** Treat the day as having no schedule (like no location: prayer cards without times, no adhan alarms). That needs `DaySchedule?` handled in `DayScheduleFactory.currentPeriod/next` and their callers (more than 3 files).
- Decision: owner chose **A** (2026-10-27), and approved extending it to the out-of-order days near polar night.
- Fix: `AdhanPrayerTimesSource.compute` uses the library's times when all six exist and are in order; otherwise it recomputes at the same longitude with the latitude clamped to ±65°. While testing, a whole-year check for Norilsk showed a second symptom near polar night: on 17 Jan the library puts Hanafi Asr (07:41 UTC) after Maghrib (07:23 UTC). That's no crash, but it's out of order. Such days take the 65° times as well, which is the same "nearest latitude where the times exist" rule. A probe of 2,233,800 cases (40–65° in both hemispheres, every day of 2026, the app's ten methods, both madhhabs, all three night rules) found no missing or out-of-order time, so nothing changes at or below 65° and the fallback always has valid times. Tests: `polarDayAndNightUseTheNearestLatitudeWithPrayerTimes` and `theSouthernPolarRegionUsesTheNearestLatitudeToo` failed first with the predicted `NullPointerException … "t.fajr" is null`; `everyDayOfTheYearHasTimesInsideTheArcticCircle` failed on 17 Jan before the ordering check. All pass. Full suite 738/738, lint 0 errors.
- Side note: adhan leaves the current time's milliseconds in its results (e.g. `18:51:00.911Z`), so the same day computed twice differs by milliseconds. It's harmless (comparisons are against minute-scale times); the tests compare to the minute.
- Status: Fixed (f19719d)

### AUD-006 [High] Users in Samarkand, Bukhara and 7 other Uzbek cities always see "Your phone is now on Asia/Tashkent"
- Location: `app/src/main/java/uz/sakina/ui/today/TodayViewModel.kt:84`, `app/src/main/java/uz/sakina/ui/settings/TravelUpdater.kt:29`; city data `ui/settings/Location.kt:83-92`
- Problem: the offline city list gives 9 Uzbek cities (Samarqand, Buxoro, Qarshi, Navoiy, Termiz, Xiva, Nukus, …) the zone `Asia/Samarkand`. Android puts every phone in Uzbekistan on `Asia/Tashkent`: the emulator's `tzlookup.xml` has `<country code="uz" default="Asia/Tashkent">` with `Asia/Samarkand notafter="686091600000" repl="Asia/Tashkent"`, so `Asia/Samarkand` is never used after 1991. Today shows the travel card whenever the phone zone's id differs from the saved one, and `TravelUpdater` treats it as travel too. The two zones have had the same offset since 1992.
- Impact: a permanent card at the top of Today, "Your phone is now on Asia/Tashkent · Prayer times are still for Samarqand. Update your location if you have travelled." It can't be dismissed, and picking the city again brings it back. This hits most of western and southern Uzbekistan when the city is chosen from the list (the setup suggests these cities). Prayer times themselves are right.
- Reproduce: setup or Settings › city "Buxoro" on a phone with automatic time zone in Uzbekistan → Today.
- Fix: `sameZone(phone, saved)` in `TravelUpdater.kt` treats `Asia/Samarkand` as `Asia/Tashkent` (Android's own replacement); Today's card and `TravelUpdater` both use it. Stored settings and the city list are unchanged. Tests `TravelUpdaterTest.aSamarkandCityOnAnUzbekPhoneIsNotTravel` (was `NEEDS_ATTENTION`) and `TodayViewModelTest.aSamarkandCityOnAnUzbekPhoneShowsNoTimezoneNotice` (was `Asia/Tashkent`) failed first, pass after. Full suite 735/735, lint 0 errors.
- Status: Fixed (a77ffa9)

### AUD-007 [Medium] "This and all future days" drops a habit's end date, and restarts a stopped habit
- Location: `app/src/main/java/uz/sakina/ui/entry/EntryViewModel.kt:268` (split branch of `save`), `app/src/main/java/uz/sakina/data/PlannerRepository.kt:87` (`splitActivity`)
- Problem: a schedule change "from this day on" splits the activity. The new part is built with `build(s, 0, s.day, …)`, whose `endDate` defaults to null, so it forgets the original's end date. The other two save paths keep it (`copy(endDate = editing.endDate)` in place, `endDate = s.endDate` for new tasks). `splitActivity` then always sets the original's end to the day before the edit, even when the original had already ended earlier. The ✎ button shows on a stopped habit's page too, and the editor opens on today.
- Impact: (1) "Gym every Tue Thu until 31 Oct" (from Quick Add's "until" / "for 3 weeks") whose time is changed from today on now runs forever. (2) Changing the time of a stopped habit (stopped on 8 Oct, edited on 13 Oct) quietly restarts it: it's back on Today, in reminders and in the Habits list, and the days it was stopped (9–12 Oct) become scheduled, so they count as missed in its streak, rate and heatmap.
- Reproduce: (1) Quick Add "Gym every tue thu until 31 oct" → open it → change the prayer → "This and all future days" → the task still shows in November. (2) Habit page › Stop → later ✎ → change the time → "This and all future days" → the habit is running again and the stopped days show as missed.
- Fix: the new part keeps the original's end date, and `splitActivity` never moves an end date later (the original ends on the earlier of the day before the edit and its own end). A stopped habit edited this way stays stopped. Its newest part, with the new schedule, starts after its end and has no days, so Restart picks up the new time. Tests `EntryViewModelTest.aScheduleChangeFromThisDayOnKeepsTheUntilDate` (was `null`) and `aScheduleChangeOnAStoppedHabitKeepsItStopped` (end moved from 2026-10-08 to 2026-10-12) failed first, pass after. Full suite 740/740, lint 0 errors.
- Status: Fixed (ba4e8ae)

### AUD-008 [Medium] Habits' "N left today" and ring leave out a habit rescheduled from a later day
- Location: `app/src/main/java/uz/sakina/ui/habits/HabitsViewModel.kt:88` → `planner/HabitAnalytics.kt:74-81`
- Problem: the summary card counts habits due today with `series.map { it.current }`, where `current` is the part with the latest start date. When a habit's schedule is changed "from this day on" on a future day (Upcoming opens the editor for that day), the newest part starts then, so `current.occursOn(today)` is false even though the older part still covers today. The Today/Not-today groups use the whole series (`HabitStats.summarize(..., schedule = s)`), so the list and the card disagree.
- Impact: the habit is listed under "Today" and can be ticked, but the card says "Nothing due today" or "All done today" (or one fewer left) and the ring ignores it, until the day the new schedule starts.
- Reproduce: Upcoming › a day next week › tap a daily habit › change its days › "This and all future days" → Habits tab: the habit is under Today, the card doesn't count it.
- Fix: `HabitAnalytics.today` takes the same optional `schedule` as `HabitStats.summarize`; the Habits view model passes each habit's series. Test `HabitsViewModelTest.aHabitRescheduledFromALaterDayStillCountsTodayInTheRing` failed first (`TodayProgress(done=0, scheduled=0)`), passes after. Full suite 741/741, lint 0 errors.
- Status: Fixed (973e6d3)

### AUD-009 [Medium] One unknown value in the settings wipes every setting and brings setup back
- Location: `app/src/main/java/uz/sakina/data/settings/SettingsRepository.kt:30-31`
- Problem: settings are one JSON blob. `decode` falls back to a fresh `AppSettings()` whenever decoding throws, and kotlinx throws for a single enum value this build doesn't know (`MindfulJson` ignores unknown keys but doesn't coerce values). The next `update` then writes those defaults over the stored blob, so the loss is permanent. Realistic triggers: an enum constant renamed or removed in a future version (`CalcMethod`, `AdhanSound`, `HighLatRule`, `ReminderMode`, `WeekStart`, `Appearance`, `LocationMode`, `Madhhab`), or a value added in a newer version reaching an older one.
- Impact: city, coordinates, method, reminders, theme, language and the rest silently reset. `onboardingDone` and the city go too, so the first-run setup appears again and prayer reminders stop until a city is chosen.
- Reproduce: store `{"city":"Andijon",…,"method":"TEHRAN","onboardingDone":true}` as the settings blob → `SettingsRepository.current().city` is "".
- Fix: decode settings with `coerceInputValues = true` (a copy of `MindfulJson` used only by `SettingsRepository`), so an unknown enum value, or a null for a non-null field, takes that field's default and the rest is kept. Valid blobs decode exactly as before. Map keys and wrong types still fall back as today. The backup file's own decoding is left for Phase 4. Test `SettingsRepositoryTest.anUnknownValueFallsBackWithoutWipingTheOtherSettings` failed first (city was ""), passes after. Full suite 742/742, lint 0 errors.
- Status: Fixed (2be2166)

### AUD-010 [Medium] An unreadable settings file would crash the app on every launch
- Location: `app/src/main/java/uz/sakina/di/DataModule.kt:43-45` (`PreferenceDataStoreFactory.create` without `corruptionHandler`)
- Problem: when the DataStore file can't be parsed, every read of `store.data` throws `CorruptionException`. Settings feed `DayStateSource` (every screen), the theme, the alarm planner and the widgets, so the exception reaches ViewModel scopes and receivers on every start. DataStore writes atomically, so this needs a storage fault or a bad restore of the file, which is rare.
- Impact: "Sakina keeps stopping" on every launch. The only way out is Settings › Apps › Clear storage, which also deletes the database (every task, habit, book and note) unless the user has a JSON export.
- Reproduce: replace `files/datastore/settings.preferences_pb` with garbage → launch.
- Fix: `corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }`. An unreadable file starts over with default settings (setup asks for the city again) and the database is untouched. Test `di/SettingsStoreTest` writes garbage into the app's settings file and reads it through `DataModule.settingsStore`. It failed first with `CorruptionException: Unable to parse preferences proto` and passes after. Full suite 743/743, lint 0 errors.
- Status: Fixed (fd9380f)

### AUD-011 [High] A backup with a sunrise or out-of-range time imports, then the app crashes on every launch
- Location: `app/src/main/java/uz/sakina/data/backup/BackupManager.kt:97` (`parse`); thrown at `app/src/main/java/uz/sakina/data/db/Mappers.kt:32` → `planner/Model.kt:16,22`
- Problem: `parse` checks each activity's rule (`RuleJson.decode`) but not its anchor. `ActivityEntity.toDomain()` builds `Anchor.AfterPrayer(SUNRISE)` or `Anchor.Fixed(1440)`, whose `init` blocks throw. So a file with `"anchorPrayer":"SUNRISE"`, or a null prayer with `fixedMinuteOfDay` outside 0–1439, passes the check and imports, and every later read of activities throws `IllegalArgumentException`.
- Impact: the app crashes on every launch once the import commits. Today, `RescheduleObserver` (started with the app) and the widgets all read activities. Undo is in Settings, which can't be reached, so the only way out is Clear storage. No version of the app writes these values (the checks have been in `Anchor` since the first model commit), so it takes a hand-edited or damaged file.
- Reproduce: export a backup, change one activity's `anchorPrayer` to `"SUNRISE"`, import it. Probe: `parse=Valid import=ok readActivities=IllegalArgumentException: Sunrise cannot anchor a task`.
- Fix: `parse` requires every activity to map to the domain model (`toDomain()`, which decodes the rule as before and builds the anchor), so the file is refused as damaged before anything changes. Test `BackupManagerTest.rejectsAnActivityTheAppCouldNotRead` failed first (`expected: Invalid(CORRUPT_DATA) but was: Valid(… anchorPrayer=SUNRISE …)`), passes after. Full suite 744/744, lint 0 errors.
- Status: Fixed (8b05be3)

### AUD-012 [Medium] An import the database refuses (duplicate ids) crashes the app
- Location: `app/src/main/java/uz/sakina/ui/settings/SettingsScreen.kt` (`onReplace` → `scope.launch { vm.import(file) … }`), `app/src/main/java/uz/sakina/data/backup/BackupManager.kt:143-160`
- Problem: `parse` doesn't check that ids are unique, so a file with the same activity twice, the same prayer twice on one day, or two Qazo log entries with one id is accepted. The `@Insert` in `replaceAll` then throws `SQLiteConstraintException`. The transaction rolls back, so no data changes, but nothing catches the exception: it leaves the screen's `rememberCoroutineScope` and kills the process.
- Impact: tapping Replace crashes the app ("Sakina keeps stopping"). Data is safe, and the Undo snapshot holds the same data. It needs a hand-merged or damaged file.
- Reproduce: duplicate one object in a backup's `activities` (or `prayerLog`) and import it. Probe: `parse=Valid import=SQLiteConstraintException: UNIQUE constraint failed: activity.id`.
- Fix: `SettingsViewModel.import` returns false when the database refuses the file (`SQLiteException`), and the screen says "This backup file is damaged." (the existing message) instead of "Backup restored". This covers every table and mini-app, not just the cases found. Test `SettingsViewModelTest.aFileTheDatabaseRefusesIsReportedAndChangesNothing` failed first with `SQLiteConstraintException: UNIQUE constraint failed: activity.id`, passes after (and checks the data is unchanged). Full suite 745/745, lint 0 errors.
- Status: Fixed (d3f7961)

### AUD-013 [Medium] Backup JSON is built and parsed on the main thread
- Location: `app/src/main/java/uz/sakina/ui/settings/SettingsScreen.kt:181-203` (`rememberCoroutineScope`, so `Dispatchers.Main`), `BackupManager.kt:69-83` (`exportJson`), `:86-107` (`parse`), `:123-136` (`undoLast`, `writeSnapshot`)
- Problem: export encodes the whole file on the main thread; import parses and decodes it there (`parse` is a plain function called from the screen's scope), and `isValid` decodes each mini-app's section a second time; the undo snapshot written before an import or reset encodes it again. Notes pictures and recordings are in the file as Base64 (decision 67), so a notes library with pictures makes this tens of megabytes.
- Impact: the screen freezes for a second or more on export, on choosing a file and on Replace, and on an old phone with many pictures it can reach "Sakina isn't responding".
- Reproduce: Notes with 30+ pictures → Settings › Export, then Import the file.
- Fix: `exportJson` and `undoLast` do their work on `Dispatchers.Default`, and `SettingsViewModel.parseBackup` becomes a suspend function that parses there. The screen already calls it from a coroutine. Test `SettingsViewModelTest.backupJsonIsBuiltAndCheckedOffTheMainThread` (a probe mini-app records the thread its `export` and `isValid` run on) failed first (both on `SDK 35 Main Thread`), passes after. Full suite 746/746, lint 0 errors.
- Status: Fixed (15e57a7)

### AUD-014 [Medium] Export crashes when the file can't be written, and says "Backup saved" when nothing was written
- Location: `app/src/main/java/uz/sakina/ui/settings/SettingsScreen.kt:181-186`
- Problem: `contentResolver.openOutputStream(uri)?.use { it.write(…) }` has no error handling. `openOutputStream` throws `FileNotFoundException` when the provider can't open the document, and `write` throws `IOException` when storage is full; either escapes the screen's coroutine scope and kills the process. When the provider returns no stream (`null`), nothing is written but "Backup saved" still shows.
- Impact: a crash, or an empty file the user thinks is their backup.
- Reproduce: export to a nearly full phone, or to a cloud folder whose provider fails.
- Fix (approved 2026-10-27, spans 5 files): catch the failure (and the null stream) and show a new message, "Couldn't save the backup." That's one new string in `values`, `values-uz` and `values-ru`, `values-uz-rXN` regenerated, and `SettingsScreen.kt`.
- Fix: the write moved into `writeBackup(resolver, uri, json)` beside the screen, which returns false when the document can't be opened, the write fails, or the provider gives no stream; the screen then shows "Couldn't save the backup." ("Zaxirani saqlab boʻlmadi.", "Не удалось сохранить копию."). Tests `BackupWriteTest` (Robolectric's registered output streams): `aFullPhoneIsReportedNotThrown` and `aDocumentTheProviderCantOpenIsReportedNotThrown` failed first with the `IOException` / `FileNotFoundException` escaping, pass after; `theDocumentGetsTheBackup` checks the bytes. A document left half-written by a failed write stays in the folder the user picked (the provider owns it). Full suite 756/756, lint 0 errors.
- Status: Fixed (2fd1b5f)

### AUD-015 [Medium] Leaving Settings or rotating during an import can stop it half-way
- Location: `app/src/main/java/uz/sakina/ui/settings/SettingsScreen.kt` (`scope.launch { vm.import(file) … }`), `BackupManager.kt:110-163`
- Problem: the import runs in the screen's `rememberCoroutineScope`, which is cancelled when the screen leaves the composition: Back, or any activity recreation (rotation, dark mode, a language change; `MainActivity` doesn't handle config changes itself). `replaceAll` commits the transaction, then writes settings, then runs each mini-app's `afterRestore`. A cancellation after the commit skips the rest: the data comes from the file but the settings (city, method, theme, reminders) stay the phone's, Qazo reminders aren't re-armed, and Notes keeps attachment files that no note uses any more.
- Impact: a half-imported state with no message. More likely with a large notes backup, where the import takes seconds and there's no progress indicator.
- Reproduce: import a large backup and press Back (or rotate) right after Replace.
- Fix: `import`, `resetAll` and `undoLast` run under `NonCancellable`, so once started they finish whatever happens to the screen (the "Backup restored" message is lost if the screen is gone, nothing else). Test `BackupManagerTest.anImportWhoseScreenGoesAwayStillFinishes` (a probe mini-app cancels the import's job from inside the transaction) failed first exactly as described: the file's activity was there but the city was `""`. Passes after. Full suite 747/747, lint 0 errors.
- Status: Fixed (4193570)

### AUD-016 [Low] Qazo and Pomodoro goals from a backup aren't range-checked
- Location: `app/src/main/java/uz/sakina/qazo/data/QazoRepository.kt:179` (`QazoProfileEntity.toDomain`), `app/src/main/java/uz/sakina/focus/data/FocusRepository.kt:69` (`FocusSettingsEntity.toDomain`); used at `qazo/QazoModule.kt:66`, `focus/FocusModule.kt:59`
- Problem: every app write clamps these (Qazo goal 1–50, Pomodoro lengths 1–180, rounds 1–12, goal 1–24), and the limits haven't changed since they were added, but neither `isValid` nor the read path checks a file's values. A Qazo `dailyGoal` of 0 is accepted (probe: `qazo=0/4117`).
- Impact: the More card shows "0 of 0 today" and divides by zero for its ring (NaN). Pomodoro lengths of 0 would make sessions end the moment they start.
- Fix: clamp on read, the same way the writes do (`coerceIn(GOAL_RANGE)`, `sanitized()`). Valid data is unchanged. Test `MiniAppBackupTest.goalsAndLengthsFromAFileStayInTheRangesTheAppAllows` failed first (`expected: 1 but was: 0`), passes after. Full suite 748/748, lint 0 errors.
- Status: Fixed (bb34d1c)

### AUD-017 [Low] A backup saved with a byte-order mark is "not a Sakina backup"
- Location: `app/src/main/java/uz/sakina/data/backup/BackupManager.kt:87`
- Problem: the screen decodes the file as UTF-8 and keeps a leading U+FEFF, and `parseToJsonElement` refuses it (probe: `bom: parse=Invalid(NOT_A_BACKUP)`).
- Impact: a backup that was opened and saved in an editor that adds a BOM (older Windows Notepad, some Windows tools) can't be imported, and the message says it isn't a backup at all.
- Fix: `parse` drops a leading BOM. Test `BackupManagerTest.aFileSavedWithAByteOrderMarkImports` failed first (`Invalid`), passes after. Full suite 749/749, lint 0 errors.
- Status: Fixed (d64e2fb)

### AUD-018 [Low] Settings › Language shows the stored copy, not the language the app is in
- Location: `app/src/main/java/uz/sakina/ui/settings/SettingsScreen.kt:408` (`selected = s.language`); `BackupManager.kt:161` (`settings.replace(file.settings)`)
- Problem: AppCompat keeps the app's language itself (`autoStoreLocales`). `AppSettings.language` is only a copy, written when a language is picked. It is "en" on a phone that got Russian or Uzbek from its system language without a pick (decision 137), and an import, reset or undo overwrites it with the file's value without changing the app's language.
- Impact: Settings shows "English" ticked while the app is in Russian (or, after importing a backup made in Uzbek, "Oʻzbekcha").
- Fix: the row reads the current language the way the setup's picker did (`AppCompatDelegate.getApplicationLocales()`, then the phone's language when the app has it, else English), now one shared `appLanguage()` used by both. `AppSettings.language` is left as it is. Tests `SettingsLanguageTest`: `aPhoneInRussianShowsRussianThoughNoLanguageWasPicked` (Robolectric `ru`, stored "en") failed first (no "Русский" on screen), and `theLanguagePickedInTheAppWinsOverThePhonesAndTheStoredCopy` covers a pick, the new alphabet and an unsupported phone language. Full suite 767/767, lint 0 errors.
- Status: Fixed (be700b4)

### AUD-019 [High] Google Auto Backup leaves out Notes pictures and recordings
- Location: `app/src/main/res/xml/data_extraction_rules.xml`, `app/src/main/res/xml/backup_rules.xml`; files in `filesDir/notes/` (`notes/NotesModule.kt:211`)
- Problem: both rule files include only `database`, `file/datastore/` and `sharedpref`. They were written with the first notifications commit (2e8ffc3), before Notes existed. With include rules nothing else is backed up, so the attachment files in `files/notes/` never reach the Google backup or a device-to-device transfer. The note rows (in the database) do, so they come back pointing at files that aren't there. The app handles a missing file quietly (`NoteRows.kt:79`, `NoteMedia.kt:165`), so this doesn't crash.
- Impact: after setting up a new phone from Google backup (or a phone-to-phone transfer), every note keeps its text but its pictures and recordings are blank. Settings says "Automatic backup to your Google account: …", and decision 23 says Auto Backup covers everything, so a user has no reason to make a JSON export first.
- The catch: Google's cloud backup allows 25 MB per app. Above that, Android skips the app's whole cloud backup (`onQuotaExceeded`), tasks and settings included. Pictures are up to 2048 px JPEG (decision 67), a few hundred KB each, so a few dozen pictures can pass the limit.
- Options (**question for owner**):
  - **A (recommended): include `files/notes/` in `<device-transfer>` only.** A phone-to-phone transfer (cable or Wi-Fi during setup) brings pictures and recordings, and the Google cloud backup stays small and safe. One line in `data_extraction_rules.xml`. Android 12+ only (`backup_rules.xml`, for Android 11 and older, has no such split, so those stay as now). Needs verification on a device that device transfer has no 25 MB limit.
  - **B: include it everywhere.** Pictures come back from Google backup too, but someone with many pictures loses the whole cloud backup without any message.
  - **C: leave the rules, and say so.** A line under the Settings backup card ("Notes pictures and recordings are only in Export"), which is a new string in every language.
- Decision: owner chose **A** (2026-10-27). Decision 198.
- Fix: `files/notes/` is included in `<device-transfer>`; `<cloud-backup>` and `backup_rules.xml` (Android 11 and older) are unchanged. Google's Auto Backup page describes this exact use ("files that are too large to back up to the cloud but can be transferred between devices") and gives no size limit for device-to-device transfers. On Android 9–11 an `include` with `requireFlags="deviceToDeviceTransfer"` could do the same, but Android 8 doesn't know that attribute and would put the files in the cloud backup, so it's left out. Test `AutoBackupRulesTest` reads both rule files through the app's resources; `aPhoneToPhoneTransferBringsNotesPicturesAndRecordings` failed first (`missing (1): file:notes/`), passes after. Full suite 753/753, lint 0 errors.
- Status: Fixed (5658fcc). A real transfer between two phones is on the Phase 6 manual checklist.

### AUD-020 [Medium] A phone restored from Google backup never asks for notifications or the battery exemption
- Location: `app/src/main/res/xml/data_extraction_rules.xml`, `backup_rules.xml` (`<include domain="sharedpref" path="." />`); `app/src/main/java/uz/sakina/MainActivity.kt:105-133` (`requestNotificationsOnce`, `askBackgroundOnce`), `ui/onboarding/OnboardingScreen.kt:142-146`
- Problem: Auto Backup takes every preference file, including `first_run.xml`, where the setup and the first launch record `asked_notifications` and `asked_battery`. On a new phone restored from that backup the city is in the settings, so the setup is skipped (`needsOnboarding`), and `requestNotificationsOnce` finds "already asked" and asks for nothing. The battery exemption is a setting of the phone and never comes back. Android's own docs say the notification permission is usually granted again to a restored app that had it, but not in every case. Nothing outside Settings shows that notifications are off (only `SettingsScreen` checks).
- Impact: on a new phone, prayer and task reminders can be silently off, or delayed by the maker's battery saver, with no prompt. The user finds out only by missing reminders or opening Settings. Two smaller symptoms come from the same files: `widgets.xml` tells the new phone its widget previews are already published (Android 15+ pickers fall back to the static image until the next update), and `backup_meta.xml` shows the old phone's "last backup" time on the new one.
- Reproduce: phone A finishes setup → Google backup → set up phone B from it → install Sakina → open it: no notification or battery prompt.
- Fix: those three files are excluded from the cloud backup, from device transfers and from the Android 11 rules. The prompts already check the current state before asking (`checkSelfPermission`, `isIgnoringBatteryOptimizations`), so a new phone that has the permission isn't asked again. Test `AutoBackupRulesTest.aNewPhoneDoesntTakeTheOldOnesPerPhoneState` failed first (`missing (3)`), passes after. Full suite 757/757, lint 0 errors.
- Status: Fixed (c18e794). A real restore is on the Phase 6 manual checklist.

### AUD-021 [Low] Notes exports pile up in the cache
- Location: `app/src/main/java/uz/sakina/notes/platform/NoteExport.kt:30` (`exportDir`)
- Problem: every Share › Export (Markdown, HTML, PDF) and Share Screenshot writes `cache/exports/<title>.<ext>` and nothing ever deletes it. HTML exports carry every picture in Base64 and PDFs draw them in, so these run to megabytes. (The camera's target is one reused file, deleted before each shot.)
- Impact: storage used by the app grows with every exported title, until Android trims the cache on low storage or the user clears it.
- Fix: before writing an export, delete exports older than a day (the app it was shared to has read it by then; one from the last hour may still be in flight). Test `NoteExportTest.sharingAnExportClearsOutOnesFromEarlierDays` failed first (the two-day-old file was still there), passes after; the same test checks the chooser's intent carries `FLAG_GRANT_READ_URI_PERMISSION` and the file holds the note. Full suite 759/759, lint 0 errors.
- Status: Fixed (83dc41b)

### AUD-022 [Low] A Notes export that can't be written crashes the app
- Location: `app/src/main/java/uz/sakina/notes/ui/editor/NoteEditorScreen.kt:378-383` (`scope.launch { NoteExport.share…(…) }`), `notes/platform/NoteExport.kt:46-72`
- Problem: `writeText`, `pdf.writeTo` and `bitmap.compress` run without error handling, so an `IOException` (phone full) leaves the editor's coroutine scope and kills the process. A very long note with many pictures could also run out of memory building the HTML (every picture in Base64 in one string).
- Impact: "Sakina keeps stopping" when exporting on a full phone; the note itself is safe.
- Fix (approved by the owner 2026-10-27; it changes the Notes editor and adds a Notes string): the four exports go through one `export(…)` that returns false when the write throws `IOException` or `OutOfMemoryError`, deletes the partial file and offers nothing to other apps; the editor then shows "Couldn't export the note." ("Qaydni eksport qilib bo‘lmadi.", "Не удалось экспортировать заметку."), the same toast style as "Couldn't add the picture.". A PDF whose write fails now closes its `PdfDocument`. Test `NoteExportTest.anExportThatCantBeWrittenIsReportedNotThrown` (a folder in the export's place) failed first with `FileNotFoundException` escaping, passes after for Markdown, HTML and the screenshot; Robolectric can't create a `PdfDocument` (native), so PDF is on the Phase 6 device checklist. Full suite 760/760, lint 0 errors.
- Status: Fixed (b8d44d2)

### AUD-023 [Medium] Rotating the phone replays the notification, tile or widget link that opened the app
- Location: `app/src/main/java/uz/sakina/MainActivity.kt:52` (`openRequest.value = requestOf(intent)` in `onCreate`), `:90-98` (`requestOf`), `ui/MindfulAppRoot.kt:151-172`
- Problem: `onCreate` reads `EXTRA_OPEN` from the launch intent every time the activity is created, including recreation after a rotation, a dark-mode switch or a language change (`MainActivity` doesn't handle config changes itself). Only text shares clear themselves (`intent.action = null`, "handled once, not again on recreation"); `EXTRA_OPEN` stays on the intent. `MindfulAppRoot` then navigates again: to the mini-app (`launchSingleTop`) and, for a path, to its screen with no single-top, so "notes/quick" stacks another Quick Note editor.
- Impact (expected from the code): after opening Qazo from its reminder and going back to Today, turning the phone sends you to Qazo again; after the Quick Note tile, each rotation adds another empty editor to go back through.
- Reproduce: `adb shell am start -n uz.sakina.app/uz.sakina.MainActivity --es uz.sakina.OPEN notes/quick` → rotate the emulator twice → press Back.
- Verified on the emulator (API 37, release build of `main`): Quick Note tile link, rotate to landscape and back, then Back presses went editor → Folders → editor → Folders → editor → Folders → More → Today: each rotation stacked a Folders list and an editor (`MindfulAppRoot` navigates to the mini-app's route with `launchSingleTop`, but the top was the editor, so Folders was pushed again too).
- Fix: `onCreate` takes the request only on a fresh start: `openRequestAtCreate(intent, restored = savedInstanceState != null)`. Removing the extra alone wouldn't do, because after Android frees the app the system recreates it with the original launch intent and the saved back stack. `onNewIntent` is unchanged. Test `OpenRequestTest.aRecreatedActivityDoesntOpenItAgain` failed first (`expected: null but was: notes/quick`), passes after. On the emulator with the branch build, the same steps give editor → Folders → More → Today, as without rotating. Also checked: a link to the running app opens Qazo; an unknown id (`nosuchapp/x/y`) is ignored; an unknown Notes path opens Notes; no crash. Full suite 762/762, lint 0 errors, `assembleRelease` builds.
- Status: Fixed (29ebad3)

### AUD-024 [Medium] Turning the phone throws away the changes in the task, habit and book editors
- Location: `app/src/main/java/uz/sakina/ui/entry/EntryScreen.kt:100` → `EntryViewModel.load` (`ui/entry/EntryViewModel.kt:137`); `app/src/main/java/uz/sakina/ui/books/BookDetail.kt:380` → `BookEditorViewModel.load` (`:353`)
- Problem: both screens call `vm.load(…)` from a `LaunchedEffect`. The view model survives a configuration change, but the screen is composed again, so the effect runs again and `load` replaces the whole form with the saved task or book. It happens on a rotation, a dark-mode switch (Appearance › System at sunset), or any other recreation.
- Impact: changes made in the editor (name, time, length, repeat, area, and the book's title, pages, page you're on) silently go back to what was saved. If the user doesn't notice and taps Save, the old values are saved.
- Reproduce (seen on the emulator): Today › Morning walk (20 min) › + twice → 30 min → rotate → 20 min.
- Fix: `load` does nothing when asked again for what it already loaded (the task editor compares the route's arguments; the book editor its book id with a draft present). `EntryViewModel.load` now returns its `Job`, like the book editor's, so tests can wait for it. Tests `EntryViewModelTest.turningThePhoneKeepsWhatIsBeingEdited` (`expected: Gym and stretch but was: Gym`) and `BookEditorTest.turningThePhoneKeepsWhatIsBeingEdited` (`expected: Riyad as-Salihin but was: Riyad`) failed first, pass after. On the emulator with the branch build, 30 min stays through two rotations (the edit was then cancelled). Full suite 764/764, lint 0 errors.
- Status: Fixed (81c7569)

### AUD-025 [Low] Turning the phone closes Quick Add and loses what was typed
- Location: `app/src/main/java/uz/sakina/ui/MindfulAppRoot.kt:143` (`var quickAdd by remember { … }`), `:292` (`LaunchedEffect(req) { vm.open(…) }` → `QuickAddViewModel.open` resets the text)
- Problem: the open sheet is remembered only for the composition, so a recreation closes it; keeping it (`rememberSaveable`) wouldn't be enough, because `open` then runs again and clears the text.
- Impact: a half-typed Quick Add line disappears when the phone is turned or the theme follows the system into dark mode.
- Fix (proposal, not done): save the request with `rememberSaveable` and a small saver, give each request a session id, and have `open` keep the text when asked again for the same session. Two files.
- Status: Not fixed (Low)

### AUD-026 [Low] At 200% font size the prayer dial's labels run into each other
- Location: `app/src/main/java/uz/sakina/ui/today/PrayerDial.kt` (centre text and prayer labels), `qazo/ui/QazoScreen.kt` (the "Prayers" column header)
- Problem: seen on the emulator at Settings › Display › Font size 200%: the dial's centre line "NEXT · MAGHRIB" is wider than the ring and runs over it and the Isha and Fajr labels, and "Maghrib" and "Sunrise" are shortened to "Magh" and "Sun"; on Qazo the "Prayers" header wraps inside the word ("Prayer / s"). Everything else checked (Today's list, the task editor, Qazo's counters, the tab bar) scales and stays usable.
- Impact: cosmetic for people with very large text; nothing is unreachable.
- Fix: not proposed in code; it's a look decision for the dial (shrink the centre text to fit, or cap its scale).
- Status: Not fixed (Low; look for the owner)

### AUD-027 [Medium] The adhan channels point at numeric resource ids that a future build can renumber
- Location: `app/src/main/java/uz/sakina/notify/Channels.kt:31` (`android.resource://<package>/<id>`), `:44-47` (the two adhan channels)
- Problem: a notification channel's sound is fixed when the channel is first created; Android never lets the app change it (`createNotificationChannels` with an existing id only updates the name). The adhan channels store their sound as `android.resource://uz.sakina.app/<numeric id>`. Today those ids are right: the emulator's channels hold `2131755008` and `2131755009`, which are `0x7f100000 raw/adhan1` and `0x7f100001 raw/adhan2` in the current release APK (`aapt2 dump resources`). But nothing keeps them there. aapt2 numbers resources at every build, by type and then name; a new resource type that sorts before `raw` (the first `menu`, `navigation`, `interpolator`… in the app or in a library after an upgrade) or a raw file named before `adhan1` would renumber them. The APK's raw ids already have a gap at `0x7f100002`.
- Impact: after such an update every existing install keeps the old number, so the Fajr adhan plays some other resource, or the system's fallback, or nothing, with no error. New installs would be fine, which makes it easy to miss in testing.
- Reproduce: not reproducible today; the risk is the next resource change.
- Fix (proposal, **waiting for approval**, because it's a build-level resource change):
  - **A (recommended): pin the two ids** with `res/values/public.xml` (`<public type="raw" name="adhan1" id="0x7f100000"/>`, same for adhan2), so every future build keeps the numbers existing channels already hold, plus a unit test that fails if `R.raw.adhan1`/`adhan2` ever differ from them. Two small files; no change for anyone today. I'd verify with `aapt2 dump` that the release APK keeps them, and that the adhan still plays on the emulator.
  - **B: name-based URIs** (`android.resource://uz.sakina.app/raw/adhan1`) with new channel ids (`…_v2`) and the old ones deleted. Stable from then on, but it resets each user's own settings for the prayer channels (importance, Do Not Disturb, vibration), and the resource shrinker must keep the names.
  - **C: only the tripwire test,** so whoever changes resources finds out before shipping.
- Decision: owner chose **A** (2026-10-27).
- Fix: `res/values/public.xml` turned out not to be honoured in an app module (tried: the ids didn't move), so the ids are pinned with aapt2's own `--stable-ids` (`app/adhan-resource-ids.txt`, `uz.sakina.app:raw/adhan1 = 0x7f100000`, `…adhan2 = 0x7f100001`, passed through `androidResources.additionalParameters`). The names must use the application id; with the namespace `uz.sakina` aapt2 reserved the ids but didn't apply them. Gradle tracks the file's path, not its contents, which is fine for a file that must never change. Test `AdhanSoundIdsTest` checks `R.raw.adhan1`/`adhan2` and the URIs `Channels` builds. Shown to work by adding a raw file named before `adhan1`: without the pin the test failed (`expected: 2131755008 but was: 2131755009`); with it adhan1 stayed `0x7f100000` and the new file took `0x7f100002`. Release APK (`aapt2 dump`): `0x7f100000 raw/adhan1`, `0x7f100001 raw/adhan2`, as before. On the emulator the prayer channels still hold `…/2131755008` and `…/2131755009`, and Settings › Prayer reminders › Fajr › Play started the app's `MediaPlayer` (usage NOTIFICATION) from that URI. Full suite 765/765, lint 0 errors.
- Status: Fixed (09b3ed6)

### AUD-028 [Low] The import dialog's "notes" are day notes, and the Notes app isn't mentioned
- Location: `app/src/main/java/uz/sakina/ui/settings/SettingsScreen.kt:539` (`file.notes.size` with `settings_import_notes`)
- Problem: seen in the Phase 6 smoke test: "22 tasks and habits · 4 books · 6 notes · Qazo counts" for a file holding 7 notes in the Notes app. `file.notes` is the habit and book day notes; the Notes app's notes, folders and attachments travel in `extras["notes"]` and aren't counted, while Qazo is ("Qazo counts").
- Impact: someone checking the dialog before Replace may think part of their Notes is missing, or that the file has no Notes at all.
- Fix (approved by the owner 2026-10-27): `settings_import_notes` says "day note(s)" in English and "заметка дня" in Russian (Uzbek already said "izoh", which the Notes app calls "qayd"); a new `settings_import_notebook` ("7 notes", "7 ta qayd", "7 заметок") counts the Notes section's notes as All Notes does, leaving out Recently Deleted. Test `ImportDialogTest.dayNotesAndTheNotesAppAreCountedApart` (a real export with one day note and three Notes notes, one deleted) failed first (no "1 day note"), passes after. On the emulator the dialog now reads "22 tasks and habits · 4 books · 6 day notes · 7 notes · Qazo counts" (then cancelled). Full suite 772/772, lint 0 errors.
- Status: Fixed (32b3a86)

## Questions for owner

- ~~**Q7 (AUD-003, Low):** plurals for the five English strings that can read "1 pages", "1 pomodoros", "every 1 days"?~~ Answered 2026-10-27: fix it.
- ~~**Q6 (AUD-027, adhan channel sounds):** pin the ids (A), name-based sounds on new channels (B), or only a test (C)?~~ Answered 2026-10-27: A.
- ~~**Q4 (AUD-019, Auto Backup):** include Notes pictures and recordings in phone-to-phone transfers only (A), in the Google cloud backup too (B), or leave them out and say so (C)?~~ Answered 2026-10-27: A. Decision 198.
- ~~**Q5 (AUD-014):** OK to add one string, "Couldn't save the backup.", in every language for a failed export (5 files)?~~ Answered 2026-10-27: OK.
- ~~**Q3 (Notes search):** should Find and Notes search treat the Uzbek apostrophes `'`, `ʻ`, `’`, `‘` as the same character, as Quick Add already does?~~ Answered 2026-10-27: leave it as is.
- ~~**Q2 (Quick Add):** opened for another day, should "tomorrow", "friday", "next week" count from that day (as now) or from the real today (decision 8)?~~ Answered 2026-10-27: the current behaviour is right (adding a task from an upcoming day). Decision 197.
- ~~**Q1 (AUD-005):** in polar day or night, use the nearest latitude where prayer times exist (65°, recommended), or show those days without prayer times?~~ Answered 2026-10-27: nearest latitude (A).

## Recommendations (not implemented)

- **R1 Ticks keep running in the background.** 15 ViewModels share `stateIn(..., SharingStarted.Eagerly, ...)` over `DayStateSource.state`, which is a cold flow with its own per-minute `delay` loop for every collector. They run for as long as the ViewModel lives, even while the app is in the background. Consider `WhileSubscribed(5_000)` with lifecycle-aware collection, or one shared ticker (`shareIn`). `delay` also doesn't count deep sleep, so refreshing on `ON_START` would guarantee a fresh "now" after waking (in practice the app is frozen while cached and the overdue tick runs on unfreeze).
- **R2 Dead `BookRepository.delete(id)` / `restore(book)` and `PlannerRepository.deleteActivity(id)`.** Only tests use them; both deletes would leave day notes behind (`day_note` has no foreign key). Remove them, or route them through `deleteWithSnapshot`.
- **R4 Stats reads every DONE mark** (`StatsViewModel` → `observeAllDone()`) though it needs at most the last 180 days; `observeDone(from, to)` exists. Not a problem at today's sizes (years of daily habits are ~10k rows).
- **R5 Backups from a newer version are called "damaged".** `CURRENT_SCHEMA_VERSION` has stayed 1 through database v8 because new fields have defaults, which works. But when a future version adds a value to an enum that backups carry (category, habit kind, calculation method, reminder sound, Qazo or Pomodoro kinds…), this version will refuse the whole file as "damaged" rather than "from a newer version". Either raise `CURRENT_SCHEMA_VERSION` whenever a new enum value can reach a backup, or decode backups with `coerceInputValues` (as settings now are, AUD-009) where a field has a safe default.
- **R6 Unsaved edits don't survive process death.** The task, habit and book editors and Quick Add keep their forms in view-model memory, so if Android frees the app while it's in the background, the editor comes back showing the saved task (it reloads from its route, so nothing wrong is saved) and unsaved typing is gone. Notes saves as you type, and its editor and lists keep their ids in `SavedStateHandle`; onboarding and the add-book sheet use `rememberSaveable`. Keeping the editors' drafts in `SavedStateHandle` would close the gap.
- **R3 `EntryViewModel.save` writes in two transactions** (split/save, then `updateHabitLook`), so observers can see the in-between state for a frame and a process death between them leaves the look unapplied. One repository method doing both in one transaction would be cleaner.
