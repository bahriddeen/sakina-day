# Mindful Android — Plan 3 of 3: Notifications, backup, release

> Executed inline while the owner was asleep; task-list format (see plan 2 header).

**Spec:** §7 Notifications, §9 Backup, §12 Delivery.

### Task 1: Notification planning (pure, tested)
`notify/NotificationPlanner.kt`: from DayState, activities, overrides and settings, list the alarm events in [now, now+48h]:
prayer events per reminder pref (on time or N min before; Sunrise never), and task-start events when task reminders are on
(skipped and done occurrences excluded). Each event has a stable request code.
Tests: `NotificationPlannerTest` covers lead times, OFF prayers, the task toggle, skipped/done exclusion, the 48 h window and stable request codes.

### Task 2: Scheduler, channels, receivers
`notify/{Channels,AlarmScheduler,AlarmReceiver,ActionReceiver,BootReceiver,RescheduleObserver}.kt`.
Channels per adhan sound plus vibrate plus tasks; `setExactAndAllowWhileIdle`; previously scheduled codes are cancelled on every
reschedule; a daily maintenance alarm; reschedule on boot, time or zone change, package update, and any settings or data change.
Notification actions: ✓ Prayed writes prayer_log; ✓ Done writes DONE; Snooze re-posts after 10 min.
Adhan audio: the original WAVs (2 × 5.7 MB, each stored twice) are re-encoded to AAC `.m4a` with macOS `afconvert`.

### Task 3: Auto Backup
`res/xml/{backup_rules,data_extraction_rules}.xml` cover the database and the DataStore, excluding the undo snapshot;
`MindfulBackupAgent` records the last backup time for the Settings card.

### Task 4: Release build and device check
Release keystore outside the repo (`~/.android/mindful-release.jks`, credentials in `~/.gradle/gradle.properties`);
`assembleRelease` with R8; run it on an emulator, take screenshots, and exercise a notification and a reboot reschedule.
