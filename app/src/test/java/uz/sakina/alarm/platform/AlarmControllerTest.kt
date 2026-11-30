package uz.sakina.alarm.platform

import android.app.AlarmManager
import android.app.Application
import android.content.Intent
import android.os.UserManager
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.nio.file.Files
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import uz.sakina.MainActivity
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.AlarmAnchor
import uz.sakina.alarm.AlarmTask
import uz.sakina.alarm.AlarmTime
import uz.sakina.alarm.RingEngine
import uz.sakina.alarm.RingPhase
import uz.sakina.alarm.RingSession
import uz.sakina.alarm.RingTimes
import uz.sakina.prayer.Prayer
import uz.sakina.testing.TestEnv
import uz.sakina.ui.state.DayState

/** It is Tuesday 13 October 2026, 23:11 in Tashkent. */
@RunWith(AndroidJUnit4::class)
class AlarmControllerTest {
    private val env = TestEnv()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val manager = shadowOf(app.getSystemService(AlarmManager::class.java))
    private val dir: File = Files.createTempDirectory("ring").toFile()

    private class MovableClock(var now: Instant, private val zone: ZoneId) : Clock() {
        override fun getZone() = zone
        override fun withZone(zone: ZoneId?) = this
        override fun instant() = now
    }
    private val clock = MovableClock(env.now, env.zone)

    private class FakePlatform : RingPlatform {
        var starts = 0
        var refuse = false
        val missed = mutableListOf<Alarm>()
        var quiet: List<RingSession> = emptyList()
        override fun channels(language: String) {}
        override fun startRinging(): Boolean { starts++; return !refuse }
        override suspend fun showQuiet(data: RingData) { quiet = data.state.sessions.filter { it.phase != RingPhase.RINGING } }
        override fun showMissed(alarm: Alarm, at: Instant, language: String) { missed += alarm }
    }
    private val platform = FakePlatform()
    private var file = RingFile(File(dir, "ring.json"))
    private var controller = newController()

    private fun newController() = AlarmController(app, file, { env.alarms }, { env.settings }, clock, platform)

    /** The process died and came back: a new file object and a new controller over the same storage. */
    private fun restartProcess() {
        file = RingFile(File(dir, "ring.json"))
        controller = newController()
    }

    private fun reboot() {
        Settings.Global.putInt(app.contentResolver, Settings.Global.BOOT_COUNT, Settings.Global.getInt(app.contentResolver, Settings.Global.BOOT_COUNT, 0) + 1)
        manager.scheduledAlarms.toList().forEach { it.operation?.let { pi -> app.getSystemService(AlarmManager::class.java).cancel(pi) } }
        restartProcess()
    }

    private fun lockUser(locked: Boolean) = shadowOf(app.getSystemService(UserManager::class.java)).setUserUnlocked(!locked)

    @After fun tearDown() {
        env.close()
        dir.deleteRecursively()
    }

    private fun test(block: suspend () -> Unit): Unit = runBlocking { block() }
    private fun at(text: String): Instant = LocalDateTime.parse(text).atZone(env.zone).toInstant()
    private val daily = (1..7).toSet()
    private val five = Alarm(time = AlarmTime.Fixed(300), days = daily, since = env.now)
    private val hard = five.copy(hard = true, tasks = listOf(AlarmTask.Shake(), AlarmTask.Steps()))
    private val fajr = Alarm(time = AlarmTime.AtPrayer(AlarmAnchor.FAJR, -20), days = daily, since = env.now)

    private fun save(a: Alarm): Long = runBlocking { env.alarms.save(a)!!.also { controller.sync() } }
    private fun rings(): List<Long> = manager.scheduledAlarms
        .filter { shadowOf(it.operation).savedIntent.action == AlarmController.ACTION_FIRE }.map { it.triggerAtTime }
    private fun wakes(): List<Long> = manager.scheduledAlarms
        .filter { shadowOf(it.operation).savedIntent.action == AlarmController.ACTION_WAKE }.map { it.triggerAtTime }
    private fun ringAt(text: String) = runBlocking { clock.now = at(text); controller.fire() }
    /** The service was running until now, and said so. */
    private fun ranUntil(text: String) = runBlocking { clock.now = at(text); file.update { it.copy(state = RingEngine.alive(it.state, clock.now)) }; Unit }
    private val sessions get() = file.data.value.state.sessions

    // --- Arming -----------------------------------------------------------------------------------------------

    @Test fun savingArmsTheAlarmClockForItsNextRing() {
        save(five)
        val alarm = manager.scheduledAlarms.single { shadowOf(it.operation).savedIntent.action == AlarmController.ACTION_FIRE }
        assertThat(alarm.triggerAtTime).isEqualTo(at("2026-10-14T05:00").toEpochMilli())
        // An alarm clock, not a plain exact alarm: Doze can't hold it, and the status bar shows it.
        assertThat(alarm.alarmClockInfo).isNotNull()
        assertThat(alarm.alarmClockInfo!!.triggerTime).isEqualTo(alarm.triggerAtTime)
    }

    @Test fun tappingTheNextAlarmInTheShadeOpensTheAlarms() {
        save(five)
        val show = manager.scheduledAlarms.first { it.alarmClockInfo != null }.alarmClockInfo!!.showIntent
        val intent: Intent = shadowOf(show).savedIntent
        assertThat(intent.component!!.className).isEqualTo(MainActivity::class.java.name)
        assertThat(intent.getStringExtra(MainActivity.EXTRA_OPEN)).isEqualTo("alarm")
    }

    @Test fun everyAlarmIsArmedOnItsOwn() {
        save(five)
        save(five.copy(time = AlarmTime.Fixed(420)))
        assertThat(rings()).containsExactly(at("2026-10-14T05:00").toEpochMilli(), at("2026-10-14T07:00").toEpochMilli())
    }

    @Test fun switchingOffAndDeletingCancel() = test {
        val a = save(five)
        val b = save(five.copy(time = AlarmTime.Fixed(420)))
        env.alarms.setEnabled(a, false, env.now)
        controller.sync()
        assertThat(rings()).containsExactly(at("2026-10-14T07:00").toEpochMilli())
        env.alarms.delete(b)
        controller.sync()
        assertThat(rings()).isEmpty()
        assertThat(file.data.value.alarms).isEmpty()
    }

    @Test fun aPrayerAlarmFollowsTheSavedCityAndItsSettings() = test {
        save(fajr)
        fun expected() = runBlocking { DayState.from(env.settings.current(), env.now).schedule(java.time.LocalDate.parse("2026-10-14"))!!.timeOf(Prayer.FAJR).truncatedTo(java.time.temporal.ChronoUnit.SECONDS).minus(Duration.ofMinutes(20)) }
        val tashkent = expected()
        assertThat(rings()).containsExactly(tashkent.toEpochMilli())
        env.settings.update { it.copy(latitude = 40.78, longitude = 72.34) } // Andijan
        controller.sync()
        assertThat(expected()).isNotEqualTo(tashkent)
        assertThat(rings()).containsExactly(expected().toEpochMilli())
    }

    @Test fun theCopyHoldsTwoWeeksAndEverythingItNeedsToRing() = test {
        val soap = env.alarms.addCode("Soap", "4780000000014")!!
        env.alarms.addCode("Unused", "1")
        val id = save(five.copy(hard = true, tasks = listOf(AlarmTask.Code(listOf(soap)))))
        val copy = file.data.value.alarms.single()
        assertThat(copy.alarm.id).isEqualTo(id)
        assertThat(copy.codes).isEqualTo(mapOf(soap to "4780000000014"))
        assertThat(file.data.value.codeNames.getValue(soap)).isEqualTo("Soap")
        assertThat(copy.upcoming).hasSize(14)
    }

    @Test fun aDamagedCopyIsRebuilt() = test {
        save(five)
        File(dir, "ring.json").writeText("{broken")
        restartProcess()
        controller.restore()
        assertThat(file.data.value.alarms).hasSize(1)
        assertThat(rings()).hasSize(1)
    }

    @Test fun aTimerKeepsTheCopyFreshEveryDay() {
        save(five)
        val daily = manager.scheduledAlarms.single { shadowOf(it.operation).savedIntent.action == AlarmController.ACTION_DAILY }
        assertThat(daily.triggerAtTime).isGreaterThan(env.now.toEpochMilli())
        assertThat(daily.triggerAtTime).isAtMost(env.now.plus(Duration.ofHours(25)).toEpochMilli())
    }

    // --- Ringing ----------------------------------------------------------------------------------------------

    @Test fun whenItIsTimeItRingsAndTomorrowIsArmed() {
        val id = save(five)
        ringAt("2026-10-14T05:00")
        assertThat(sessions.single().phase).isEqualTo(RingPhase.RINGING)
        assertThat(platform.starts).isAtLeast(1)
        assertThat(controller.isRinging).isTrue()
        assertThat(file.data.value.handled.getValue(id).day.toString()).isEqualTo("2026-10-14")
        assertThat(rings()).containsExactly(at("2026-10-15T05:00").toEpochMilli())
        assertThat(wakes()).containsExactly(at("2026-10-14T05:15").toEpochMilli())
    }

    /** Several alarms and a sync can arrive for the same moment. */
    @Test fun firingTwiceRingsOnce() {
        save(five)
        ringAt("2026-10-14T05:00")
        runBlocking { controller.act { s, now -> RingEngine.stop(s, sessions.single().alarm.id, now) } }
        ringAt("2026-10-14T05:00")
        assertThat(sessions).isEmpty()
    }

    /** A sync in the very moment it is due must ring it, not skip to tomorrow. */
    @Test fun aSyncThatComesFirstRingsIt() = test {
        save(five)
        clock.now = at("2026-10-14T05:00").plusMillis(200)
        controller.sync()
        assertThat(sessions.single().phase).isEqualTo(RingPhase.RINGING)
    }

    @Test fun twoAtTheSameMinuteBothRing() {
        save(hard)
        save(five)
        ringAt("2026-10-14T05:00")
        assertThat(sessions.map { it.phase }).containsExactly(RingPhase.RINGING, RingPhase.QUEUED).inOrder()
    }

    @Test fun onceOnlyIsSwitchedOff() = test {
        val id = save(five.copy(days = emptySet()))
        ringAt("2026-10-14T05:00")
        assertThat(env.alarms.get(id)!!.enabled).isFalse()
        assertThat(rings()).isEmpty()
        assertThat(sessions).hasSize(1) // and still ringing
    }

    /** Its Fajr moves two minutes later after it rang: it is still over. */
    @Test fun aOnceOnlyPrayerAlarmIsSwitchedOffEvenIfItsTimeMoves() = test {
        val id = save(fajr.copy(days = emptySet()))
        clock.now = file.data.value.alarms.single().upcoming.first().at
        env.settings.update { it.copy(longitude = it.longitude!! - 0.5) }
        controller.fire()
        assertThat(sessions).hasSize(1)
        assertThat(env.alarms.get(id)!!.enabled).isFalse()
        assertThat(rings()).isEmpty()
    }

    @Test fun whenAndroidRefusesTheServiceItTriesAgainInASecond() {
        save(five)
        platform.refuse = true
        ringAt("2026-10-14T05:00")
        assertThat(wakes().min()).isAtMost(at("2026-10-14T05:00").plusSeconds(2).toEpochMilli())
    }

    /** Review Focus 5: the process dies while ringing. */
    @Test fun aWatchdogBringsARingingAlarmBack() = test {
        save(hard)
        ringAt("2026-10-14T05:00")
        controller.act { s, now -> RingEngine.finishTask(s, sessions.single().alarm.id, now) }
        val dog = manager.scheduledAlarms.single { shadowOf(it.operation).savedIntent.action == AlarmController.ACTION_WATCHDOG }
        assertThat(dog.triggerAtTime).isAtMost(at("2026-10-14T05:01").toEpochMilli())
        restartProcess()
        val before = platform.starts
        clock.now = at("2026-10-14T05:01")
        controller.watchdog()
        assertThat(platform.starts).isEqualTo(before + 1)
        assertThat(sessions.single().pending).containsExactly(AlarmTask.Steps())
        assertThat(sessions.single().aliveAt).isEqualTo(clock.now)
        assertThat(manager.scheduledAlarms.count { shadowOf(it.operation).savedIntent.action == AlarmController.ACTION_WATCHDOG }).isEqualTo(1)
    }

    @Test fun nothingRingingMeansNoWatchdogAndNoWake() = test {
        val id = save(five)
        ringAt("2026-10-14T05:00")
        controller.act { s, now -> RingEngine.stop(s, id, now) }
        assertThat(wakes()).isEmpty()
        assertThat(manager.scheduledAlarms.none { shadowOf(it.operation).savedIntent.action == AlarmController.ACTION_WATCHDOG }).isTrue()
        assertThat(controller.isRinging).isFalse()
    }

    @Test fun aSnoozeWakesAsAnAlarmClock() = test {
        val id = save(five)
        ringAt("2026-10-14T05:00")
        controller.act { s, now -> RingEngine.snooze(s, id, now) }
        val wake = manager.scheduledAlarms.single { shadowOf(it.operation).savedIntent.action == AlarmController.ACTION_WAKE }
        assertThat(wake.triggerAtTime).isEqualTo(at("2026-10-14T05:09").toEpochMilli())
        assertThat(wake.alarmClockInfo).isNotNull()
        assertThat(platform.quiet.single().phase).isEqualTo(RingPhase.SNOOZED)
        clock.now = at("2026-10-14T05:09")
        controller.wake()
        assertThat(sessions.single().phase).isEqualTo(RingPhase.RINGING)
    }

    @Test fun oneNobodyAnswersIsReported() = test {
        save(five.copy(snooze = false))
        ringAt("2026-10-14T05:00")
        ranUntil("2026-10-14T05:15")
        controller.wake()
        assertThat(sessions).isEmpty()
        assertThat(platform.missed).hasSize(1)
    }

    // --- Not twice on one day ---------------------------------------------------------------------------------

    /** Review Focus 1: GPS refreshes the location just after it rang and Fajr moves a minute later. */
    @Test fun aPrayerTimeThatMovesLaterAfterItRangDoesNotRingAgain() = test {
        val id = save(fajr)
        val rang = file.data.value.alarms.single().upcoming.first().at
        clock.now = rang
        controller.fire()
        controller.act { s, now -> RingEngine.stop(s, id, now) }
        env.settings.update { it.copy(longitude = it.longitude!! - 0.5) } // further west: two minutes later
        clock.now = rang.plusSeconds(30)
        controller.sync()
        clock.now = rang.plus(Duration.ofMinutes(10))
        controller.fire()
        assertThat(sessions).isEmpty()
        assertThat(Instant.ofEpochMilli(rings().single())).isGreaterThan(rang.plus(Duration.ofHours(20)))
    }

    @Test fun editedLaterTheSameDayItRingsAgain() = test {
        val id = save(five)
        ringAt("2026-10-14T05:00")
        controller.act { s, now -> RingEngine.stop(s, id, now) }
        clock.now = at("2026-10-14T05:20")
        env.alarms.save(env.alarms.get(id)!!.copy(time = AlarmTime.Fixed(360), since = clock.now))
        controller.sync()
        assertThat(rings()).containsExactly(at("2026-10-14T06:00").toEpochMilli())
        ringAt("2026-10-14T06:00")
        assertThat(sessions.single().phase).isEqualTo(RingPhase.RINGING)
    }

    // --- Power off, restarts, clock ---------------------------------------------------------------------------

    @Test fun dueWhileThePhoneWasOffItRingsUpToHalfAnHourLate() = test {
        save(five)
        reboot()
        clock.now = at("2026-10-14T05:29")
        controller.boot()
        assertThat(sessions.single().phase).isEqualTo(RingPhase.RINGING)
        assertThat(platform.missed).isEmpty()
    }

    @Test fun laterThanThatItIsReportedMissedOnce() = test {
        val id = save(five)
        reboot()
        clock.now = at("2026-10-14T05:31")
        controller.boot()
        controller.restore()
        assertThat(sessions).isEmpty()
        assertThat(platform.missed.map { it.id }).containsExactly(id)
        assertThat(rings()).containsExactly(at("2026-10-15T05:00").toEpochMilli())
    }

    /** Off for three days: one notice, not three. */
    @Test fun manyMissedRingsMakeOneNotice() = test {
        save(five)
        reboot()
        clock.now = at("2026-10-17T12:00")
        controller.boot()
        assertThat(platform.missed).hasSize(1)
    }

    @Test fun onceOnlyMissedIsSwitchedOffToo() = test {
        val id = save(five.copy(days = emptySet()))
        reboot()
        clock.now = at("2026-10-14T09:00")
        controller.restore()
        assertThat(env.alarms.get(id)!!.enabled).isFalse()
        assertThat(platform.missed).hasSize(1)
    }

    @Test fun anAlarmRingingWhenThePhoneWentOffCarriesOn() = test {
        save(hard)
        ringAt("2026-10-14T05:00")
        controller.act { s, now -> RingEngine.finishTask(s, sessions.single().alarm.id, now) }
        reboot()
        clock.now = at("2026-10-14T05:30")
        val before = platform.starts
        controller.boot()
        assertThat(sessions.single().phase).isEqualTo(RingPhase.RINGING)
        assertThat(sessions.single().pending).containsExactly(AlarmTask.Steps())
        assertThat(platform.starts).isEqualTo(before + 1)
        assertThat(platform.missed).isEmpty()
        // Its own twenty minutes from now; the half hour off isn't counted as ringing.
        assertThat(sessions.single().until).isEqualTo(at("2026-10-14T05:50"))
        assertThat(sessions.single().rungMs).isEqualTo(0)
    }

    @Test fun anAlarmRingingWhenThePhoneWentOffMoreThanAnHourAgoIsReported() = test {
        save(hard)
        ringAt("2026-10-14T05:00")
        reboot()
        clock.now = at("2026-10-14T06:01")
        controller.boot()
        assertThat(sessions).isEmpty()
        assertThat(platform.missed).hasSize(1)
    }

    /** LOCKED_BOOT_COMPLETED, then BOOT_COMPLETED, then the app's own start: one restart, resumed once. */
    @Test fun aRestartIsHandledOnce() = test {
        save(hard)
        ringAt("2026-10-14T05:00")
        reboot()
        clock.now = at("2026-10-14T05:30")
        controller.boot()
        val since = sessions.single().since
        clock.now = at("2026-10-14T05:31")
        controller.restore()
        assertThat(sessions.single().since).isEqualTo(since)
    }

    @Test fun openingTheAppAfterAForceStopCarriesOn() = test {
        save(hard)
        ringAt("2026-10-14T05:00")
        restartProcess() // no reboot
        clock.now = at("2026-10-14T05:40")
        controller.restore()
        assertThat(sessions.single().phase).isEqualTo(RingPhase.RINGING)
        assertThat(sessions.single().until).isEqualTo(at("2026-10-14T06:00"))
    }

    @Test fun openingTheAppLongAfterAForceStopReportsItMissed() = test {
        save(hard)
        ringAt("2026-10-14T05:00")
        restartProcess()
        clock.now = at("2026-10-14T08:00")
        controller.restore()
        assertThat(sessions).isEmpty()
        assertThat(platform.missed).hasSize(1)
    }

    /** Review Focus 2. */
    @Test fun theClockSetBackAnHourRingsAgainAndANetworkCorrectionDoesNot() = test {
        val id = save(five)
        ringAt("2026-10-14T05:00")
        controller.act { s, now -> RingEngine.stop(s, id, now) }
        clock.now = at("2026-10-14T05:00").minusSeconds(2)
        controller.clockChanged()
        assertThat(sessions).isEmpty()
        assertThat(rings()).containsExactly(at("2026-10-15T05:00").toEpochMilli())

        clock.now = at("2026-10-14T04:00")
        controller.clockChanged()
        assertThat(rings()).containsExactly(at("2026-10-14T05:00").toEpochMilli())
    }

    /** Setting the clock forward while it rings must not be a way out of a hard alarm. */
    @Test fun theClockSetForwardDoesNotEndAHardAlarm() = test {
        val id = save(hard)
        ringAt("2026-10-14T05:00")
        controller.act { s, now -> RingEngine.finishTask(s, id, now) }
        for (announced in listOf(false, true)) {
            clock.now = clock.now.plus(Duration.ofHours(3))
            if (announced) controller.clockChanged() else controller.wake()
            assertThat(sessions.single().phase).isEqualTo(RingPhase.RINGING)
            assertThat(sessions.single().pending).containsExactly(AlarmTask.Steps())
        }
        assertThat(platform.missed).isEmpty()
    }

    /** Whatever Android delivers first after the clock moved (the watchdog is due at once then) mustn't hide the jump. */
    @Test fun theWatchdogComingFirstDoesNotEndAHardAlarm() = test {
        save(hard)
        ringAt("2026-10-14T05:00")
        clock.now = at("2026-10-14T08:00")
        controller.watchdog()
        controller.wake()
        assertThat(sessions.single().phase).isEqualTo(RingPhase.RINGING)
        assertThat(sessions.single().rungMs).isLessThan(60_000)
        assertThat(platform.missed).isEmpty()
    }

    @Test fun theHalfMinuteNoteComingFirstDoesNotEndAHardAlarm() = test {
        save(hard)
        ringAt("2026-10-14T05:00")
        clock.now = at("2026-10-14T08:00")
        controller.alive()
        controller.wake()
        assertThat(sessions.single().phase).isEqualTo(RingPhase.RINGING)
        assertThat(sessions.single().rungMs).isLessThan(60_000)
        assertThat(platform.missed).isEmpty()
    }

    /** Snoozing right after the jump: the three hours aren't ringing, so the alarm comes back as usual. */
    @Test fun snoozingRightAfterTheClockMovedComesBack() = test {
        val id = save(hard)
        ringAt("2026-10-14T05:00")
        clock.now = at("2026-10-14T08:00")
        controller.act { s, now -> RingEngine.snooze(s, id, now) }
        assertThat(sessions.single().phase).isEqualTo(RingPhase.SNOOZED)
        assertThat(sessions.single().rungMs).isLessThan(60_000)
        clock.now = sessions.single().until!!
        controller.wake()
        controller.wake()
        assertThat(sessions.single().phase).isEqualTo(RingPhase.RINGING)
        assertThat(platform.missed).isEmpty()
    }

    // --- When the database won't open -------------------------------------------------------------------------

    private fun daily() = manager.scheduledAlarms.count { shadowOf(it.operation).savedIntent.action == AlarmController.ACTION_DAILY }

    private fun breakDatabase() {
        controller = AlarmController(app, file, { error("the database won't open") }, { env.settings }, clock, platform)
    }

    /** The ringing runs from the copy; an error afterwards would end the process and with it the sound. */
    @Test fun aBrokenDatabaseDoesNotStopTheRinging() = test {
        save(hard)
        breakDatabase()
        ringAt("2026-10-14T05:00")
        assertThat(sessions.single().phase).isEqualTo(RingPhase.RINGING)
        controller.clockChanged()
        assertThat(sessions.single().phase).isEqualTo(RingPhase.RINGING)
    }

    /** Each day arms the next one: one bad night mustn't be the end of it. */
    @Test fun aBrokenDatabaseDoesNotEndTheDailyRefresh() = test {
        save(five)
        breakDatabase()
        manager.scheduledAlarms.toList().forEach { it.operation?.let { pi -> app.getSystemService(AlarmManager::class.java).cancel(pi) } }
        controller.daily()
        assertThat(daily()).isEqualTo(1)
        assertThat(rings()).containsExactly(at("2026-10-14T05:00").toEpochMilli())
    }

    /** Saved while the phone thought it was 2030: once the date is right, it must not wait until then. */
    @Test fun anAlarmSavedInTheFutureStillRings() = test {
        val id = save(five.copy(since = at("2030-01-01T00:00")))
        assertThat(rings()).containsExactly(at("2026-10-14T05:00").toEpochMilli())
        assertThat(env.alarms.get(id)!!.since).isEqualTo(env.now)
    }

    /** From a backup: an alarm for a moment that passed months ago is off, and nobody is told they missed it. */
    @Test fun aOnceOnlyAlarmFromAnOldBackupIsSwitchedOffQuietly() = test {
        val id = save(five.copy(days = emptySet(), since = at("2026-01-01T00:00")))
        assertThat(env.alarms.get(id)!!.enabled).isFalse()
        assertThat(platform.missed).isEmpty()
        assertThat(sessions).isEmpty()
    }

    /** Importing a backup at 05:20 must not ring the 05:00 alarm in it. */
    @Test fun anImportedAlarmDoesNotRingForTheMomentsBeforeTheImport() = test {
        clock.now = at("2026-10-14T05:20")
        save(five.copy(since = at("2026-01-01T00:00")))
        assertThat(sessions).isEmpty()
        assertThat(platform.missed).isEmpty()
    }

    // --- Before the first unlock ------------------------------------------------------------------------------

    @Test fun beforeUnlockItRingsFromTheCopyAndNeverOpensTheDatabaseOrSettings() = test {
        save(five)
        reboot()
        lockUser(true)
        controller = AlarmController(app, file, { error("database opened before unlock") }, { error("settings opened before unlock") }, clock, platform)
        clock.now = at("2026-10-14T02:00")
        controller.boot()
        assertThat(rings()).containsExactly(at("2026-10-14T05:00").toEpochMilli())
        ringAt("2026-10-14T05:00")
        assertThat(sessions.single().phase).isEqualTo(RingPhase.RINGING)
        assertThat(rings()).containsExactly(at("2026-10-15T05:00").toEpochMilli())
        controller.sync()
        controller.restore()
        controller.daily()
        controller.clockChanged()
        controller.watchdog()
        controller.wake()
        controller.changed(1)
        controller.ringTest(five)
        controller.fireTest()
    }

    @Test fun aOnceOnlyAlarmThatRangBeforeUnlockIsSwitchedOffAfterIt() = test {
        val id = save(five.copy(days = emptySet()))
        lockUser(true)
        ringAt("2026-10-14T05:00")
        assertThat(env.alarms.get(id)!!.enabled).isTrue()
        assertThat(rings()).isEmpty()
        lockUser(false)
        controller.restore()
        assertThat(env.alarms.get(id)!!.enabled).isFalse()
        assertThat(file.data.value.turnOff).isEmpty()
        assertThat(sessions).hasSize(1)
    }

    /** It rang before unlock, and was switched on again (or edited) before the app caught up. */
    @Test fun switchedOnAgainInTheMeantimeItStaysOn() = test {
        val id = save(five.copy(days = emptySet()))
        lockUser(true)
        ringAt("2026-10-14T05:00")
        lockUser(false)
        env.alarms.setEnabled(id, true, at("2026-10-14T05:30"))
        clock.now = at("2026-10-14T05:30")
        controller.sync()
        assertThat(env.alarms.get(id)!!.enabled).isTrue()
        assertThat(rings()).containsExactly(at("2026-10-15T05:00").toEpochMilli())
    }

    // --- Changes while it rings -------------------------------------------------------------------------------

    @Test fun anImportDoesNotEndARunningAlarm() = test {
        save(hard)
        ringAt("2026-10-14T05:00")
        env.db.alarmDao().deleteAll()
        controller.rearm()
        assertThat(sessions.single().phase).isEqualTo(RingPhase.RINGING)
        assertThat(sessions.single().pending).hasSize(2)
    }

    @Test fun switchingOffEndsAnOrdinaryAlarm() = test {
        val id = save(five)
        ringAt("2026-10-14T05:00")
        env.alarms.setEnabled(id, false, clock.now)
        controller.changed(id)
        assertThat(sessions).isEmpty()
    }

    @Test fun aTestRingsInFiveSecondsAndLeavesTheAlarmAsItWas() = test {
        save(hard)
        val before = file.data.value.handled
        controller.ringTest(hard.copy(id = 0))
        val test = manager.scheduledAlarms.single { shadowOf(it.operation).savedIntent.action == AlarmController.ACTION_TEST }
        assertThat(test.triggerAtTime).isEqualTo(clock.now.plusSeconds(5).toEpochMilli())
        clock.now = clock.now.plusSeconds(5)
        controller.fireTest()
        assertThat(sessions.single().test).isTrue()
        assertThat(file.data.value.handled).isEqualTo(before)
        assertThat(file.data.value.test).isNull()
        controller.act { s, now -> RingEngine.endTest(s, 0, now) }
        assertThat(sessions).isEmpty()
        assertThat(rings()).hasSize(1)
    }

    @Test fun aTestUsesTheCodesOfItsTasks() = test {
        val soap = env.alarms.addCode("Soap", "478")!!
        controller.ringTest(five.copy(hard = true, tasks = listOf(AlarmTask.Code(listOf(soap)))))
        assertThat(file.data.value.test!!.codes).isEqualTo(mapOf(soap to "478"))
    }

    @Test fun theNextRingIsKnownForTheCard() = test {
        assertThat(RingTimes.next(five, env.zone, null, env.now)!!.at).isEqualTo(at("2026-10-14T05:00"))
        save(five.copy(time = AlarmTime.Fixed(420)))
        save(five)
        assertThat(file.data.value.next(env.now)!!.at).isEqualTo(at("2026-10-14T05:00"))
        assertThat(RingData().next(env.now)).isNull()
    }
}
