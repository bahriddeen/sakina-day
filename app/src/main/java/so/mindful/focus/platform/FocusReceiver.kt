package so.mindful.focus.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** The deadline alarm and the timer notification's buttons. */
@AndroidEntryPoint
class FocusReceiver : BroadcastReceiver() {
    @Inject lateinit var controller: FocusController

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        scope.launch {
            try {
                when (intent.action) {
                    ACTION_DEADLINE -> controller.onDeadline()
                    ACTION_PAUSE -> controller.pause()
                    ACTION_RESUME -> controller.resume()
                    ACTION_RESET -> controller.reset()
                    ACTION_SKIP -> controller.skip()
                    ACTION_START -> controller.start(label = null)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        const val ACTION_DEADLINE = "so.mindful.focus.DEADLINE"
        const val ACTION_PAUSE = "so.mindful.focus.PAUSE"
        const val ACTION_RESUME = "so.mindful.focus.RESUME"
        const val ACTION_RESET = "so.mindful.focus.RESET"
        const val ACTION_SKIP = "so.mindful.focus.SKIP"
        const val ACTION_START = "so.mindful.focus.START"
    }
}
