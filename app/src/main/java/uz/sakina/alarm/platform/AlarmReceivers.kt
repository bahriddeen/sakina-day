package uz.sakina.alarm.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

private fun BroadcastReceiver.async(block: suspend () -> Unit) {
    val pending = goAsync()
    scope.launch {
        try { block() } finally { pending.finish() }
    }
}

/** The alarm clock's own broadcasts. Runs before the first unlock too, so it may only hold what [AlarmController] allows. */
@AndroidEntryPoint
class AlarmFireReceiver : BroadcastReceiver() {
    @Inject lateinit var controller: AlarmController

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            AlarmController.ACTION_FIRE -> async { controller.fire() }
            AlarmController.ACTION_WAKE -> async { controller.wake() }
            AlarmController.ACTION_WATCHDOG -> async { controller.watchdog() }
            AlarmController.ACTION_DAILY -> async { controller.daily() }
            AlarmController.ACTION_TEST -> async { controller.fireTest() }
        }
    }
}

/** The phone started (perhaps not unlocked yet), or its clock was changed. */
@AndroidEntryPoint
class AlarmBootReceiver : BroadcastReceiver() {
    @Inject lateinit var controller: AlarmController

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_LOCKED_BOOT_COMPLETED -> async { controller.boot() }
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> async { controller.clockChanged() }
        }
    }
}
