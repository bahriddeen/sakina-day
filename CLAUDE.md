# CLAUDE.md

Sakina (package `uz.sakina.app`; some identifiers still say "Mindful") is an offline-only Android planner (Kotlin, Jetpack Compose, Room, Hilt). Days are organised around the five daily prayers. It also has habits, books, statistics, and a "More" hub of mini-apps (Qazo tracker, Pomodoro, Notes, Alarm). There is no backend: data lives on the phone, in Google Auto Backup and in JSON export/import. UI languages: English, Uzbek (Latin, 2026 alphabet) and Russian. Nine colour themes, each light and dark (`docs/THEMES.md`).

## Commands

Gradle needs Android Studio's JDK:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
```

| Task | Command |
|---|---|
| All unit tests (JVM + Robolectric) | `./gradlew testDebugUnitTest` |
| One class or method | `./gradlew testDebugUnitTest --tests 'uz.sakina.qazo.QazoEstimatorTest'` (wildcards work) |
| Force a rerun (no cache) | `./gradlew testDebugUnitTest --rerun` |
| Lint | `./gradlew lintDebug` (report: `app/build/reports/lint-results-debug.xml`) |
| Release APK (R8) | `./gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk` |
| Record screenshot tests | `./gradlew recordRoborazziDebug --tests 'uz.sakina.ui.MiniAppsScreenshotTest'` → `app/screenshots/` |

- Screenshots are written only by `recordRoborazziDebug`; a plain test run just executes the scenes.
- Release signing reads `MINDFUL_STORE_FILE`, `MINDFUL_STORE_PASSWORD`, `MINDFUL_KEY_ALIAS`, `MINDFUL_KEY_PASSWORD` from `~/.gradle/gradle.properties`; without them the build is unsigned. Updates must use the same key.
- Lint errors are real bugs, especially `NewApi`: minSdk is 26, so e.g. `LocalDate.ofInstant` (API 34) crashes older phones.
- Git: remote is the private repo `bahriddeen/sakina-day`. Work on a feature branch, merge into `main` with `--no-ff`, run the full suite and lint on the merged tip, then push `main`. Other Claude sessions may use this checkout: stage files by name and leave changes you didn't make alone.

### Checking on a device

- Emulator AVD: `Medium_Phone_API_37.0`. It has the **release**-signed app, so install `app-release.apk` (`adb install -r`); a debug APK fails with a signature mismatch.
- Open a mini-app directly: `adb shell am start -n uz.sakina.app/uz.sakina.MainActivity --es uz.sakina.OPEN notes` (or `notes/quick`, `qazo`, …).
- Right after `adb install`, System UI relaunches the app and drops the extras. Wait a few seconds before `am start`.
- `adb shell input text` types faster than a person; editor glitches only seen that way are expected (see Notes editor).

## Architecture

Package root: `app/src/main/java/uz/sakina/`.

**Pure domain (no Android types, unit-tested on the JVM)**
- `prayer/`: prayer times (adhan library behind `PrayerTimesSource`) and Hijri date. `DaySchedule` covers one calendar day, midnight to midnight.
- `planner/`: `Activity`, `RecurrenceRule`, `Anchor` (after a prayer, or a fixed minute), `OccurrenceOverride` (per-day DONE / SKIPPED / SLIPPED / moved / reordered), `DayPlanner` (builds Today's blocks), `HabitStats` / `HabitAnalytics` / `StatsCalculator`, and `parse/SmartAddParser` (quick-add parser for English, Uzbek, Russian).
- `focus/FocusEngine`, `qazo/QazoEstimator`: state machines and calculations behind the mini-apps.
- `notes/doc/`: the Notes document model (`NoteDoc` = blocks with inline `Span`s), all editing rules (`DocEditor`), `Markdown`, `NoteMath`, `Find`/`NoteOverview`.

**Habits are repeating Activities, not a separate table**
- **Series:** a "from this day on" edit splits an activity. The new part gets `seriesId` pointing at the original; `HabitSeries` groups the parts. History, notes, order and look (`updateHabitLook`) follow the series key; delete and restore act on the whole series.
- **Kinds:** `HabitKind.QUIT` habits record slips (`OccurrenceStatus.SLIPPED`); `HabitDays.good()` turns them into "clean days" for stats. QUIT activities are filtered out of `DayPlanner`, `NotificationPlanner`, the widget and Today's progress ring.
- **Stopping:** sets `endDate`. Restarting inserts a new linked part, so the gap doesn't count as missed.

**Data**
- One Room database, `data/db/MindfulDatabase`, schema exported to `app/schemas/`. Every version bump: raise `DB_VERSION`, write a `MIGRATION_x_y` that only adds things, add it to `ALL_MIGRATIONS` (registered by `di/DataModule`), and add a case in `MigrationTest`. `MigrationRegistrationTest` catches a missing migration, a gap in the chain from 1, a missing schema file, or a builder that can't open a version-1 database.
- Repositories in `data/` are the only writers. Multi-step writes use `db.withTransaction`.
- Settings are one JSON blob in DataStore (`data/settings/AppSettings`); new fields need defaults.
- `data/backup/BackupManager` exports/imports all tables plus `extras` (mini-app data). New fields need defaults so older backups still import.

**UI**
- **Navigation:** `ui/MindfulAppRoot` is the single NavHost with type-safe `@Serializable` routes. Bottom tabs: Today, Habits, Stats, Books, plus More. Screens without the tab bar must pad lists with `screenPadding()` so the last row clears the gesture bar.
- **ViewModels** expose `StateFlow`s combining repository flows with `DayStateSource` (today in the settings timezone, plus week start). Composables come in pairs: `XScreen` (hiltViewModel) and a stateless `XContent`, which screenshot tests render.
- **Icons:** use `ui/icons/Cupertino` (`CupertinoIcons.kt`, generated from Flutter's Cupertino Icons font). Don't add `Icons.Outlined`/`Filled`; to add a glyph, regenerate the file from the font rather than hand-writing paths. Exceptions: habit picker icons with no Cupertino counterpart (`IconCatalog`) and Notes' text-format keys.
- **Shared values:** first day of the week is `LocalWeekStart` (use `weekOrder()` / `startOfWeek()` from `planner/WeekStart.kt`). Habit and book icons/colours are in `ui/icons/IconCatalog` and `HabitPalette`; their stored keys must never be renamed.
- **Themes:**
  - `ui/theme/ThemeCatalog` holds every theme: one `ThemeSpec` line plus a `theme_<key>` string. The key is stored in settings and backups; never rename it.
  - `MindfulTheme(colors)` provides `LocalMindfulColors` and builds Material's `ColorScheme`.
  - `Tokens` and `Type` (and Notes' `NotesColors` / `NotesType`) are `@Composable` getters reading the active theme. No colour literals in screens. Inside a `Canvas`, `remember {}` or a `VisualTransformation`, read the colour into a local first.
  - Use `OnSelected`, `OnDanger`, `OnNow` for content on filled colours, not white or `Card`. Use `HabitPalette.color(key)` in UI code so "ink" and "no colour" follow the theme.
  - `ThemeCatalogTest` checks WCAG contrast for every theme; run it after changing a colour.
- **Single activity:** `MainActivity` is `singleTask`. Notifications open mini-apps through `EXTRA_OPEN`.
- **App icon:** launcher and "Add to Note" share entries sit on eighteen `<activity-alias>`es of `MainActivity` (`AppIconInk` … `AppIconClay`, `AppIconInkLight` … `AppIconClayLight`), not on `MainActivity`. `appicon/AppIconSwitcher` keeps exactly one enabled, following `AppSettings.appIcon`. Never rename an alias: that drops the icon from home screens. Launch from adb with `-n uz.sakina.app/uz.sakina.MainActivity`.
- **First-run setup:** `ui/onboarding` (language, location, city, permissions). `MainActivity` shows it instead of `MindfulAppRoot` while `showSetup(setupAtLaunch, settings)` holds: `needsOnboarding` (no city and `onboardingDone` false) is decided once at launch, until `OnboardingViewModel.finish()`. The location/city/permission steps sit on a photo (`res/drawable-nodpi/onboarding_mosque.jpg`, licence in `docs/licenses/`) with a fixed palette, not the theme.

**More hub / mini-apps (`more/`)**
- A mini-app is a module binding `@IntoSet` implementations of:
  - `MiniApp`: the card, the status flow, and its nav screens via `NavGraphBuilder.screens`;
  - `MiniAppLifecycle`: channels on app start; `restore()` on app start, boot and app update;
  - `MiniAppBackup`: its own JSON section.
- Adding one touches none of the bottom bar, NavHost, boot receiver or BackupManager. See `qazo/QazoModule.kt`, `focus/FocusModule.kt`.
- `MiniApp.deepLink(path)` maps an `EXTRA_OPEN` of `"<id>/<path>"` to a screen (Notes: `notes/quick`, `notes/share/<text>`).

**Notes UI (`notes/ui`)**
- Notes has its own look, not the app's. Before changing a Notes screen, check DECISIONS 59–74 and 85–88.
- Build Notes screens from the kit in `NotesUi.kt`: `NotesColors` / `NotesType` (font `NotesFont`, Pretendard), `NotesTopBar`, `BarIcon` / `CircleBarIcon` / `BarText`, `GroupCard` / `NotesRow`, `NotesBottomBar`, `IosMenu` with `MenuTile` / `MenuItem` (items with `children` open in place), `ComposeIcon`.
- Material `Icons.Rounded` only for the text-format keys; all other icons are Cupertino.
- Notes strings live in `strings_notes.xml` under `res/values/`, `res/values-uz/` and `res/values-ru/`. Every key must be in all of them.
- **Russian** (`values-ru`): every string, list and plural must be translated. Plurals need all four forms (one, few, many, other); "one" also covers 21, 31…, so it keeps the number. Write prayer names after a preposition as "после намаза %s" so they never need declining. `RussianLanguageTest` fails on a missing key or list, so a new string needs a Russian line too. Quick Add, `CategoryClassifier` (mostly stems, matched as prefixes), and icon and city search understand Russian; a city typed in Russian is shown in Russian.
- **One Uzbek:** `values-uz` is Özbekça (code "uz"), in the 2026 alphabet only (ş, ç, ö, ğ), edited by hand; `UzbekAlphabetsTest` fails on an old spelling (sh, ch, oʻ, gʻ). Date and place names Android supplies still come in the old one: show every date with words through `ui/formatUi` (other text through `inAppAlphabet`). Anything matching what people type (Quick Add, category guess, city and icon search) must accept both spellings: compare through `planner/uzbekToDigraphs`, and in `SmartAddParser` keep keywords in sh/ch (rules match ş/ç automatically) because match positions are shown.
- Exports (`notes/platform/NoteExport`, `doc/NoteHtml`) write to `cacheDir/exports` and share through the FileProvider `${applicationId}.notes.files` (`res/xml/notes_file_paths.xml`). A new shared folder needs a path entry there.

**Notes editor (`notes/ui/editor`)**
- One `BasicTextField` per line. Each field's text starts with an invisible `SENTINEL` so Backspace at the start of a line reaches `onFieldChange` and can join lines. Never store or count the sentinel.
- Every rule lives in `DocEditor`; the view model only applies `EditResult`s. A `structural` result rebuilds the fields and moves focus.
- Keys typed into a field the view model just rewrote are replayed through the `stale` map. Keys typed while focus is moving to a new line can still be lost (known limit).
- There is no note lock. The `locked`/`sealed` columns and lock settings fields are unused; `NotesRepository.clearLocks()` turns any old locked note into an ordinary one.

**Notifications**
- `notify/AlarmScheduler` keeps 48 hours of exact alarms (`USE_EXACT_ALARM`), driven by `NotificationPlanner`.
- Cancelling a PendingIntent needs the same action and request code, so the scheduler stores both as `"code|action"`.
- **Nothing may need the app to be opened.** `BootReceiver` re-arms after a restart, an update, a clock or zone change and Android 12's exact-alarm permission (`StartupTest`); each step runs even if one before it fails. `reschedule()` arms its own retry first: the maintenance alarm is the only thing that keeps the 48 hours rolling.
- `alarm/ui/Autostart` lists the makers' Autostart pages (unofficial, they move); it can't be read, so `AlarmHealth` asks once. `AlarmHealth.remindersBlocked` drives the row in Settings › Reminders.
- Pomodoro (`focus/platform/FocusController`) has no foreground service: an exact alarm at `endsAt` plus a chronometer notification; the UI derives remaining time from timestamps. Every action goes through `FocusRepository.update`.

**Alarm (`alarm/`)**
- Room (`alarm/data`) is the truth, but **ringing never opens it**. `platform/AlarmController` keeps `RingFile` (one JSON file in device-protected storage: alarms, two weeks of ring times, running sessions) and arms `AlarmManager.setAlarmClock` from that copy. After a restart the app runs before the phone is unlocked, when settings, Room and ordinary preferences throw: nothing built by `MindfulApp`, `AlarmReceivers`, `RingService` or `RingActivity` may touch them. In `MindfulApp` every injected field is `dagger.Lazy`, and ordinary start-up waits in `startUnlocked`. `LockedStartTest` guards this; only `uz.sakina.alarm.*` components may be `directBootAware`.
- Every rule of ringing is in the pure `RingEngine` (state to state); `RingLoop` makes the sound match the state twice a second, so the service can die and restart at any moment. UI and notification buttons go through `AlarmController.act { state, now -> RingEngine.… }`.
- A ringing session's clock jump is dealt with first (`RingEngine.noticeJump`), before anything that sets `aliveAt` or counts ringing time; otherwise moving the clock ends a hard alarm. A database error must never escape a ringing broadcast: use `trySync`.
- An alarm rings once per day: `RingData.handled` holds the last day rung, so a prayer time that moves later after it rang doesn't ring again. Saving an alarm sets `since`, which clears that.
- Android traps found on the way: the phone may sleep between the alarm's broadcast ending and the sound starting, so `RingAwake` holds it awake from `startRinging` to the end (emulators never sleep like that, only tests show it); the service notification needs `FOREGROUND_SERVICE_IMMEDIATE`; under total silence the alarm volume reads 0, so `RingVolume` doesn't touch it then; CameraX needs its configuration given explicitly before unlock; the app's language isn't applied before unlock, so `AppLanguage.of` wraps contexts; a horizontal slide near the edge needs `systemGestureExclusion`.
- `AlarmTask`, `AlarmAnchor` and sound keys are stored in the database, backups and the copy: never rename one. Task engines (`alarm/task`) are pure. Colours and type: `AlarmColors` / `AlarmType`; the ringing page uses `RingColors` (always black, it can't read the theme).
- Strings are in `strings_alarm.xml` (all three languages).
- **Trying it on the emulator:** it has one CPU core and starves; start a throwaway copy with `-read-only -cores 4 -memory 4096`. `Test this alarm` in the editor rings in 5 s. Before unlock: `adb shell locksettings set-pin 1234`, `adb reboot`; `uiautomator` sees nothing then, so use screenshots. Barcodes: `adb emu virtualscene-image wall code.png`, then `adb emu automation play <sdk>/emulator/resources/macros/Walk_to_image_room`. Shaking: alternate `adb emu sensor set acceleration 45:0:0` and `0:9.81:0`.

## Tests

- `testing/TestEnv` provides an in-memory DB, a temp DataStore, repositories, and a fixed clock (Tashkent, Tue 2026-10-13 23:11). Create ViewModels through `env.vm { … }` so they are cleared at teardown, and wait on flows with `flow.await { predicate }`. The predicate must describe the final state; awaiting an intermediate value is flaky.
- Notes editor tests pass `env.writer`, never their own `NotesWriter()`: leaving a note saves it after the screen is gone, and `env.close()` waits for that. Otherwise it fails in whichever Compose test comes next ("uncaught exceptions before the test").
- Robolectric runs a plain `Application` (`app/src/test/resources/robolectric.properties`) so `MindfulApp` start-up work can't race tests.
- `@Test` functions written as `= runBlocking { … }` must end in `Unit` (or a non-assert expression), or JUnit rejects the class.
- R8 keep rules in `app/proguard-rules.pro` (WorkManager, Glance `ActionCallback`, every `GlanceAppWidget`) are required: without them R8 merges the widget classes and Glance, which tells widgets apart by class name, draws the wrong content. Check the release build on a device when touching widgets or reflection.

## Docs

- `docs/DECISIONS.md`: running list of product decisions made on the owner's behalf. Append to it when making new ones.
- `docs/demo/sakina-day-demo.json`: demo data, made by `demo/DemoDataGenerator` (writes `app/build/demo/sakina-day-demo.json`; copy it here to refresh). Checked by `DemoBackupTest`, along with the older `mindful-demo-backup.json`.
