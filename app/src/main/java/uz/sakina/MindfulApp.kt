package uz.sakina

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import uz.sakina.notify.Channels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import uz.sakina.notify.RescheduleObserver
import uz.sakina.ui.settings.TravelUpdater

@HiltAndroidApp
class MindfulApp : Application() {
    @Inject lateinit var rescheduler: RescheduleObserver
    @Inject lateinit var travel: TravelUpdater
    @Inject lateinit var miniApps: Set<@JvmSuppressWildcards uz.sakina.more.MiniAppLifecycle>
    @Inject lateinit var appIcon: uz.sakina.appicon.AppIconSwitcher

    override fun onCreate() {
        super.onCreate()
        Channels.create(this)
        miniApps.forEach { it.onCreate() }
        rescheduler.start()
        appIcon.start()
        // Opening the app after landing somewhere new also follows the phone (GPS mode only).
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { runCatching { travel.refreshIfZoneChanged() } }
        // A force stop clears alarms; opening the app re-arms the mini-apps' (and finishes a timer that ran out).
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { miniApps.forEach { runCatching { it.restore() } } }
    }
}
