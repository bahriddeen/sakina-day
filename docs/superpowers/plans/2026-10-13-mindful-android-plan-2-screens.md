# Mindful Android — Plan 2 of 3: Screens

> Executed inline (superpowers:executing-plans) while the owner was asleep. Per the
> ledger ruling, this plan lists tasks, files, interfaces and acceptance checks rather
> than full code. Logic gets JVM/Robolectric tests first; every screen gets a
> Roborazzi screenshot that is compared by eye against `docs/reference/`.

**Spec:** `docs/superpowers/specs/2026-10-12-mindful-android-design.md` (§6, §8, §10)
**Builds on:** Plan 1 (`prayer/`, `planner/`, `data/`).

## Global Constraints (in addition to Plan 1's)
- Light theme only. Fonts: `FontFamily.Default` (the phone's system sans) and `FontFamily.Monospace`, the same as the original app, which bundled no fonts.
- Icons: Material Symbols outlined (`material-icons-extended`), as in the original.
- All user-facing text lives in `values/strings.xml` and `values-uz/strings.xml`.
- Screens read state only from ViewModel `StateFlow`s built on repository Flows; no screen keeps its own copy of stored data.
- `MainActivity` becomes an `AppCompatActivity` (needed for per-app language on API < 33).

## Tasks

### Task 1: Theme, tokens, shared components, screenshot test setup
Files: `ui/theme/{Tokens,Theme,Type}.kt`, `ui/components/{MCard,ScreenHeader,Pill,SectionLabel,CategoryDot,Buttons}.kt`, Roborazzi in the Gradle files.
Accept: `ComponentsScreenshotTest` renders the cards, pills and buttons; the PNG matches the reference style (white bordered cards on `#FAFBF6`, black selected pills).

### Task 2: App shell, navigation, locale
Files: `MainActivity.kt`, `ui/MindfulAppRoot.kt`, `ui/nav/{Routes,BottomBar}.kt`, manifest (AppCompat theme, locale service), `res/xml/locales_config.xml`.
Accept: 5 tabs with outline icons (active black); the entry editor route takes an optional activityId and date; the language switch applies immediately.

### Task 3: Time and day state
Files: `ui/state/NowTicker.kt` (Flow of `Instant`, ticking on each minute boundary), `ui/state/DayContext.kt` (combines settings → `DayScheduleFactory?`, today's key, the next prayer).
Tests: `DayContextTest` — no location gives a null schedule and the civil date as today; with location, today follows the Maghrib boundary.

### Task 4: Today screen
Files: `ui/today/{TodayViewModel,TodayScreen,PrayerDial,PrayerRow,TaskRow,CalendarPopup}.kt`.
Tests: `TodayViewModelTest` — builds a `DayPlan` from repositories; toggling a prayer writes `prayer_log`; toggling a task writes DONE and undo clears it; reorder writes per-day sort overrides; the "NOW" badge follows `currentPeriod`.
Accept: screenshot vs `today.jpeg` and `today-calendar.jpeg`; swipe right = done, swipe left = skip/delete with an Undo snackbar; long-press the drag handle to reorder; "show N done" collapses done tasks under past prayers.

### Task 5: Quick add sheet (smart entry)
Files: `ui/quickadd/{QuickAddViewModel,QuickAddSheet,TokenHighlight}.kt`.
Tests: `QuickAddViewModelTest` — typing produces token spans and a preview line; tapping a token disables it; Log saves through `QuickAddResolver` with the repository's last duration and category; a blank title disables Log.
Accept: screenshot vs `quick-add.jpeg` with highlighted tokens.

### Task 6: Entry editor
Files: `ui/entry/{EntryViewModel,EntryScreen}.kt`.
Tests: `EntryViewModelTest` — Save is disabled until there is a title; the preview shows the next occurrence and the count this month; editing a repeating activity with "This day only" creates a one-off for that day and skips the original occurrence; "All future" ends the original the day before and starts a copy (or updates in place when it starts today); Delete removes it.
Accept: screenshots vs `new-entry-1.jpeg` and `new-entry-2.jpeg`, with the header below the status bar.

### Task 7: Habits screen
Files: `ui/habits/{HabitsViewModel,HabitsScreen,HabitStrip}.kt`.
Tests: the ViewModel maps repeating activities plus all DONE overrides to `HabitSummary`; tapping a cell toggles DONE for that date.
Accept: screenshot vs `habits.jpeg`.

### Task 8: Stats screen
Files: `ui/stats/{StatsViewModel,StatsScreen,RadarChart,Sparkline}.kt`.
Tests: the ViewModel switches the window and recomputes; tapping a category lists its activities ranked by minutes.
Accept: screenshots vs `stats-1.jpeg` and `stats-2.jpeg`.

### Task 9: Books screen
Files: `ui/books/{BooksViewModel,BooksScreen}.kt`.
Tests: +1/+5/+10 and exact entry clamp; finishing moves the book to Finished; delete with undo restores it.
Accept: screenshot vs `books.jpeg`.

### Task 10: Settings screens
Files: `ui/settings/{SettingsViewModel,SettingsScreen,PrayerRemindersScreen,LocationProvider,Cities}.kt`.
Tests: method, high-latitude rule, madhhab, Hijri offset and language persist; manual city selection sets coordinates and timezone; reset and import go through `BackupManager`.
Accept: screenshots vs `settings-1.jpeg` and `settings-2.jpeg`, with the Profile, Backup, Permissions and Reset cards replacing the email, sign-out and delete-account cards.
