# Duha and Tahajjud Reminders Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** An optional notification reminder for Duha and one for Tahajjud, set on their own screen under Settings › Reminders.

**Architecture:** Two enums and a pure time calculator in `prayer/`, stored as two new `AppSettings` fields. `NotificationPlanner` adds a third `AlarmEvent` kind, which the existing `AlarmScheduler` schedules and cancels; `AlarmReceiver` posts it on a new channel. A new screen edits the two fields.

**Tech Stack:** Kotlin, Jetpack Compose, Hilt, DataStore, JUnit4 + Truth, Robolectric, Roborazzi.

**Spec:** `docs/superpowers/specs/2026-11-28-duha-tahajjud-reminders-design.md`

## Global Constraints

- Run Gradle with `export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"`. All paths below are from the repo root; `…/` means `app/src/main/java/uz/sakina/`, `…test/` means `app/src/test/java/uz/sakina/`.
- minSdk is 26.
- Work on branch `feature/duha-tahajjud`. Stage files by name; leave `app/local.properties` and `docs/screenshots/` alone.
- Do not add values to the `Prayer` enum. Prayer reminders, task reminders, Today, the widget and Qazo behave as before.
- Both reminders default to Off. Enum and field names are stored in settings and backups: never rename them after this ships.
- Every new string goes in `values/`, `values-uz/` and `values-ru/` `strings.xml`; then run `tools/uz_new_alphabet.py`. Never edit `values-uz-rXN` by hand.
- Icons come from `ui/icons/Cupertino`; colours from `Tokens` / `Type`, no colour literals.
- Commit messages end with `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`.

## Review Focus

1. A choice changed or turned off must leave no old alarm behind (test in Task 2).
2. Settings or a backup saved before this change must load with both Off (test in Task 1).
3. A last third that starts before midnight must still be planned (test in Task 2).
4. Far north in summer or winter: no crash, and no Duha at or after Dhuhr (test in Task 2).
5. No saved location: neither reminder is planned (test in Task 2).

---

### Task 1: Choices and times

**Files:**
- Create: `…/prayer/Nafl.kt`
- Modify: `…/data/settings/AppSettings.kt`
- Test: `…test/prayer/NaflTimesTest.kt`

**Interfaces:**
- Consumes: `DaySchedule.timeOf(Prayer): Instant`.
- Produces, in package `uz.sakina.prayer`:
  - `enum class Nafl { DUHA, TAHAJJUD }`
  - `@Serializable enum class DuhaReminder { OFF, AFTER_SUNRISE_20, AFTER_SUNRISE_45, AFTER_SUNRISE_60, HALFWAY }`
  - `@Serializable enum class TahajjudReminder { OFF, BEFORE_FAJR_30, BEFORE_FAJR_60, BEFORE_FAJR_90, LAST_THIRD }`
  - `object NaflTimes { fun duha(day: DaySchedule, choice: DuhaReminder): Instant?; fun tahajjud(previous: DaySchedule, day: DaySchedule, choice: TahajjudReminder): Instant? }`
  - `AppSettings.duha: DuhaReminder = DuhaReminder.OFF`, `AppSettings.tahajjud: TahajjudReminder = TahajjudReminder.OFF`

- [ ] **Step 1: Write the failing test**

```kotlin
class NaflTimesTest {
    private fun at(text: String): Instant = Instant.parse("${text}:00Z")
    private fun schedule(day: String, vararg times: Pair<Prayer, String>) = DaySchedule(
        LocalDate.parse(day), at("${day}T00:00"), at("${day}T00:00").plus(Duration.ofDays(1)),
        times.associate { it.first to at(it.second) },
    )
    private val previous = schedule("2026-11-27", Prayer.MAGHRIB to "2026-11-27T17:00", Prayer.ISHA to "2026-11-27T18:30")
    private val day = schedule("2026-11-28", Prayer.FAJR to "2026-11-28T06:00", Prayer.SUNRISE to "2026-11-28T07:30", Prayer.DHUHR to "2026-11-28T12:10")

    @Test fun duhaChoices() {
        assertThat(NaflTimes.duha(day, DuhaReminder.OFF)).isNull()
        assertThat(NaflTimes.duha(day, DuhaReminder.AFTER_SUNRISE_20)).isEqualTo(at("2026-11-28T07:50"))
        assertThat(NaflTimes.duha(day, DuhaReminder.AFTER_SUNRISE_45)).isEqualTo(at("2026-11-28T08:15"))
        assertThat(NaflTimes.duha(day, DuhaReminder.AFTER_SUNRISE_60)).isEqualTo(at("2026-11-28T08:30"))
        assertThat(NaflTimes.duha(day, DuhaReminder.HALFWAY)).isEqualTo(at("2026-11-28T09:50"))
    }

    @Test fun duhaNeverReachesDhuhr() {
        val short = schedule("2026-12-21", Prayer.SUNRISE to "2026-12-21T11:10", Prayer.DHUHR to "2026-12-21T12:10")
        assertThat(NaflTimes.duha(short, DuhaReminder.AFTER_SUNRISE_60)).isNull()
        assertThat(NaflTimes.duha(short, DuhaReminder.AFTER_SUNRISE_45)).isEqualTo(at("2026-12-21T11:55"))
    }

    @Test fun tahajjudChoices() {
        assertThat(NaflTimes.tahajjud(previous, day, TahajjudReminder.OFF)).isNull()
        assertThat(NaflTimes.tahajjud(previous, day, TahajjudReminder.BEFORE_FAJR_30)).isEqualTo(at("2026-11-28T05:30"))
        assertThat(NaflTimes.tahajjud(previous, day, TahajjudReminder.BEFORE_FAJR_60)).isEqualTo(at("2026-11-28T05:00"))
        assertThat(NaflTimes.tahajjud(previous, day, TahajjudReminder.BEFORE_FAJR_90)).isEqualTo(at("2026-11-28T04:30"))
        // Maghrib 17:00 to Fajr 06:00 is 13 h; two thirds of it have passed at 01:40.
        assertThat(NaflTimes.tahajjud(previous, day, TahajjudReminder.LAST_THIRD)).isEqualTo(at("2026-11-28T01:40"))
    }

    @Test fun tahajjudNeverReachesIsha() {
        val lateIsha = schedule("2026-11-27", Prayer.MAGHRIB to "2026-11-27T17:00", Prayer.ISHA to "2026-11-28T04:30")
        assertThat(NaflTimes.tahajjud(lateIsha, day, TahajjudReminder.BEFORE_FAJR_90)).isNull()
        assertThat(NaflTimes.tahajjud(lateIsha, day, TahajjudReminder.BEFORE_FAJR_60)).isEqualTo(at("2026-11-28T05:00"))
    }

    @Test fun theLastThirdMayStartBeforeMidnight() {
        val early = schedule("2026-11-27", Prayer.MAGHRIB to "2026-11-27T14:00", Prayer.ISHA to "2026-11-27T15:30")
        val fajrAtTwo = schedule("2026-11-28", Prayer.FAJR to "2026-11-28T02:00")
        assertThat(NaflTimes.tahajjud(early, fajrAtTwo, TahajjudReminder.LAST_THIRD)).isEqualTo(at("2026-11-27T22:00"))
    }

    @Test fun olderSettingsLoadWithBothOff() {
        val old = MindfulJson.decodeFromString(AppSettings.serializer(), """{"city":"Andijon"}""")
        assertThat(old.duha).isEqualTo(DuhaReminder.OFF)
        assertThat(old.tahajjud).isEqualTo(TahajjudReminder.OFF)
        val chosen = old.copy(duha = DuhaReminder.HALFWAY, tahajjud = TahajjudReminder.LAST_THIRD)
        assertThat(MindfulJson.decodeFromString(AppSettings.serializer(), MindfulJson.encodeToString(AppSettings.serializer(), chosen))).isEqualTo(chosen)
    }
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `./gradlew testDebugUnitTest --tests 'uz.sakina.prayer.NaflTimesTest'`
Expected: compilation FAILS, unresolved `NaflTimes`.

- [ ] **Step 3: Implement `Nafl.kt` and add the two `AppSettings` fields**

`duha` returns null for OFF or a result at or after that day's Dhuhr; HALFWAY is sunrise plus half of sunrise→Dhuhr. `tahajjud` returns null for OFF or a result at or before `previous`'s Isha; LAST_THIRD is `previous` Maghrib plus two thirds of the time from it to `day`'s Fajr. No Android imports.

- [ ] **Step 4: Run it to verify it passes**

Run: the command from Step 2. Expected: PASS, 6 tests.

- [ ] **Step 5: Commit** the three files, `feat: Duha and Tahajjud reminder times`.

---

### Task 2: Planning and notifying

**Files:**
- Modify: `…/notify/NotificationPlanner.kt`, `…/notify/Receivers.kt`, `…/notify/Channels.kt`
- Modify: `app/src/main/res/values/strings.xml`, `values-uz/strings.xml`, `values-ru/strings.xml`, generated `values-uz-rXN/`
- Test: `…test/notify/NotificationPlannerTest.kt`, `AlarmSchedulerTest.kt`, `ChannelsTest.kt`, new `NaflNotificationTest.kt`

**Interfaces:**
- Consumes: Task 1.
- Produces:
  - `AlarmEvent.NaflAlarm(at: Instant, nafl: Nafl, day: LocalDate)`, `requestCode = "n:$day:$nafl".hashCode()`
  - `AlarmReceiver.ACTION_NAFL = "uz.sakina.NAFL"`, `AlarmReceiver.EXTRA_NAFL = "nafl"` (the enum name)
  - `Channels.NAFL = "nafl_v1"`
  - `internal fun naflNotification(context: Context, nafl: Nafl, color: Int, tap: PendingIntent): Notification` in `Receivers.kt`
  - strings `nafl_title`, `nafl_duha`, `nafl_tahajjud`

Strings:

| key | en | uz | ru |
|---|---|---|---|
| `nafl_title` | Duha and Tahajjud | Zuho va Tahajjud | Духа и тахаджуд |
| `nafl_duha` | Duha | Zuho | Духа |
| `nafl_tahajjud` | Tahajjud | Tahajjud | Тахаджуд |
| `notif_nafl_duha` | It is time for the Duha prayer. | Zuho namozi vaqti boʻldi. | Время намаза духа. |
| `notif_nafl_tahajjud` | It is time for the Tahajjud prayer. | Tahajjud namozi vaqti boʻldi. | Время намаза тахаджуд. |

- [ ] **Step 1: Write the failing tests**

Add to `NotificationPlannerTest`:

```kotlin
private val naflOn = base.copy(duha = DuhaReminder.AFTER_SUNRISE_45, tahajjud = TahajjudReminder.LAST_THIRD)
private fun nafl(settings: AppSettings) = plan(settings).filterIsInstance<AlarmEvent.NaflAlarm>()

@Test fun naflRemindersInTheNext48Hours() {
    assertThat(nafl(base)).isEmpty()
    val events = nafl(naflOn)
    val days = arrayOf(LocalDate.of(2026, 10, 13), LocalDate.of(2026, 10, 14))
    assertThat(events.filter { it.nafl == Nafl.DUHA }.map { it.day }).containsExactly(*days)
    assertThat(events.filter { it.nafl == Nafl.TAHAJJUD }.map { it.day }).containsExactly(*days)
    assertThat(events.all { it.at > now && it.at <= now.plus(Duration.ofHours(48)) }).isTrue()
    val all = plan(naflOn)
    assertThat(all.map { it.requestCode }.toSet()).hasSize(all.size)
    assertThat(all.filterIsInstance<AlarmEvent.PrayerAlarm>()).isEqualTo(plan().filterIsInstance<AlarmEvent.PrayerAlarm>())
}

@Test fun naflNeedsALocationAndIgnoresTheTaskToggle() {
    assertThat(nafl(AppSettings(timezone = zone.id, duha = DuhaReminder.HALFWAY, tahajjud = TahajjudReminder.LAST_THIRD))).isEmpty()
    assertThat(nafl(naflOn.copy(taskRemindersEnabled = false))).isEqualTo(nafl(naflOn))
}

@Test fun aLastThirdBeforeMidnightIsPlanned() {
    // Tashkent's coordinates read on a UTC clock: Fajr just after midnight, so the last third starts the evening before.
    val events = nafl(base.copy(timezone = "UTC", tahajjud = TahajjudReminder.LAST_THIRD))
    assertThat(events).isNotEmpty()
    assertThat(events.all { it.at.atZone(ZoneId.of("UTC")).toLocalDate() == it.day.minusDays(1) }).isTrue()
}

@Test fun farNorthNeverPutsDuhaAtDhuhr() {
    for (date in listOf("2026-06-21", "2026-12-21")) {
        val north = AppSettings(latitude = 69.65, longitude = 18.96, timezone = "Europe/Oslo", duha = DuhaReminder.AFTER_SUNRISE_60, tahajjud = TahajjudReminder.BEFORE_FAJR_90)
        val state = DayState.from(north, Instant.parse("${date}T00:00:00Z"))
        NotificationPlanner.plan(state, emptyList(), emptyList()).filterIsInstance<AlarmEvent.NaflAlarm>()
            .filter { it.nafl == Nafl.DUHA }
            .forEach { assertThat(it.at).isLessThan(state.schedule(it.day)!!.timeOf(Prayer.DHUHR)) }
    }
}
```

If `aLastThirdBeforeMidnightIsPlanned` fails only because the computed time lands after midnight UTC, check the times and move the timezone further west (`Etc/GMT+2`), keeping the assertion.

Add to `AlarmSchedulerTest`:

```kotlin
private fun naflTimes() = alarms.scheduledAlarms
    .filter { shadowOf(it.operation).savedIntent.action == AlarmReceiver.ACTION_NAFL }
    .map { it.triggerAtTime }.sorted()

@Test fun naflAlarmsFollowTheChoice() = runBlocking {
    env.settings.update { it.copy(tahajjud = TahajjudReminder.BEFORE_FAJR_30) }
    scheduler.reschedule()
    val half = naflTimes()
    env.settings.update { it.copy(tahajjud = TahajjudReminder.BEFORE_FAJR_90) }
    scheduler.reschedule()
    assertThat(half).isNotEmpty()
    assertThat(naflTimes()).isEqualTo(half.map { it - 3_600_000 })
    env.settings.update { it.copy(tahajjud = TahajjudReminder.OFF) }
    scheduler.reschedule()
    assertThat(naflTimes()).isEmpty()
}
```

`TestEnv`'s settings must have a location for this; if they have none, set Tashkent's coordinates in the first `update`.

Add to `ChannelsTest`:

```kotlin
@Test fun naflUsesThePhonesSoundOnItsOwnChannel() {
    Channels.create(context)
    val channel = context.getSystemService(android.app.NotificationManager::class.java).getNotificationChannel(Channels.NAFL)
    assertThat(channel.sound).isEqualTo(Settings.System.DEFAULT_NOTIFICATION_URI)
    assertThat(AdhanSound.entries.map { Channels.prayer(it) }).doesNotContain(Channels.NAFL)
}
```

New `NaflNotificationTest` (Robolectric):

```kotlin
private val tap = PendingIntent.getActivity(context, 0, Intent(), PendingIntent.FLAG_IMMUTABLE)

@Test fun saysWhichPrayerAndHasNoButtons() {
    val n = naflNotification(context, Nafl.DUHA, 0, tap)
    assertThat(n.extras.getCharSequence(Notification.EXTRA_TITLE).toString()).isEqualTo("Duha")
    assertThat(n.extras.getCharSequence(Notification.EXTRA_TEXT).toString()).isEqualTo("It is time for the Duha prayer.")
    assertThat(n.channelId).isEqualTo(Channels.NAFL)
    assertThat(n.contentIntent).isEqualTo(tap)
    assertThat(n.actions).isNull()
    assertThat(naflNotification(context, Nafl.TAHAJJUD, 0, tap).extras.getCharSequence(Notification.EXTRA_TITLE).toString()).isEqualTo("Tahajjud")
}

@Test fun theAlarmCarriesWhichPrayerItIs() {
    val event = AlarmEvent.NaflAlarm(Instant.EPOCH, Nafl.TAHAJJUD, LocalDate.of(2026, 10, 13))
    val intent = AlarmReceiver.intentFor(context, event)
    assertThat(intent.action).isEqualTo(AlarmReceiver.ACTION_NAFL)
    assertThat(intent.getStringExtra(AlarmReceiver.EXTRA_NAFL)).isEqualTo("TAHAJJUD")
}
```

- [ ] **Step 2: Run them to verify they fail**

Run: `./gradlew testDebugUnitTest --tests 'uz.sakina.notify.*'`
Expected: compilation FAILS, unresolved `NaflAlarm`.

- [ ] **Step 3: Implement**

Planner: plan Tahajjud for days today..today+3 (the fourth day's last third can start inside the window) and Duha for today..today+2, keeping `at > now && at <= until`; `previous` is `state.schedule(day.minusDays(1))`. Receiver: handle `ACTION_NAFL` by posting `naflNotification` (small icon `ic_stat_moon`, `settings.notificationColor()`, high priority, reminder category, auto-cancel, tap `openApp`) with the request code as id. Channel: `Channels.NAFL`, name `nafl_title`, high importance, `DEFAULT_NOTIFICATION_URI` with `prayerAudio`, vibration. Add the strings and run `tools/uz_new_alphabet.py`.

- [ ] **Step 4: Run tests**

Run: `./gradlew testDebugUnitTest --tests 'uz.sakina.notify.*' --tests 'uz.sakina.ui.RussianLanguageTest' --tests 'uz.sakina.ui.UzbekAlphabetsTest'`
Expected: PASS.

- [ ] **Step 5: Commit** the changed files by name, `feat: schedule and post Duha and Tahajjud reminders`.

---

### Task 3: Screen and Settings row

**Files:**
- Create: `…/ui/settings/NaflRemindersScreen.kt`
- Modify: `…/ui/settings/PrayerRemindersScreen.kt` (make `Radio` `internal`), `…/ui/settings/SettingsScreen.kt`, `…/ui/nav/Routes.kt`, `…/ui/MindfulAppRoot.kt`
- Modify: the three `strings.xml`, generated `values-uz-rXN/`, `docs/DECISIONS.md`
- Test: new `…test/ui/settings/NaflRemindersScreenTest.kt`; modify `…test/ui/ScreensScreenshotTest.kt`

**Interfaces:**
- Consumes: Task 1 types, `SettingsViewModel.launchUpdate`, strings from Task 2.
- Produces:
  - `NaflRemindersScreen(onBack: () -> Unit, vm: SettingsViewModel = hiltViewModel())`
  - `NaflRemindersContent(duha: DuhaReminder, tahajjud: TahajjudReminder, onBack: () -> Unit, onDuha: (DuhaReminder) -> Unit, onTahajjud: (TahajjudReminder) -> Unit)`
  - `@Serializable data object NaflRemindersRoute`
  - `SettingsCallbacks.openNafl: () -> Unit = {}` and an `onOpenNafl` parameter on `SettingsScreen` beside `onOpenReminders`

Strings:

| key | en | uz | ru |
|---|---|---|---|
| `nafl_after_sunrise` | %1$d min after sunrise | Quyosh chiqqanidan %1$d daqiqa keyin | Через %1$d мин после восхода |
| `nafl_halfway` | Halfway to Dhuhr | Quyosh chiqishi va Peshin oʻrtasida | Посередине между восходом и намазом Зухр |
| `nafl_before_fajr` | %1$d min before Fajr | Bomdoddan %1$d daqiqa oldin | За %1$d мин до намаза Фаджр |
| `nafl_last_third` | Last third of the night | Tunning oxirgi uchdan biri | Последняя треть ночи |
| `nafl_footnote` | Uses your phone’s notification sound. Silent mode and Do Not Disturb apply. | Telefoningizning bildirishnoma ovozida chalinadi. Ovozsiz va “Bezovta qilinmasin” rejimlari amal qiladi. | Используется звук уведомлений телефона. Беззвучный режим и «Не беспокоить» действуют. |

- [ ] **Step 1: Write the failing test** (Compose rule, content wrapped in `MindfulTheme` as in `ScreenshotTestBase`)

```kotlin
@Test fun pickingAChoiceReportsIt() {
    var picked: TahajjudReminder? = null
    var duhaPicked: DuhaReminder? = null
    compose.setContent {
        MindfulTheme(ThemeCatalog.colors(ThemeCatalog.Ink, dark = false)) {
            NaflRemindersContent(DuhaReminder.OFF, TahajjudReminder.OFF, {}, { duhaPicked = it }, { picked = it })
        }
    }
    compose.onNodeWithText("Tahajjud").performClick()
    compose.onNodeWithText("Last third of the night").performClick()
    assertThat(picked).isEqualTo(TahajjudReminder.LAST_THIRD)
    assertThat(duhaPicked).isNull()
}

@Test fun eachRowShowsItsChoice() {
    compose.setContent {
        MindfulTheme(ThemeCatalog.colors(ThemeCatalog.Ink, dark = false)) {
            NaflRemindersContent(DuhaReminder.AFTER_SUNRISE_20, TahajjudReminder.BEFORE_FAJR_90, {}, {}, {})
        }
    }
    compose.onNodeWithText("20 min after sunrise").assertExists()
    compose.onNodeWithText("90 min before Fajr").assertExists()
}
```

Add to `ScreensScreenshotTest`:

```kotlin
@Test fun naflReminders() = snap("nafl-reminders") {
    NaflRemindersContent(DuhaReminder.HALFWAY, TahajjudReminder.OFF, {}, {}, {})
}
```

- [ ] **Step 2: Run to verify it fails**

Run: `./gradlew testDebugUnitTest --tests 'uz.sakina.ui.settings.NaflRemindersScreenTest'`
Expected: compilation FAILS, unresolved `NaflRemindersContent`.

- [ ] **Step 3: Implement**

Screen: `ScreenHeader(nafl_title)`, one `SettingsSection` with a Duha row (`Cupertino.Sunrise`) and a Tahajjud row (`Cupertino.MoonStars`), each showing its choice (`reminders_off` for OFF), then `nafl_footnote`. Rows look like `PrayerRow`; the sheet is a `ModalBottomSheet` styled like `ReminderSheet`: title `reminders_sheet_title`, a bordered radio list of the enum's entries in declared order, and the Done button.

Settings: row between "Prayer reminders" and "Task reminders", label `nafl_title`, icon `Cupertino.MoonStars`, value `reminders_off` when both are Off, otherwise `1/2` or `2/2`. Wire the route in `MindfulAppRoot` next to `PrayerRemindersRoute`.

Add the strings and run `tools/uz_new_alphabet.py`. In `docs/DECISIONS.md`, append a section `## Duha and Tahajjud reminders (28 Nov)` with the next free number, recording: the two choice lists, off by default, own screen, phone's notification sound, skipped at Dhuhr / Isha, not tracked and not part of `Prayer`.

- [ ] **Step 4: Run tests and record screenshots**

Run: `./gradlew testDebugUnitTest --tests 'uz.sakina.ui.settings.*'`
Expected: PASS.

Run: `./gradlew recordRoborazziDebug --tests 'uz.sakina.ui.ScreensScreenshotTest.settings' --tests 'uz.sakina.ui.ScreensScreenshotTest.naflReminders' --tests 'uz.sakina.ui.RussianScreensTest*'`
Open the new PNGs in `app/screenshots/` (use the Russian class name from `RussianScreenshotTests.kt`). Expected: the new row sits between the other two, and no label is cut off. Keep only screenshot changes that belong to this work.

- [ ] **Step 5: Commit** the changed files by name, `feat: Duha and Tahajjud reminder screen`.

---

### Task 4: Whole-app check

- [ ] **Step 1:** Run `./gradlew testDebugUnitTest --rerun`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 2:** Run `./gradlew lintDebug`. Expected: no errors.
- [ ] **Step 3:** Run `./gradlew assembleRelease`, start AVD `Medium_Phone_API_37.0`, `adb install -r app/build/outputs/apk/release/app-release.apk`.
- [ ] **Step 4:** In the app, open Settings › Duha and Tahajjud and turn both on. Check `adb shell dumpsys alarm | grep -A2 uz.sakina.NAFL`. Expected: upcoming alarms at the chosen times.
- [ ] **Step 5:** If the emulator allows `adb root`, move its clock to just before one reminder and confirm the notification's title, text and tap. Restore automatic time and turn both reminders Off. If the clock can't be moved, report that the notification wasn't seen on a device.
