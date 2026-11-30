package uz.sakina.alarm.platform

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import dagger.hilt.android.AndroidEntryPoint
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uz.sakina.alarm.RingSession

/**
 * The sound of the alarm in front, as a foreground service: [RingLoop] decides, this keeps it running and shows the
 * notification. Runs before the first unlock too.
 */
@AndroidEntryPoint
class RingService : Service() {
    @Inject lateinit var file: RingFile
    @Inject lateinit var controller: AlarmController
    @Inject lateinit var notices: AlarmNotices
    @Inject lateinit var progress: RingProgress
    @Inject lateinit var clock: Clock
    @Inject lateinit var awake: RingAwake

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var audio: AudioManager
    private lateinit var player: RingPlayer
    private lateinit var ringLoop: RingLoop
    private var focus: AudioFocusRequest? = null
    private var job: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = true
        audio = getSystemService(AudioManager::class.java)
        player = RingPlayer(this)
        ringLoop = RingLoop(
            this, file, progress, clock, player, RingVolume(audio, getSystemService(NotificationManager::class.java), file), audio, awake,
            uptime = SystemClock::elapsedRealtime, show = ::show, hushAdhan = { AdhanHush.hush(this) },
            wake = { withContext(Dispatchers.IO) { controller.wake() } },
            alive = { withContext(Dispatchers.IO) { controller.alive() } },
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Always, and first: Android stops an app whose service doesn't show itself in time.
        show(file.data.value.state.front)
        if (job == null) job = scope.launch { run() }
        return START_STICKY
    }

    private suspend fun run() {
        takeFocus()
        while (ringLoop.step()) delay(STEP_MS)
        job = null
        focus?.let { audio.abandonAudioFocusRequest(it) }
        focus = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun show(s: RingSession?) {
        val n = if (s != null) notices.ringing(file.data.value, s, alert = !progress.pageVisible) else notices.nothing()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching { ServiceCompat.startForeground(this, AlarmNotices.RING_ID, n, 0) }
            return
        }
        // "System exempted" is for apps with exact alarms. A phone that won't have it gets the adhan player's type.
        runCatching { ServiceCompat.startForeground(this, AlarmNotices.RING_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED) }
            .recoverCatching { ServiceCompat.startForeground(this, AlarmNotices.RING_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) }
    }

    /** Music and videos pause while it rings. It rings whether or not Android grants this. */
    private fun takeFocus() {
        if (focus != null) return
        focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(RingPlayer.AUDIO).build()
            .also { runCatching { audio.requestAudioFocus(it) } }
    }

    override fun onDestroy() {
        player.stop()
        awake.release()
        scope.cancel()
        running = false
        super.onDestroy()
    }

    companion object {
        private const val STEP_MS = 500L

        @Volatile var running = false
            private set

        fun intent(context: Context) = Intent(context, RingService::class.java)
    }
}
