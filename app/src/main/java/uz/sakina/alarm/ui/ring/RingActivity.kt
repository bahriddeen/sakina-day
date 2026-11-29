package uz.sakina.alarm.ui.ring

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import uz.sakina.alarm.AlarmTask
import uz.sakina.alarm.RingEngine
import uz.sakina.alarm.RingState
import uz.sakina.alarm.platform.AlarmController
import uz.sakina.alarm.platform.AppLanguage
import uz.sakina.alarm.platform.RingFile
import uz.sakina.alarm.platform.RingProgress

@EntryPoint
@InstallIn(SingletonComponent::class)
interface RingLanguageEntryPoint {
    fun ringFile(): RingFile
}

/** The ringing page, over the lock screen. Runs before the first unlock too, so it uses only what [RingFile] holds. */
@AndroidEntryPoint
class RingActivity : ComponentActivity() {
    @Inject lateinit var file: RingFile
    @Inject lateinit var controller: AlarmController
    @Inject lateinit var progress: RingProgress
    @Inject lateinit var clock: Clock

    private val actions = object : RingActions {
        override fun stop(alarmId: Long) = act { s, now -> RingEngine.stop(s, alarmId, now) }
        override fun snooze(alarmId: Long) = act { s, now -> RingEngine.snooze(s, alarmId, now) }
        override fun openTask(alarmId: Long) {
            progress.opened(SystemClock.elapsedRealtime())
            act { s, now -> RingEngine.openTask(s, alarmId, now) }
        }
        override fun closeTask() = progress.closed()
        override fun progress() = progress.made(SystemClock.elapsedRealtime())
        override fun finishTask(alarmId: Long, left: Int) = act { s, now -> RingEngine.finishTask(s, alarmId, now, left) }
        override fun replaceTask(alarmId: Long, task: AlarmTask) = act { s, now -> RingEngine.replaceTask(s, alarmId, task, now) }
        override fun wayOut(alarmId: Long) = act { s, now -> RingEngine.takeWayOut(s, alarmId, now) }
        override fun confirmUp(alarmId: Long) = act { s, now -> RingEngine.confirmUp(s, alarmId, now) }
        override fun endTest(alarmId: Long) = act { s, now -> RingEngine.endTest(s, alarmId, now) }
    }

    /** Android doesn't apply the app's language before the first unlock, nor to this kind of activity on older phones. */
    override fun attachBaseContext(base: Context) {
        val language = EntryPointAccessors.fromApplication(base.applicationContext, RingLanguageEntryPoint::class.java).ringFile().data.value.language
        super.attachBaseContext(AppLanguage.of(base, language))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val clear = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(SystemBarStyle.dark(clear), SystemBarStyle.dark(clear))
        handle(intent)
        val motion = PhoneMotion(this)
        setContent {
            val data by file.data.collectAsStateWithLifecycle()
            var now by remember { mutableStateOf<Instant>(clock.instant()) }
            LaunchedEffect(Unit) { while (true) { now = clock.instant(); delay(250) } }
            val front = data.state.front
            if (front == null) LaunchedEffect(Unit) { leave() }
            else RingContent(front, now, ZoneId.systemDefault(), data.codeNames, actions, motion, CameraScanner)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** "Start tasks" on a snoozed alarm's notification. Opened again by Android with the same intent, it isn't repeated. */
    private fun handle(intent: Intent?) {
        val id = intent?.getLongExtra(EXTRA_START, -1L)?.takeIf { it >= 0 } ?: return
        intent.removeExtra(EXTRA_START)
        starting = true
        lifecycleScope.launch(Dispatchers.IO) {
            controller.act { s, now -> RingEngine.startEarly(s, id, now) }
            starting = false
            if (file.data.value.state.front == null) runOnUiThread(::leave)
        }
    }

    @Volatile private var starting = false

    /** Nothing is in front any more. Not while an alarm is only about to be. */
    private fun leave() {
        if (!starting && file.data.value.state.front == null) finishAndRemoveTask()
    }

    private fun act(step: (RingState, Instant) -> RingState) {
        // Not the page's own scope: what was done must be kept even if the page closes in that instant.
        scope.launch { controller.act(step) }
    }

    override fun onStart() {
        super.onStart()
        progress.pageVisible = true
        showNotification()
    }

    override fun onStop() {
        progress.pageVisible = false
        progress.closed()
        // Left with Home: the notification pops up again. Not when the screen was turned off: it would light up at once.
        if (getSystemService(PowerManager::class.java).isInteractive) showNotification()
        super.onStop()
    }

    /** The service shows its notification again, as it should be now that the page has come or gone. */
    private fun showNotification() {
        if (file.data.value.state.front != null) act { s, _ -> s }
    }

    /** The volume keys do nothing while it rings. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean = keyCode in VOLUME || super.onKeyDown(keyCode, event)

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean = keyCode in VOLUME || super.onKeyUp(keyCode, event)

    companion object {
        /** The id of the snoozed or paused alarm to start early. */
        const val EXTRA_START = "start"
        private val VOLUME = setOf(KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE)
        private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)
    }
}
