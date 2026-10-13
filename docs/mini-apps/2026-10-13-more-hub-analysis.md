# More hub, Qazo Namozlarim and Pomodoro: analysis and design

Date: 2026-10-13. Branch: `more-hub`.

The method was static analysis only, using `aapt2` (manifest, resources), `dexdump` (Dalvik bytecode) and the Flutter
asset files. REA's decompiler (JADX) and apktool are not configured on this Mac, so the Android SDK's own tools were used
instead. Neither APK was run on the emulator:
- **Qazo:** the file is incomplete (see below) and ships a Play licence check.
- **Pomodoro:** it sends Firebase analytics and ad-ID data on launch, and static analysis already answered every question.

---

## 1. APK analysis

### 1.1 Qazo namozlarim — `uz.hilolnashr.qazo.namoz` 1.0.13 (code 13)

| Item | Finding | How it was confirmed |
|---|---|---|
| Framework | Flutter (Dart) app with native Kotlin home-screen widgets (Glance) | `assets/flutter_assets`, `GeneratedPluginRegistrant`, `PrayerWidget1x4Provider` / `PrayerWidget4x2Provider` classes |
| **Limitation** | The file is only the **base split** of a split APK. `lib/<abi>/libapp.so`, the compiled Dart code that holds all the app's logic, is in a config split that wasn't provided. **The calculation code itself could not be read.** | No `lib/` entries in the APK; `res/xml/splits0.xml` present |
| Languages | ar, en, kg, kz, ru, tj, uz | `assets/translations/*.json` |
| SDK | min 24, target 36 | aapt2 badging |
| Permissions | INTERNET, POST_NOTIFICATIONS, RECEIVE_BOOT_COMPLETED, VIBRATE, WAKE_LOCK, FOREGROUND_SERVICE | manifest |
| Plugins | flutter_local_notifications (scheduled + boot receivers), home_widget, url_launcher (WebView), WorkManager, Room (from Glance/WorkManager), **pairip licence check** (blocks sideloaded copies) | manifest components, dex classes |
| Account | Email sign-up/sign-in, "Sign in with Hilol Imzo", cloud sync, a migration that asks users to sign in again | translation strings |
| Widgets | 1×4 widget: a count per prayer (`count_fajr` … `count_witr`), shortened as k/M. 4×2 widget: adds `daily_target`, `total_remaining`, "Remaining prayers" and "Daily count" | const-strings in the widget providers |

**Screens and features**, all confirmed from the full English and Uzbek UI text:

| Area | What the app has |
|---|---|
| Onboarding / profile | Full name; date of birth; gender; **age of puberty (must be 7–18)**; **age prayer became regular (must not be before puberty)**; **daily goal (1–50 qada prayers a day)** |
| Counters | Fajr, Dhuhr, Asr, Maghrib, Isha and **Witr** (six counters). "Add missed prayer", "Prayer marked as completed", "Enter count" (set a counter directly) |
| Summary | "Prayers remaining" (total), daily goal, **estimated completion date** |
| Women's health | Average hayz days, with the note *"Hayz days must be between 3 and 10: fewer than 3 days is istihada, more than 10 days is also istihada"*. Irregular hayz periods (start date + start prayer + end prayer). Children with nifas day count, start and end prayer, with the note *"Nifas lasts at most 40 days… beyond 40 days is istihada"*. Inputs beyond the limits are clamped and a message is shown. |
| Prayed periods | Date ranges when prayers *were* performed, so they're subtracted |
| Recalculate | When the profile changes: **Don't recalculate / Full recalculation / Recalculate, keep progress** |
| Motivation | Messages for completed, almost done, good progress, and keep going |
| Reminders | Several daily reminders at chosen times |
| Settings | Language, theme (light / dark / system), delete account |

**What can't be confirmed (inferred only, because the Dart code is missing):**
- the exact formula that turns the profile into counts;
- whether hayz is subtracted per calendar month or per lunar month, and whether pregnancy is taken into account;
- how "start prayer / end prayer" on a hayz or nifas period affects the partial days.

Our formula below is an **independent design** that follows the limits the reference app states.

**Weaknesses noticed:**
- It requires an account and network for sync, while the core feature is offline.
- Puberty can be as early as 7, below every madhhab's minimum.
- Data is lost if the app is uninstalled without an account.
- The licence check prevents installing a copy outside Google Play.

### 1.2 Pomodoro — `com.pomodrone.app` 1.46.5 (code 14605)

| Item | Finding | How it was confirmed |
|---|---|---|
| Framework | Native Kotlin. Views + data binding, Room (`PomodoroDb`), Firebase (Analytics, Crashlytics, Remote Config, Sessions), Play Install Referrer, **ad ID** | dex class list, manifest |
| SDK | min 27, target 36 | badging |
| Permissions | POST_NOTIFICATIONS, VIBRATE, **USE_EXACT_ALARM** (+SCHEDULE_EXACT_ALARM ≤ API 32), POST_PROMOTED_NOTIFICATIONS, RECEIVE_BOOT_COMPLETED, WAKE_LOCK, INTERNET, AD_ID | badging |
| Screens | ClockActivity (the timer), OnBoardingActivity (6 pages explaining the technique), SettingsActivity, SoundSettingsActivity | manifest |
| **Defaults** | Focus 25 min (1500 s), short break 5 min (300 s), long break 15 min (900 s), **4 pomodoros until a long break**, **daily goal 8**, auto-start off | `Settings$Companion.default()` constants |
| Settings | Durations, pomodoros until long break, daily goal, auto-start breaks, auto-start pomodoros, keep phone awake, show notification, colour theme, alarm sound | `Settings` entity fields + strings |
| Timer core | Pure state machine `decide(state, event, settings, now, today)` with states Idle, Running(endsAt), Paused, Done and events Start(mode, autoStarted), StartNext, Pause, Resume, Cancel. Pausing after the deadline counts as finishing. Refusals: e.g. `NOT_RUNNING` | `timer/core/DecideKt` bytecode |
| Persistence | `Session` rows: mode, startedAt, plannedMs, pausedAt, pausedForMs, finishedAt, canceledAt, autoStarted, dayKey, goalId. Daily `Goal` rows (target and cycle length frozen when closed). `DayStat`: focusMs, pomodoros, breaks, canceled per day | entity fields |
| Background | **No foreground service.** At the deadline, `setAlarmClock` fires a `DeadlineReceiver`; if exact alarms are off it falls back to `setAndAllowWhileIdle` ("Sessions may end a little late"). `BootReceiver` re-arms after BOOT_COMPLETED and MY_PACKAGE_REPLACED | `AlarmDeadline` and receiver bytecode |
| Notification | Ongoing notification with a **chronometer countdown** (`setUsesChronometer` + `setChronometerCountDown`), promoted "Live Update" on Android 16; actions Pause, Resume, Cancel, Start next, Dismiss; a separate high-priority channel "Session finished" | `NotificationProjector`, `ActionReceiver` |
| Sound | Very detailed "What you'll hear" engine covering ring modes, Do Not Disturb, earbuds, volume 0 and channel blocked; 3 bundled sounds × gentle/normal/strong | strings, `alert/*` packages |
| Extras | 15 motivational quotes, colour themes, rating prompt, "update available" | `ContantsKt` |
| Not present | Task list, history screen (only per-day stats), statistics charts | — |

**Weaknesses noticed:**
- It needs a network connection the first time it starts ("connecting to the remote server").
- It tracks you through the ad ID and analytics.
- It has no task labels and no visible history.

---

## 2. Feature comparison

**E** = Essential (built now), **U** = Useful (built now if cheap), **O** = Optional (left out, with the reason).

### Qazo

| Feature | Reference | Ours | Class |
|---|---|---|---|
| Six counters (5 prayers + Witr) | ✓ | ✓ (Witr can be switched off) | E |
| Mark one made up / add missed / set count | ✓ | ✓, plus undo of the last entry | E |
| Total remaining, daily goal (1–50), estimated finish date | ✓ | ✓ | E |
| Estimate from birth date, puberty age and start age | ✓ (formula unknown) | ✓, **our own formula, shown line by line** | E |
| Prayed periods subtracted | ✓ | ✓ | E |
| Women: average hayz days (3–10), nifas per child (≤ 40) | ✓ | ✓, with the same limits clamped and explained | E |
| Irregular hayz periods | ✓ | ✓ as dated periods | U |
| Recalculate: none / keep progress / full | ✓ | ✓ | E |
| Daily / weekly / monthly progress, history | partial (daily count only) | ✓ today ring, 7-day bars, month total, history | E (requested) |
| Reminders, several times a day | ✓ | ✓, and they stay quiet once today's goal is met | E |
| Local persistence and backup | cloud account | Room + JSON export/import + Google Auto Backup | E |
| Account, cloud sync, Hilol Imzo | ✓ | ✗: the app is offline and personal | O |
| 7 languages, dark theme | ✓ | English + Uzbek, light only (the app's existing choices) | O |
| Home-screen widget | ✓ | ✗ for now (our Habits widget exists; a Qazo widget can follow) | O |

### Pomodoro

| Feature | Reference | Ours | Class |
|---|---|---|---|
| Focus / short / long break, configurable lengths | ✓ 25/5/15 | ✓ same defaults | E |
| Long break after N focus sessions | ✓ 4 | ✓ 4 | E |
| Start, pause, resume, reset | ✓ | ✓ | E |
| Skip to the next phase | ✗ ("Start next" only after the end) | ✓ | E (requested) |
| Auto-start breaks / focus | ✓ | ✓ | E |
| Exact alarm at the deadline, timer from timestamps | ✓ | ✓ (`setAlarmClock`, elapsed time from saved instants) | E |
| Ongoing countdown notification with actions | ✓ | ✓ Pause, Resume, Skip, Reset | E |
| Re-arm after reboot or update; survives the process being killed | ✓ | ✓ | E |
| Daily goal and focus statistics | ✓ (per-day counters) | ✓ today ring, 7-day bars, history list | E |
| Optional task label per session | ✗ | ✓ free text + recent labels | U |
| Sound / vibration choice | very detailed | ✓ sound on/off, vibrate on/off; system channel settings for the rest | U |
| Keep screen awake | ✓ | ✓ while the timer screen is open and running | U |
| Colour themes, quotes, onboarding, rating, ads/analytics | ✓ | ✗ | O |
| Detailed "what you'll hear" diagnostics | ✓ | ✗ (one notification channel the user can tune in Android settings) | O |

---

## 3. Religious-rules position (Qazo)

What follows is **verified reference behaviour**: limits the reference app states in its own text, which also match
mainstream Hanafi fiqh (the madhhab followed in Uzbekistan):
- Hayz lasts **3–10 days**. Bleeding outside that range is istihada, and prayer stays obligatory.
- Nifas lasts **at most 40 days**. Beyond that is istihada.
- Prayers missed during hayz and nifas are **not** made up.
- **Witr** is included in Qada (wajib in the Hanafi school).

Our own design, **not a ruling**:
- The estimate:
  ```
  days       = days from (birth + puberty age) to (birth + start age)
  excluded   = prayed periods ∪ nifas periods ∪ irregular-hayz periods (inside the window, counted once)
  hayz days  = round((days − excluded) × average hayz days ÷ 30)          (women only)
  each prayer = days − excluded − hayz days
  ```
- Ages are treated as solar years. Pregnancy months are not handled automatically.

The screen shows every line of this calculation and says it is an estimate to plan with, suggesting the user ask a
scholar they trust about their own case. Every counter can be set by hand. The app accepts a puberty age of 9–18. The
reference app accepted 7, which is below the minimum in every madhhab.

---

## 4. Integration architecture

```
so.mindful.more/            MiniApp registry (Hilt @IntoSet), MoreScreen + MoreViewModel
so.mindful.qazo/            domain (QazoEstimator, QazoMath), data (entities, QazoDao, QazoRepository),
                            ui (QazoScreen, QazoSetupScreen, QazoViewModel…), notify (QazoReminders)
so.mindful.focus/           domain (FocusEngine: pure state machine), data (entities, FocusDao, FocusRepository),
                            platform (FocusController: alarms + notification, FocusReceiver), ui (FocusScreen…)
```

- **Navigation.**
  - The fifth tab becomes **More** (grid icon). Settings moves inside More, and the gear on Today still opens it.
  - Each mini-app implements `MiniApp`:
    - for the card: id, order, title, description, icon, a live status line and progress;
    - `register(NavGraphBuilder, NavController)`, which adds its own routes.
  - MindfulAppRoot loops over the registered set, so adding a mini-app touches neither the bottom bar nor the NavHost.
- **Storage.**
  - Same Room database, version **4**. `MIGRATION_3_4` only creates the new tables, so existing data is untouched.
  - Each module has its own entities, DAO and repository.
- **Backup.**
  - `BackupFile` gains `extras: Map<String, JsonElement>`, written by each module's `MiniAppBackup` (@IntoSet).
  - Importing an older file that has no entry for a module **keeps** that module's current data. *Reset all* clears it.
  - Google Auto Backup already covers the database file.
- **Boot and app update.** `BootReceiver` calls every `MiniAppLifecycle.onBoot()` (@IntoSet), which re-arms the Pomodoro
  deadline and the Qazo reminders.
- **Pomodoro timer.**
  - The state lives in one Room row: mode, status, startedAt, endsAt, remainingMs, round and label.
  - The UI and the notification both derive the remaining time from `endsAt − now`. No interval drives the state.
  - The deadline alarm (`setAlarmClock`) runs the same `FocusEngine.finish` as the UI, and `reconcile(now)` catches up
    after a missed alarm (for example, a force-stop).

---

## 5. Validation (what actually ran)

| Check | Result |
|---|---|
| Unit + Robolectric suite (`./gradlew testDebugUnitTest --rerun`) | 265 tests, 0 failures (before this work: 189) |
| New tests | FocusEngine 17, FocusRepository 5, FocusController 7 (alarms + notifications), QazoEstimator 12, QazoRepository 13, QazoReminders 4, MoreViewModel 3, MiniAppBackup 3, migration v3→v4, 11 screenshot scenes (EN + UZ) |
| Lint (`lintDebug`) | 0 errors; one warning in the new code (KTX `edit {}`), fixed |
| Release build (`assembleRelease`, R8) | builds; installed over the existing demo data on the emulator (Android 16, API 37) |
| DB upgrade on a real install | v3 → v4 with the demo data: app launched, Habits/Stats data intact, no crash |
| More → Settings → back; Today gear → Settings | works |
| Pomodoro in the background | 1-minute break: exact `RTC_WAKEUP` alarm (`exactAllowReason=policy_permission`), silent chronometer notification; at the deadline, with the app in the background: "Break is over · Next: Focus · 25 min", countdown removed |
| Notification buttons | Pause from the shade → "Focus · paused · 24:25 left" with Resume/Reset; deadline alarm cancelled |
| Force stop | Alarm pending 1 → force stop 0 → reopen app 1 (re-armed at the original end time) |
| Qazo by hand | Enter counts → set Fajr to 10 → ✓ → 9 left, today 1/5, finish date correct; Undo restores |
| Qazo estimate on the device | Born 13 Oct 2001, puberty 15, regular at 20 → 1,826 days, 10,956 total (matches an independent date calculation); "Recalculate, keep progress" → Fajr 1,825, the others 1,826 |

**Fixed during validation:**
- The disabled ✓ button was invisible.
- The count dialog didn't select its text.
- The monospace digits looked spaced out.
- The Uzbek mode pills overflowed.
- A focus label leaked onto breaks.
- The timer screen ticked while in the back stack.
- Tests raced the app's own start-up work, so Robolectric now uses a plain Application.

**Not tested:**
- Real-phone Doze over many hours.
- A real reboot of the emulator while a timer runs (covered by a unit test, and by the force-stop check, which clears alarms the same way).
- Qazo reminders firing on the device (covered by unit tests).

## 6. Files

**New**
- `more/`: MiniApp, MoreModule, MoreScreen
- `qazo/`: QazoEstimator, QazoModule; data: QazoStore, QazoRepository; notify: QazoReminders; ui: QazoViewModels, QazoScreen, QazoProfileScreen, QazoSettingsScreen
- `focus/`: FocusEngine, FocusModule; data: FocusStore, FocusRepository; platform: FocusController, FocusReceiver; ui: FocusViewModel, FocusScreen, FocusSettingsScreen
- `ui/components/`: Controls (CircleIconButton, Stepper), ProgressRing (moved from Habits)

**Changed**
- MindfulAppRoot: More tab, mini-app routes, open from a notification
- MainActivity (`EXTRA_OPEN`), MindfulApp and BootReceiver (mini-app restore)
- BackupManager (`extras`), MindfulDatabase v4 + `MIGRATION_3_4`, DataModule
- SettingsScreen (back arrow), Routes (MoreRoute)
- Type (`Figures`), Components (centred buttons), SettingsRows (neutral switch-off colours)
- strings (EN + UZ), manifest (2 receivers)
- Test env: robolectric.properties uses a plain Application

**Build and test**
```
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew testDebugUnitTest lintDebug assembleRelease
./gradlew recordRoborazziDebug --tests 'so.mindful.ui.MiniApps*'   # screenshots → app/screenshots/
```
