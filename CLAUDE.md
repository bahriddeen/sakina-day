# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

Sakina (formerly "Mindful"; package `uz.sakina.app`) is a personal, offline-only Android planner (Kotlin, Jetpack Compose, Room, Hilt). It is a rebuild of the mindful.so Expo app. Days are organised around the five daily prayers. It also has habits, books, statistics, and a "More" hub of mini-apps (Qazo tracker, Pomodoro, Notes). The app has no backend: data lives on the phone, in Google Auto Backup and in JSON export/import. UI languages are English, Uzbek (Latin script, in two alphabets) and Russian. There are nine colour themes, each in light and dark (see `docs/THEMES.md`).

## Commands

Gradle needs Android Studio's JDK:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
```

| Task | Command |
|---|---|
| All unit tests (JVM + Robolectric) | `./gradlew testDebugUnitTest` |
| One class or method | `./gradlew testDebugUnitTest --tests 'uz.sakina.qazo.QazoEstimatorTest'` (wildcards work: `'uz.sakina.ui.habits.*'`) |
| Force a real rerun (no cache) | `./gradlew testDebugUnitTest --rerun` |
| Lint | `./gradlew lintDebug` (report: `app/build/reports/lint-results-debug.xml`) |
| Release APK (R8 minified) | `./gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk` |
| Record screenshot tests | `./gradlew recordRoborazziDebug --tests 'uz.sakina.ui.MiniAppsScreenshotTest'` → PNGs in `app/screenshots/` |

Notes:
- **Screenshots** are written only by `recordRoborazziDebug`; a plain test run just executes the scenes.
- **Release signing** reads `MINDFUL_STORE_FILE`, `MINDFUL_STORE_PASSWORD`, `MINDFUL_KEY_ALIAS` and `MINDFUL_KEY_PASSWORD` from `~/.gradle/gradle.properties`. Without them the release build is unsigned. Updates must be signed with the same key.
- **Lint errors are real bugs.** Treat `NewApi` especially seriously: minSdk is 26, so for example `LocalDate.ofInstant` (API 34) crashes older phones.
- **Git:** the remote is the private GitHub repo `bahriddeen/sakina-day` (renamed from mindful-android; the local folder keeps the old name). Work on a feature branch, merge it into `main` with `--no-ff`, run the full suite and lint on the merged tip, then push `main`. Other Claude sessions sometimes work in this same checkout: stage files by name and leave changes you didn't make alone.

### Checking on a device

- The emulator AVD is `Medium_Phone_API_37.0`. It has the **release**-signed app installed, so install `app-release.apk` (`adb install -r`). A debug APK fails with a signature mismatch.
- Open a mini-app directly with `adb shell am start -n uz.sakina.app/uz.sakina.MainActivity --es uz.sakina.OPEN notes` (or `notes/quick`, `qazo`, …).
- Right after `adb install`, System UI relaunches the app and drops the extras. Wait a few seconds before `am start`, or the deep link lands on Today.
- `adb shell input text` types faster than any person; editor glitches that only show up that way are expected (see the Notes editor notes below).

## Architecture

Package root: `app/src/main/java/uz/sakina/`.

**Pure domain, kept free of Android types and unit-tested on the JVM**
- `prayer/`: prayer times (adhan library behind `PrayerTimesSource`) and the Hijri date. `DaySchedule` covers one calendar day, midnight to midnight.
- `planner/`:
  - `Activity`, `RecurrenceRule`, `Anchor` (after a prayer, or a fixed minute), `OccurrenceOverride` (per-day DONE / SKIPPED / SLIPPED / moved / reordered);
  - `DayPlanner`, which builds Today's blocks;
  - `HabitStats` / `HabitAnalytics` / `StatsCalculator`;
  - `parse/SmartAddParser`, the Todoist-style quick-add parser for English, Uzbek and Russian.
- `focus/FocusEngine` and `qazo/QazoEstimator`: pure state machines and calculations behind the mini-apps.
- `notes/doc/`: the Notes document model (`NoteDoc` = blocks with inline `Span`s) and all editing rules (`DocEditor`), plus `Markdown`, `NoteMath` and `Find`/`NoteOverview`.

**Habits are repeating Activities, not a separate table**
- **Series:** a "from this day on" edit splits an activity. The new part gets `seriesId` pointing at the original, and `HabitSeries` groups the parts back into one habit. History, notes, order and look (`updateHabitLook`) follow the series key; delete and restore operate on the whole series.
- **Kinds:** `HabitKind.QUIT` habits record slips (`OccurrenceStatus.SLIPPED`), and `HabitDays.good()` turns them into "clean days" for the stats code. QUIT activities are filtered out of `DayPlanner`, `NotificationPlanner`, the widget and Today's progress ring.
- **Stopping:** stopping a habit sets `endDate`. Restarting inserts a new linked part, so the gap doesn't count as missed.

**Data**
- One Room database, `data/db/MindfulDatabase`, with an exported schema in `app/schemas/`. Every version bump: raise `DB_VERSION`, write a `MIGRATION_x_y` that only adds things, add it to `ALL_MIGRATIONS` (which `di/DataModule` registers), and add a case in `MigrationTest`. `MigrationRegistrationTest` fails if a migration is missing from the list, the chain from 1 has a gap, a schema file is missing, or the app's own builder can't open a version-1 database.
- Repositories in `data/` are the only writers. Multi-step writes use `db.withTransaction`.
- Settings are a single JSON blob in DataStore (`data/settings/AppSettings`), and new fields need defaults.
- `data/backup/BackupManager` exports and imports all tables plus `extras` (mini-app data). New fields need defaults so older backup files still import.

**UI**
- **Navigation:** `ui/MindfulAppRoot` is the single NavHost with type-safe `@Serializable` routes. Four bottom tabs (Today, Habits, Stats, Books) plus More. Screens without the tab bar must pad lists with `screenPadding()` so the last row clears the gesture bar.
- **ViewModels** expose `StateFlow`s built by combining repository flows with `DayStateSource` (today in the settings timezone, plus the week start). Composables come in pairs: `XScreen` (wired to a hiltViewModel) and a stateless `XContent`, which the screenshot tests render.
- **Icons:** the whole app uses `ui/icons/Cupertino` (`CupertinoIcons.kt`): iOS glyphs generated from Flutter's Cupertino Icons font (MIT), the family the Notes reference app uses. Don't add `Icons.Outlined`/`Filled` icons; to add a glyph, regenerate the file from the font rather than hand-writing paths. The exceptions: habit picker icons with no Cupertino counterpart (`IconCatalog`) and Notes' text-format keys.
- **Shared values:** the user's first day of the week is `LocalWeekStart`, provided at the root (use `weekOrder()` / `startOfWeek()` from `planner/WeekStart.kt`). Icons and colours for habits and books are in `ui/icons/IconCatalog` and `HabitPalette`. Their stored keys must never be renamed.
- **Themes:**
  - `ui/theme/ThemeCatalog` holds every theme. A theme is one `ThemeSpec` line plus a `theme_<key>` string. Its key is stored in settings and backups, so never rename one.
  - `MindfulTheme(colors)` provides `LocalMindfulColors` and builds Material's `ColorScheme` from it.
  - `Tokens` and `Type` (and Notes' `NotesColors` and `NotesType`) are `@Composable` getters that read the active theme. Never write colour literals in a screen. Inside a `Canvas`, `remember {}` or a `VisualTransformation`, read the colour into a local first.
  - Use `OnSelected`, `OnDanger` and `OnNow` for content on filled colours, not white or `Card`. Use `HabitPalette.color(key)` in UI code, so "ink" and "no colour" follow the theme.
  - `ThemeCatalogTest` checks WCAG contrast for every theme. Run it after changing a colour.
- **Single activity:** `MainActivity` is `singleTask`. Notifications open mini-apps through `EXTRA_OPEN`.
- **App icon:** the launcher and "Add to Note" share entries are on eighteen `<activity-alias>`es of `MainActivity` (`AppIconInk` … `AppIconClay`, and `AppIconInkLight` … `AppIconClayLight`), not on `MainActivity` itself. `appicon/AppIconSwitcher` keeps exactly one enabled, following `AppSettings.appIcon` (Settings › App icon). Never rename an alias: that drops the icon from people's home screens. Launch from adb with `-n uz.sakina.app/uz.sakina.MainActivity` as before.
- **First-run setup:** `ui/onboarding` (welcome with language, location, city, permissions). `MainActivity` shows it instead of `MindfulAppRoot` while `showSetup(setupAtLaunch, settings)` holds: `needsOnboarding` (no city and `onboardingDone` false) decided once at launch, until `OnboardingViewModel.finish()`. The location/city/permission steps sit on a photo (`res/drawable-nodpi/onboarding_mosque.jpg`, 1080 px wide, Unsplash licence, see `docs/licenses/`) with their own fixed palette, not the theme.

**More hub / mini-apps (`more/`)**
- A mini-app is a module that binds `@IntoSet` implementations of:
  - `MiniApp`: the card, the status flow, and its own nav screens via `NavGraphBuilder.screens`;
  - `MiniAppLifecycle`: channels on app start; `restore()` on app start, boot and app update;
  - `MiniAppBackup`: its own JSON section.
- Adding a mini-app touches none of the bottom bar, NavHost, boot receiver or BackupManager. See `qazo/QazoModule.kt` and `focus/FocusModule.kt`.
- `MiniApp.deepLink(path)` maps an `EXTRA_OPEN` of `"<id>/<path>"` to a screen (Notes uses `notes/quick` from its Quick Settings tile and `notes/share/<text>` for text shared into the app).

**Notes UI (`notes/ui`)**
- Notes deliberately copies the reference app (an Apple Notes clone) button for button, not the rest of Mindful's look. Before changing a Notes screen, check the owner's screenshots and DECISIONS 59–74 and 85–88.
- Build Notes screens from its own kit in `NotesUi.kt`:
  - `NotesColors` / `NotesType`, in the `NotesFont` (Pretendard, OFL, `res/font/pretendard_std_variable.ttf`);
  - `NotesTopBar`, `BarIcon` / `CircleBarIcon` / `BarText`, `GroupCard` / `NotesRow`, `NotesBottomBar`;
  - `IosMenu` with `MenuTile` / `MenuItem` (items with `children` open in place), and `ComposeIcon`.
  - Material `Icons.Rounded` only for the text-format keys, as the reference does (all other icons: see Icons below).
- Notes strings live in `res/values/strings_notes.xml`, `res/values-uz/strings_notes.xml` and `res/values-ru/strings_notes.xml`. Every key must be in all of them.
- **Russian** (`values-ru`, 22 Oct): every string, list and plural is translated; plurals need all four Russian forms (one, few, many, other), and "one" also covers 21, 31…, so it keeps the number. Prayer names after a preposition are written "после намаза %s", so they never need declining. `RussianLanguageTest` fails if a key or list is missing. A new string needs a Russian line too. Quick Add, the category guess (`CategoryClassifier`, mostly stems that also match as a prefix) and icon and city search understand Russian; a city typed in Russian is shown in Russian.
- **Two Uzbek options:** `values-uz` is Oʻzbekcha (the current alphabet, code "uz") and `values-uz-rXN` is Özbekça (the 2026 alphabet: ş, ç, ö, ğ; code "uz-XN"). Edit only `values-uz`, then run `tools/uz_new_alphabet.py` from the repo root to regenerate `values-uz-rXN`; never edit the latter by hand. `UzbekAlphabetsTest` checks both have every key and keep to their alphabet. Anything that matches what people type (Quick Add, category guess, city and icon search) must accept both spellings: compare through `planner/uzbekToDigraphs`, and in `SmartAddParser` keep keywords in sh/ch (rules match ş/ç automatically) because match positions are shown.
- Exports (`notes/platform/NoteExport`, `doc/NoteHtml`) write to `cacheDir/exports` and share through the FileProvider `${applicationId}.notes.files` (`res/xml/notes_file_paths.xml`). A new shared folder needs a path entry there.

**Notes editor (`notes/ui/editor`)**
- One `BasicTextField` per line, not a single field. Each field's text starts with an invisible `SENTINEL` so Backspace at the start of a line reaches `onFieldChange` and can join lines. Never store or count the sentinel.
- Every rule lives in `DocEditor`; the view model only applies `EditResult`s. A `structural` result rebuilds the fields and moves focus.
- Keys typed into a field the view model just rewrote are replayed through the `stale` map. Keys typed while focus is moving to a new line can still be lost, a known limit of the one-field-per-line design.
- There is no note lock (the owner removed it). The `locked`/`sealed` columns and the lock settings fields are unused leftovers; `NotesRepository.clearLocks()` turns any old locked note back into an ordinary one.

**Notifications**
- `notify/AlarmScheduler` keeps 48 hours of exact alarms (`USE_EXACT_ALARM`), driven by `NotificationPlanner`.
- Cancelling a PendingIntent requires the same action and request code, so the scheduler stores both as `"code|action"`.
- Pomodoro (`focus/platform/FocusController`) has no foreground service. It uses an exact alarm at `endsAt` and a chronometer notification, and the UI derives remaining time from timestamps. Every action goes through `FocusRepository.update`.

## Tests

- `testing/TestEnv` provides an in-memory DB, a temp DataStore, repositories, and a fixed clock (Tashkent, Tue 2026-10-13 23:11). Create ViewModels through `env.vm { … }` so they are cleared at teardown, and wait on flows with `flow.await { predicate }`. The predicate must describe the final state; awaiting an intermediate value makes tests flaky.
- Robolectric runs a plain `Application` (`app/src/test/resources/robolectric.properties`) so `MindfulApp` start-up work can't race tests.
- `@Test` functions written as `= runBlocking { … }` must end in `Unit` (or a non-assert expression), or JUnit rejects the class.
- R8 keep rules in `app/proguard-rules.pro` (WorkManager, Glance `ActionCallback`, every `GlanceAppWidget`) exist because the widgets broke in release builds without them: R8 merged the three widget classes into one, and Glance, which tells widget kinds apart by class name, then drew Today's content in the Pomodoro widget. Check the release build on a device when touching the widgets or reflection.

## Docs

- `docs/DECISIONS.md`: the running list of product decisions made on the owner's behalf. Append to it when making new ones.
- `docs/superpowers/specs` and `docs/superpowers/plans`: the original design spec and implementation plans.
- `docs/mini-apps/`: APK analysis and architecture for the More hub.
- `docs/demo/sakina-day-demo.json`: current demo data (two months of habits, prayers, books, Qazo, Pomodoro and Notes), made by `demo/DemoDataGenerator` (writes `app/build/demo/sakina-day-demo.json`; copy it here to refresh). `mindful-demo-backup.json` is the older one. Both are checked by `DemoBackupTest`.
- `docs/reference/`: screenshots of the original app.
