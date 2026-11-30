package uz.sakina.app

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Looper
import android.os.UserManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import java.io.File
import java.time.Clock
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import uz.sakina.MindfulApp
import uz.sakina.alarm.platform.AlarmBootReceiver
import uz.sakina.alarm.platform.AlarmController
import uz.sakina.alarm.platform.AlarmFireReceiver
import uz.sakina.alarm.platform.AlarmNotices
import uz.sakina.alarm.platform.AndroidRingPlatform
import uz.sakina.alarm.platform.RingFile
import uz.sakina.startWhenUnlocked

/**
 * After a restart the app can be started before the phone is unlocked, to ring. Its ordinary storage is closed then:
 * opening it throws, and an app that crashes there takes every alarm with it.
 */
@RunWith(AndroidJUnit4::class)
class LockedStartTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val users = shadowOf(app.getSystemService(UserManager::class.java))

    @After fun tearDown() = users.setUserUnlocked(true)

    /** A context as it is before unlock: preferences, files and databases of the ordinary kind are closed. */
    private class Locked(base: Context) : ContextWrapper(base) {
        private fun closed(): Nothing = throw IllegalStateException("not available until after user is unlocked")
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = closed()
        override fun getDatabasePath(name: String?): File = closed()
        override fun getFilesDir(): File = closed()
        override fun getCacheDir(): File = closed()
        override fun getNoBackupFilesDir(): File = closed()
        override fun createDeviceProtectedStorageContext(): Context = baseContext.createDeviceProtectedStorageContext()
    }

    @Test fun unlockedItStartsAtOnce() {
        users.setUserUnlocked(true)
        var started = 0
        startWhenUnlocked(app) { started++ }
        assertThat(started).isEqualTo(1)
    }

    @Test fun lockedItWaitsForTheUnlockAndStartsOnce() {
        users.setUserUnlocked(false)
        var started = 0
        startWhenUnlocked(app) { started++ }
        assertThat(started).isEqualTo(0)
        users.setUserUnlocked(true)
        repeat(2) { app.sendBroadcast(Intent(Intent.ACTION_USER_UNLOCKED)) }
        shadowOf(Looper.getMainLooper()).idle()
        assertThat(started).isEqualTo(1)
    }

    /** It may be unlocked in the instant between the check and listening for it. */
    @Test fun anUnlockThatComesWhileItStartsListeningIsNotLost() {
        users.setUserUnlocked(false)
        var started = 0
        val racing = object : ContextWrapper(app) {
            override fun getApplicationContext(): Context = this
            override fun registerReceiver(r: android.content.BroadcastReceiver?, f: android.content.IntentFilter?, p: String?, h: android.os.Handler?, flags: Int) =
                super.registerReceiver(r, f, p, h, flags).also { users.setUserUnlocked(true) }
            override fun registerReceiver(r: android.content.BroadcastReceiver?, f: android.content.IntentFilter?, flags: Int) =
                super.registerReceiver(r, f, flags).also { users.setUserUnlocked(true) }
        }
        startWhenUnlocked(racing) { started++ }
        assertThat(started).isEqualTo(1)
    }

    /** Everything the app object holds must be lazy: building one of these opens preferences in its constructor. */
    @Test fun theAppHoldsNothingThatOpensStorage() {
        val injected = MindfulApp::class.java.declaredFields.filter { f -> f.isAnnotationPresent(javax.inject.Inject::class.java) || f.type == dagger.Lazy::class.java }
        assertThat(injected).isNotEmpty()
        for (f in injected) assertWithMessage(f.name).that(f.type).isEqualTo(dagger.Lazy::class.java)
        val others = MindfulApp::class.java.declaredFields.filter { it.type.name.startsWith("uz.sakina") }
        assertThat(others.map { it.name }).isEmpty()
    }

    @Test fun theAlarmsCanBeBuiltAndStartedWhileLocked() {
        users.setUserUnlocked(false)
        val locked = Locked(app)
        val file = RingFile(File(locked.createDeviceProtectedStorageContext().filesDir, "alarm/ring.json"))
        val controller = AlarmController(
            locked, file, { error("database") }, { error("settings") }, Clock.systemDefaultZone(), AndroidRingPlatform(
                locked, AlarmNotices(locked), file,
                uz.sakina.alarm.platform.RingVolume(app.getSystemService(android.media.AudioManager::class.java), app.getSystemService(android.app.NotificationManager::class.java), file),
                uz.sakina.alarm.platform.RingAwake(locked),
            ),
        )
        controller.onCreate()
        kotlinx.coroutines.runBlocking { controller.boot() }
    }

    /** What runs before unlock is marked for it, and nothing else is: other parts would crash there. */
    @Test fun onlyTheAlarmPartsRunBeforeUnlock() {
        val flags = PackageManager.GET_RECEIVERS or PackageManager.GET_SERVICES or PackageManager.GET_ACTIVITIES or PackageManager.GET_PROVIDERS or
            PackageManager.MATCH_DIRECT_BOOT_AWARE or PackageManager.MATCH_DIRECT_BOOT_UNAWARE or PackageManager.MATCH_DISABLED_COMPONENTS
        val info = app.packageManager.getPackageInfo(app.packageName, flags)
        val parts = listOf<Array<out android.content.pm.ComponentInfo>?>(info.receivers, info.services, info.activities, info.providers).flatMap { it.orEmpty().toList() }
        val aware = parts.filter { it.directBootAware() }.map { it.name }
        val ours = aware.filter { it.startsWith("uz.sakina") }
        assertThat(ours).containsAtLeast(AlarmFireReceiver::class.java.name, AlarmBootReceiver::class.java.name)
        assertThat(ours.all { it.startsWith("uz.sakina.alarm.") }).isTrue()
    }

    private fun android.content.pm.ComponentInfo.directBootAware() = directBootAware

    @Test fun theBootReceiverHearsTheStartBeforeUnlockAndClockChanges() {
        for (action in listOf(Intent.ACTION_LOCKED_BOOT_COMPLETED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)) {
            val found = app.packageManager.queryBroadcastReceivers(Intent(action).setPackage(app.packageName), PackageManager.MATCH_DIRECT_BOOT_AWARE or PackageManager.MATCH_DIRECT_BOOT_UNAWARE)
            assertWithMessage(action).that(found.map { it.activityInfo.name }).contains(AlarmBootReceiver::class.java.name)
        }
        val fire = app.packageManager.getReceiverInfo(ComponentName(app, AlarmFireReceiver::class.java), PackageManager.MATCH_DIRECT_BOOT_AWARE)
        assertThat(fire.exported).isFalse()
    }
}
