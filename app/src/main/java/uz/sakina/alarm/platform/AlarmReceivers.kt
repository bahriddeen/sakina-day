package uz.sakina.alarm.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import uz.sakina.alarm.RingEngine
import uz.sakina.alarm.RingState

private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

private fun BroadcastReceiver.async(block: suspend () -> Unit) {
    val pending = goAsync()
    scope.launch {
        try { block() } finally { pending.finish() }
    }
}

/** The alarm clock's own broadcasts and the notifications' buttons. Runs before the first unlock too, so it may only hold what [AlarmController] allows. */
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
            ACTION_SNOOZE -> act(intent, RingEngine::snooze)
            ACTION_STOP -> act(intent, RingEngine::stop)
            ACTION_END_TEST -> act(intent, RingEngine::endTest)
            ACTION_TURN_OFF -> act(intent, RingEngine::endAlarm)
            // Swiped away while it rings: the service shows it again.
            ACTION_SWIPED -> async { controller.act { state, _ -> state } }
        }
    }

    private fun act(intent: Intent, step: (RingState, Long, Instant) -> RingState) = async {
        controller.act { state, now -> step(state, intent.getLongExtra(EXTRA_ALARM, -1), now) }
    }

    companion object {
        const val ACTION_SNOOZE = "uz.sakina.alarm.SNOOZE"
        const val ACTION_STOP = "uz.sakina.alarm.STOP"
        const val ACTION_END_TEST = "uz.sakina.alarm.END_TEST"
        const val ACTION_TURN_OFF = "uz.sakina.alarm.TURN_OFF"
        const val ACTION_SWIPED = "uz.sakina.alarm.SWIPED"
        const val EXTRA_ALARM = "alarm"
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
