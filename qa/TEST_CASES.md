# Mindful QA — Test Cases

Evidence files are in `qa/evidence/`. Every PASS below was executed on the emulator (API 37) unless marked JVM.

| ID | Test | Steps | Expected | Actual | Status |
|---|---|---|---|---|---|
| BUILD-001 | Release build | `./gradlew assembleRelease` | Builds | Success | PASS |
| BUILD-002 | Unit tests (JVM) | `./gradlew testDebugUnitTest` | All pass | 484 run, 0 fail/err/skip | PASS |
| BUILD-003 | Lint | `./gradlew lintDebug` | No errors | 0 errors, 94 warnings, 1 hint (warnings not triaged) | PASS |
| LAUNCH-001 | Cold start after install | Install, launch | Today screen | Today renders (`s0.png`), no crash | PASS |
| NAV-001 | Bottom-bar tabs | Tap Today/Habits/Stats/Books/More | Each opens | Opens; More lists Qazo, Pomodoro, Notes, Settings | PASS |
| FUNC-001 | Quick add parse | Type "QAtest read 20 mins after Isha" | Parsed chips: 20 mins, after Isha | Preview "Wed 14 Oct · 20:27 · 20 min · Educational" (`add2.png`) | PASS |
| FUNC-002 | Quick add save | Tap Log | Activity created | Today updated, activity listed | PASS |
| DATA-001 | Persistence after force-stop | Force-stop, relaunch | Activity still present | "QAtest read" present | PASS |
| UI-001 | Font scale 2.0 | Set font_scale 2.0, visit all tabs | No unreadable or clipped content | Wraps correctly, tab labels tight but legible (`fs_Habits.png`) | PASS |
| UI-002 | Landscape (Notes) | Rotate to landscape | Layout adapts | Folders list renders correctly (`land_notes.png`) | PASS |
| UI-003 | Landscape (Today) | Rotate and open Today | Layout adapts | Test script failed to tap the tab, no screenshot judged | NOT RUN |
| UI-004 | System dark mode | `cmd uimode night yes` | App follows system, if so configured | App stayed light. Possibly governed by in-app theme setting, not verified | NEEDS REVIEW |
| LINK-001 | Deep link `qazo` | `--es so.mindful.OPEN qazo` | Qazo opens | Opens | PASS |
| LINK-002 | Deep link `focus` | as above | Pomodoro opens | Opens | PASS |
| LINK-003 | Deep link `notes/quick` | as above | New note editor | Editor opens | PASS |
| LINK-004 | `notes/share/hello` | as above | Share-to-note screen with text | Shows "Add to Note", text "hello" | PASS |
| LINK-005 | Unknown id `bogus/zzz` | as above | Falls back safely | Opens Today | PASS |
| LINK-006 | Missing note id `notes/note/999999` | as above | No crash | Opens Notes folders | PASS |
| LINK-007 | Empty path | `--es so.mindful.OPEN ""` | Today | adb dropped the empty argument and the app did not launch. Test-harness artifact | BLOCKED |
| LINK-008 | Wrong extra type | `--ei so.mindful.OPEN 5` | No crash | App stayed up, no FATAL in logcat | PASS |
| OFF-001 | Airplane mode launch | Enable airplane mode, cold start | Works (offline app) | Works | PASS |
| CRASH-001 | Monkey | `monkey -s 42 --throttle 150 1500` events | No crash/ANR | Completed all 1500 events, no FATAL/ANR in logcat | PASS |
| SEC-001 | Manifest audit | Read `AndroidManifest.xml` | Minimal exports | Exported: launcher activity, Boot receiver, QS tile (permission-guarded), widget receiver. Internal receivers are `exported=false`. `allowBackup=true` is deliberate (Auto Backup) | PASS (static review, not runtime) |
| MIG-001 | DB migrations | `MigrationTest` | Pass | Included in the 484 JVM tests. Not exercised on device | PASS (JVM) |

Not run: habit create/edit/stop, check-off, slip (QUIT habits), Books, Stats correctness, Qazo edits, Pomodoro start/pause, Notes editing, backup export/import, notifications, widget, Uzbek locale, other themes, TalkBack, permission denial, process-death restore.
