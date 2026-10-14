# Mindful QA — Test Plan

Date: 2026-10-14. Build under test: `main` @ ee82213, release (R8) APK, installed with `adb install -r` over the existing release-signed app (data preserved).

## Application summary
Offline-only Android planner (Kotlin, Compose, Room, Hilt). Tabs: Today, Habits, Stats, Books, More (Qazo tracker, Pomodoro, Notes, Settings). No backend, so there is no network, auth or API surface. Data: Room + DataStore, JSON export/import, Auto Backup.

## Environment
- Emulator `Medium_Phone_API_37.0`, Android 17 (API 37), 1080x2400, arm64. Only one device was available: no physical device, no older Android versions, no tablet or small screen.
- Tools: adb, uiautomator dump, screencap, logcat, monkey, Gradle (unit tests, lint).

## Strategy and agent assignments
The brief asked for 8 agents. Every UI agent would drive the same single emulator, so parallel runs would corrupt each other's state. **No subagents were spawned.** The roles were run sequentially by one session:
1. Coordinator/baseline: build, unit tests, lint.
2. UI/UX: tab navigation, font scale 2.0, dark mode, landscape.
3. Functional: quick-add parse and create.
4. Persistence/lifecycle: force-stop and relaunch, rotation.
5. Stability: monkey, logcat.
6. Security/permissions: manifest audit, deep-link fuzzing.
7. Compatibility: font scale, rotation, night mode (API 37 only).
8. Exploratory: malformed deep links and intents, airplane mode.

## Limitations
Coverage is partial. Not covered: full Habits/Books/Stats/Qazo/Pomodoro/Notes editing flows, backup export/import, notification and alarm delivery, widget, Quick Settings tile, Uzbek locale, the nine themes, TalkBack, notification permission denial, upgrade/migration on device (covered only by `MigrationTest` on the JVM).
