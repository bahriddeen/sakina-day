package uz.sakina.alarm.platform

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import uz.sakina.R
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.AlarmAnchor
import uz.sakina.alarm.AlarmTask
import uz.sakina.alarm.AlarmTime
import uz.sakina.alarm.RingEngine
import uz.sakina.alarm.RingState
import uz.sakina.alarm.ui.ring.RingActivity

/** What an alarm shows in the shade: ringing, snoozed, waiting, missed. */
@RunWith(AndroidJUnit4::class)
class AlarmNoticesTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val zone = ZoneId.of("Asia/Tashkent")
    private val notices = AlarmNotices(app) { zone }
    private val t0: Instant = LocalDateTime.parse("2026-10-14T05:00").atZone(zone).toInstant()

    private val ordinary = Alarm(id = 1, time = AlarmTime.Fixed(300), label = "Work")
    private val hard = Alarm(id = 2, time = AlarmTime.AtPrayer(AlarmAnchor.FAJR, -20), hard = true, tasks = listOf(AlarmTask.Shake()), snoozeLimit = 2)

    @Before fun setUp() = notices.createChannels("")

    private fun fire(a: Alarm, test: Boolean = false) = RingEngine.fire(RingState(), a, emptyMap(), t0, t0, test)
    private fun ringing(a: Alarm, test: Boolean = false) = notices.ringing(RingData(), fire(a, test).front!!)
    private fun titles(n: Notification) = n.actions.orEmpty().map { it.title.toString() }
    private fun text(n: Notification) = n.extras.getCharSequence(Notification.EXTRA_TEXT).toString()
    private fun title(n: Notification) = n.extras.getCharSequence(Notification.EXTRA_TITLE).toString()
    private fun shown() = manager.activeNotifications.map { it.notification }
    private fun quiet(state: RingState) = notices.showQuiet(RingData(state = state))

    @Test fun itOpensFullScreenAtOnceAndStaysPut() {
        val n = ringing(ordinary)
        assertThat(shadowOf(n.fullScreenIntent).savedIntent.component!!.className).isEqualTo(RingActivity::class.java.name)
        assertThat(shadowOf(n.contentIntent).savedIntent.component!!.className).isEqualTo(RingActivity::class.java.name)
        assertThat(n.flags and Notification.FLAG_ONGOING_EVENT).isNotEqualTo(0)
        assertThat(n.category).isEqualTo(Notification.CATEGORY_ALARM)
        assertThat(n.foregroundServiceBehavior()).isEqualTo(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        assertThat(n.visibility).isEqualTo(Notification.VISIBILITY_PUBLIC)
    }

    /** Android holds a service's notification back for ten seconds without it; the field is hidden, so read by reflection. */
    private fun Notification.foregroundServiceBehavior(): Int =
        Notification::class.java.getDeclaredField("mFgsDeferBehavior").apply { isAccessible = true }.getInt(this)

    /** The service plays the sound, so the channel must not. */
    @Test fun theRingingChannelIsLoudOnScreenAndSilent() {
        val c = manager.getNotificationChannel(AlarmNotices.CHANNEL_RING)
        assertThat(c.importance).isEqualTo(NotificationManager.IMPORTANCE_HIGH)
        assertThat(c.sound).isNull()
        assertThat(c.shouldVibrate()).isFalse()
    }

    @Test fun channelIdsNeverChange() {
        assertThat(AlarmNotices.CHANNEL_RING).isEqualTo("alarm_ring_v1")
        assertThat(AlarmNotices.CHANNEL_INFO).isEqualTo("alarm_info_v1")
    }

    @Test fun anOrdinaryAlarmHasSnoozeAndStop() {
        val n = ringing(ordinary)
        assertThat(title(n)).isEqualTo("Work")
        assertThat(titles(n)).containsExactly("Snooze 9 min", "Stop").inOrder()
        assertThat(titles(ringing(ordinary.copy(snooze = false)))).containsExactly("Stop")
    }

    @Test fun aHardAlarmHasNoStop() {
        val n = ringing(hard)
        assertThat(title(n)).isEqualTo("Fajr, 20 min before")
        assertThat(titles(n)).containsExactly("Snooze · 2 left")
        assertThat(text(n)).isEqualTo("Tap to start the tasks")
    }

    @Test fun withNoSnoozesLeftAHardAlarmHasNoButtons() {
        val s = RingEngine.snooze(fire(hard.copy(snoozeLimit = 1)), 2, t0)
        val again = RingEngine.tick(s, t0.plusSeconds(600)).state
        assertThat(titles(notices.ringing(RingData(), again.front!!))).isEmpty()
    }

    @Test fun swipedAwayItComesBack() {
        for (a in listOf(ordinary, hard)) {
            val gone = ringing(a).deleteIntent
            assertThat(shadowOf(gone).savedIntent.action).isEqualTo(AlarmFireReceiver.ACTION_SWIPED)
        }
    }

    /** On an unlocked phone Android keeps a full-screen notification on top, over the numbers of a task. */
    @Test fun withThePageOpenItDoesNotCoverIt() {
        val n = notices.ringing(RingData(), fire(hard).front!!, alert = false)
        assertThat(n.channelId).isEqualTo(AlarmNotices.CHANNEL_INFO) // quiet: it can't pop up
        assertThat(n.fullScreenIntent).isNull()
        assertThat(n.flags and Notification.FLAG_ONLY_ALERT_ONCE).isNotEqualTo(0)
        assertThat(n.flags and Notification.FLAG_ONGOING_EVENT).isNotEqualTo(0)
        assertThat(titles(n)).containsExactly("Snooze · 2 left")
        val alert = ringing(hard)
        assertThat(alert.channelId).isEqualTo(AlarmNotices.CHANNEL_RING)
        assertThat(alert.flags and Notification.FLAG_ONLY_ALERT_ONCE).isEqualTo(0)
    }

    @Test fun aTestCanAlwaysBeEnded() = assertThat(titles(ringing(hard, test = true))).contains("End test")

    @Test fun theButtonsNameTheirAlarm() {
        for (action in ringing(ordinary).actions) {
            assertThat(shadowOf(action.actionIntent).savedIntent.getLongExtra(AlarmFireReceiver.EXTRA_ALARM, -1)).isEqualTo(1)
        }
    }

    /** Two alarms' buttons must not share one PendingIntent: the second's extras would replace the first's. */
    @Test fun twoAlarmsButtonsAreDifferent() {
        val a = ringing(ordinary).actions.last().actionIntent
        val b = ringing(ordinary.copy(id = 9)).actions.last().actionIntent
        assertThat(a).isNotEqualTo(b)
    }

    @Test fun whenItAsksIfYouAreUp() {
        var s = RingEngine.finishTask(fire(hard), 2, t0)
        s = RingEngine.tick(s, t0.plusSeconds(300)).state
        val n = notices.ringing(RingData(), s.front!!)
        assertThat(title(n)).isEqualTo("Are you up?")
        assertThat(titles(n)).isEmpty()
        assertThat(n.fullScreenIntent).isNotNull()
    }

    @Test fun snoozed() {
        quiet(RingEngine.snooze(fire(ordinary), 1, t0))
        val n = shown().single()
        assertThat(text(n)).isEqualTo("Snoozed until 05:09")
        assertThat(titles(n)).containsExactly("Turn off")
        quiet(RingState())
        assertThat(shown()).isEmpty()
    }

    @Test fun aSnoozedHardAlarmCanOnlyBeStarted() {
        quiet(RingEngine.snooze(fire(hard), 2, t0))
        val n = shown().single()
        assertThat(titles(n)).containsExactly("Start tasks")
        val start = shadowOf(n.actions.single().actionIntent)
        assertThat(start.isActivityIntent).isTrue() // a broadcast may not open the page
        assertThat(start.savedIntent.getLongExtra(RingActivity.EXTRA_START, -1)).isEqualTo(2)
    }

    @Test fun pausedAndWaiting() {
        quiet(RingEngine.tick(RingEngine.alive(fire(hard), t0.plusSeconds(1_200)), t0.plusSeconds(1_200)).state)
        assertThat(text(shown().single())).isEqualTo("Rings again at 05:25")
        quiet(RingEngine.finishTask(fire(hard), 2, t0))
        assertThat(text(shown().single())).isEqualTo("“Are you up?” at 05:05")
        assertThat(titles(shown().single())).isEmpty()
    }

    @Test fun missed() {
        notices.showMissed(hard, t0, "")
        notices.showMissed(ordinary, t0, "")
        assertThat(shown().map { title(it) }).containsExactly("Missed alarm", "Missed alarm")
        assertThat(shown().map { text(it) }).containsExactly("Fajr, 20 min before · 05:00", "Work · 05:00")
    }

    @Test fun aMissedNoticeStaysWhenTheQuietOnesGo() {
        notices.showMissed(hard, t0, "")
        quiet(RingState())
        assertThat(shown()).hasSize(1)
    }

    private fun lockUser(locked: Boolean) = shadowOf(app.getSystemService(android.os.UserManager::class.java)).setUserUnlocked(!locked)

    /** Before unlock Android doesn't apply the app's language, so the copy's is used. */
    @Test fun beforeUnlockItSpeaksTheLanguageInTheCopy() {
        lockUser(true)
        val data = RingData(language = "ru")
        assertThat(titles(notices.ringing(data, fire(ordinary).front!!))).containsExactly("Отложить на 9 мин", "Стоп").inOrder()
        notices.showQuiet(data.copy(state = RingEngine.snooze(fire(ordinary), 1, t0)))
        assertThat(text(shown().single())).isEqualTo("Отложен до 05:09")
        lockUser(false)
    }

    /** The language can be changed in Android's own settings, where the copy doesn't hear of it. */
    @Test fun afterUnlockItSpeaksTheLanguageTheAppIsInNow() {
        app.getSystemService(android.app.LocaleManager::class.java).applicationLocales = android.os.LocaleList.forLanguageTags("uz")
        assertThat(titles(notices.ringing(RingData(language = "ru"), fire(ordinary).front!!))).containsExactly("9 daqiqaga keçiktiriş", "Töxtatiş").inOrder()
        app.getSystemService(android.app.LocaleManager::class.java).applicationLocales = android.os.LocaleList.getEmptyLocaleList()
        assertThat(titles(notices.ringing(RingData(language = "ru"), fire(ordinary).front!!))).containsExactly("Snooze 9 min", "Stop").inOrder()
    }

    /** Older phones have no such settings: what was picked in the app is in the copy. */
    @Config(sdk = [31])
    @Test fun onOlderPhonesItSpeaksTheLanguageInTheCopy() {
        assertThat(titles(notices.ringing(RingData(language = "uz"), fire(ordinary).front!!))).containsExactly("9 daqiqaga keçiktiriş", "Töxtatiş").inOrder()
    }

    // --- When Android won't start the service -----------------------------------------------------------------

    private class Refusing(base: android.content.Context) : android.content.ContextWrapper(base) {
        override fun startForegroundService(service: Intent?): ComponentName = throw IllegalStateException("not allowed to start")
    }

    /** The page opens all the same; being on the screen, it may then start the sound. */
    @Test fun refusedTheServiceThePageStillOpens() {
        val dir = Files.createTempDirectory("ring").toFile()
        val file = RingFile(File(dir, "ring.json"))
        kotlinx.coroutines.runBlocking { file.update { it.copy(state = fire(hard)) }; Unit }
        val platform = AndroidRingPlatform(Refusing(app), notices, file, RingVolume(app.getSystemService(android.media.AudioManager::class.java), manager, file), RingAwake(app))
        assertThat(platform.startRinging()).isFalse()
        val n = shown().single()
        assertThat(shadowOf(n.fullScreenIntent).savedIntent.component!!.className).isEqualTo(RingActivity::class.java.name)
        assertThat(manager.activeNotifications.single().id).isEqualTo(AlarmNotices.RING_ID) // the service's own replaces it
        dir.deleteRecursively()
    }

    /** Android keeps the phone awake until the alarm's broadcast is over, which may be before the service has begun. */
    @Test fun startingToRingKeepsThePhoneAwakeUntilTheServiceDoes() {
        val dir = Files.createTempDirectory("ring").toFile()
        val file = RingFile(File(dir, "ring.json"))
        val volume = RingVolume(app.getSystemService(android.media.AudioManager::class.java), manager, file)
        for (context in listOf(app, Refusing(app))) {
            val awake = RingAwake(app)
            AndroidRingPlatform(context, notices, file, volume, awake).startRinging()
            assertThat(awake.held).isTrue()
            awake.release()
            assertThat(awake.held).isFalse()
        }
        dir.deleteRecursively()
    }

    // --- Manifest ---------------------------------------------------------------------------------------------

    @Test fun theServiceIsDeclaredForAlarmsAndRunsBeforeUnlock() {
        val info = app.packageManager.getServiceInfo(ComponentName(app, RingService::class.java), PackageManager.MATCH_DIRECT_BOOT_AWARE)
        assertThat(info.directBootAware).isTrue()
        assertThat(info.exported).isFalse()
        // Media playback is only for a phone that refuses the first.
        assertThat(info.foregroundServiceType).isEqualTo(ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        val asked = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions!!.toList()
        assertThat(asked).containsAtLeast(
            "android.permission.USE_FULL_SCREEN_INTENT", "android.permission.FOREGROUND_SERVICE_SYSTEM_EXEMPTED", "android.permission.CAMERA", "android.permission.USE_EXACT_ALARM",
        )
        assertThat(asked).doesNotContain("android.permission.INTERNET")
    }

    @Test fun theRingingPageOpensOverTheLockScreen() {
        val info = app.packageManager.getActivityInfo(ComponentName(app, RingActivity::class.java), PackageManager.MATCH_DIRECT_BOOT_AWARE)
        assertThat(info.directBootAware).isTrue()
        assertThat(info.exported).isFalse()
        assertThat(info.launchMode).isEqualTo(android.content.pm.ActivityInfo.LAUNCH_SINGLE_INSTANCE)
        assertThat(info.flags and android.content.pm.ActivityInfo.FLAG_EXCLUDE_FROM_RECENTS).isNotEqualTo(0)
    }
}
