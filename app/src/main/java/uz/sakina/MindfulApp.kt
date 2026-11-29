package uz.sakina

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.core.os.UserManagerCompat
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import uz.sakina.notify.Channels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import uz.sakina.alarm.platform.AlarmController
import uz.sakina.alarm.platform.AlarmObserver
import uz.sakina.notify.RescheduleObserver
import uz.sakina.ui.settings.TravelUpdater

/**
 * After a restart this can start before the phone is unlocked, to ring an alarm. The settings, the database and
 * ordinary preferences are closed until then, so everything that opens them is [Lazy] and waits in [startUnlocked].
 */
@HiltAndroidApp
class MindfulApp : Application() {
    @Inject lateinit var rescheduler: Lazy<RescheduleObserver>
    @Inject lateinit var travel: Lazy<TravelUpdater>
    @Inject lateinit var miniApps: Lazy<Set<@JvmSuppressWildcards uz.sakina.more.MiniAppLifecycle>>
    @Inject lateinit var appIcon: Lazy<uz.sakina.appicon.AppIconSwitcher>
    @Inject lateinit var alarms: Lazy<AlarmController>
    @Inject lateinit var alarmObserver: Lazy<AlarmObserver>

    override fun onCreate() {
        super.onCreate()
        alarms.get().onCreate()
        startWhenUnlocked(this, ::startUnlocked)
    }

    private fun startUnlocked() {
        Channels.create(this)
        val apps = miniApps.get()
        apps.forEach { it.onCreate() }
        rescheduler.get().start()
        alarmObserver.get().start()
        appIcon.get().start()
        // Opening the app after landing somewhere new also follows the phone (GPS mode only).
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { runCatching { travel.get().refreshIfZoneChanged() } }
        // A force stop clears alarms; opening the app re-arms the mini-apps' (and finishes a timer that ran out).
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { apps.forEach { runCatching { it.restore() } } }
    }
}

/** Runs [start] once: now if the phone has been unlocked since it started, otherwise when it is. */
internal fun startWhenUnlocked(context: Context, start: () -> Unit) {
    if (UserManagerCompat.isUserUnlocked(context)) return start()
    var waiting = true
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            if (!waiting) return
            waiting = false
            context.unregisterReceiver(this)
            start()
        }
    }
    ContextCompat.registerReceiver(context, receiver, IntentFilter(Intent.ACTION_USER_UNLOCKED), ContextCompat.RECEIVER_NOT_EXPORTED)
    // Unlocked in between: the broadcast won't come any more.
    if (UserManagerCompat.isUserUnlocked(context)) receiver.onReceive(context, Intent(Intent.ACTION_USER_UNLOCKED))
}
