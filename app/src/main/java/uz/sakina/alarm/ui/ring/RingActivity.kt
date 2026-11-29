package uz.sakina.alarm.ui.ring

import androidx.activity.ComponentActivity
import dagger.hilt.android.AndroidEntryPoint

/** The ringing page, over the lock screen. Runs before the first unlock too. */
@AndroidEntryPoint
class RingActivity : ComponentActivity() {
    companion object {
        const val EXTRA_START = "start"
    }
}
