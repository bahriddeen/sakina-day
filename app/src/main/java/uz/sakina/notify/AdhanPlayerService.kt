package uz.sakina.notify

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.annotation.RawRes
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import uz.sakina.R

/**
 * Plays a reciter's adhan ([AdhanRecordings]) to the end at prayer time, which a channel sound doesn't, as a
 * media-playback foreground service whose notification is the prayer reminder with a Stop button. [AlarmReceiver]
 * starts it straight from the exact alarm, which lets an app start a foreground service from the background.
 *
 * It ends when the recording does, on Stop, when the reminder is dismissed or Prayed is tapped, when another app takes
 * the audio (a call), or when the phone goes silent or into Do Not Disturb. The reminder then stays in the shade
 * without Stop, except after a dismiss or Prayed.
 */
class AdhanPlayerService : Service() {
    private var player: MediaPlayer? = null
    private var focus: AudioFocusRequest? = null
    private var after: Notification? = null
    private var notificationId = 0
    private var listening = false
    private val main = Handler(Looper.getMainLooper())

    private val quiet = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val audio = getSystemService(AudioManager::class.java)
            val dnd = getSystemService(NotificationManager::class.java).currentInterruptionFilter
            if (!AdhanRecordings.mayPlayAloud(audio.ringerMode, dnd)) finish(keepReminder = true)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> play(intent)
            ACTION_STOP -> finish(keepReminder = !intent.getBooleanExtra(EXTRA_DISMISS, false))
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun play(intent: Intent) {
        val playing = IntentCompat.getParcelableExtra(intent, EXTRA_PLAYING, Notification::class.java) ?: return stopSelf()
        // A new prayer's adhan replaces one still playing; that one's reminder stays.
        if (player != null) release(keepReminder = true)
        notificationId = intent.getIntExtra(EXTRA_ID, 0)
        after = IntentCompat.getParcelableExtra(intent, EXTRA_AFTER, Notification::class.java)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, notificationId, playing, type)
        playingId = notificationId

        val audio = getSystemService(AudioManager::class.java)
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(Channels.prayerAudio)
            .setOnAudioFocusChangeListener({ change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) finish(keepReminder = true)
            }, main)
            .build()
        if (audio.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return finish(keepReminder = true)
        focus = request

        val raw = intent.getIntExtra(EXTRA_RAW, 0)
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(Channels.prayerAudio)
                setWakeMode(this@AdhanPlayerService, PowerManager.PARTIAL_WAKE_LOCK)
                setDataSource(this@AdhanPlayerService, Uri.parse("android.resource://$packageName/$raw"))
                setOnPreparedListener { it.start() }
                setOnCompletionListener { finish(keepReminder = true) }
                setOnErrorListener { _, _, _ -> finish(keepReminder = true); true }
                prepareAsync()
            }
        }.getOrElse { return finish(keepReminder = true) }
        // The longest recording is under five minutes; never hold the phone longer than this.
        main.postDelayed({ finish(keepReminder = true) }, LONGEST_MS)
        val filter = IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION).apply { addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED) }
        ContextCompat.registerReceiver(this, quiet, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        listening = true
    }

    /** Stops the sound and leaves the reminder ([after], without Stop) unless it was dismissed. */
    private fun release(keepReminder: Boolean) {
        main.removeCallbacksAndMessages(null)
        if (listening) runCatching { unregisterReceiver(quiet) }
        listening = false
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        focus?.let { getSystemService(AudioManager::class.java).abandonAudioFocusRequest(it) }
        focus = null
        val reminder = after.takeIf { keepReminder }
        after = null
        // Detached and updated in place, so the reminder doesn't alert a second time.
        ServiceCompat.stopForeground(this, if (reminder != null) ServiceCompat.STOP_FOREGROUND_DETACH else ServiceCompat.STOP_FOREGROUND_REMOVE)
        if (reminder != null) {
            val manager = getSystemService(NotificationManager::class.java)
            if (manager.areNotificationsEnabled()) manager.notify(notificationId, reminder)
        }
        playingId = null
    }

    private fun finish(keepReminder: Boolean) {
        release(keepReminder)
        stopSelf()
    }

    override fun onDestroy() {
        if (player != null) release(keepReminder = true)
        super.onDestroy()
    }

    companion object {
        private const val ACTION_PLAY = "uz.sakina.adhan.PLAY"
        private const val ACTION_STOP = "uz.sakina.adhan.STOP"
        private const val EXTRA_RAW = "raw"
        private const val EXTRA_ID = "id"
        private const val EXTRA_PLAYING = "playing"
        private const val EXTRA_AFTER = "after"
        private const val EXTRA_DISMISS = "dismiss"
        private const val CODE_STOP = 0x61646e00
        private const val CODE_DISMISS = 0x61646e01
        private const val LONGEST_MS = 6 * 60_000L

        /** The reminder whose adhan is playing, while this process plays one. */
        @Volatile var playingId: Int? = null
            private set

        fun playIntent(context: Context, @RawRes raw: Int, id: Int, playing: Notification, after: Notification): Intent =
            Intent(context, AdhanPlayerService::class.java).setAction(ACTION_PLAY)
                .putExtra(EXTRA_RAW, raw).putExtra(EXTRA_ID, id).putExtra(EXTRA_PLAYING, playing).putExtra(EXTRA_AFTER, after)

        fun stopIntent(context: Context, dismiss: Boolean): Intent =
            Intent(context, AdhanPlayerService::class.java).setAction(ACTION_STOP).putExtra(EXTRA_DISMISS, dismiss)

        /** The reminder as it shows while the adhan plays: a Stop button, and dismissing it stops the sound too. */
        fun withStop(context: Context, reminder: NotificationCompat.Builder, id: Int): NotificationCompat.Builder {
            fun service(code: Int, dismiss: Boolean) = PendingIntent.getService(
                context, code xor id, stopIntent(context, dismiss), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            return reminder.addAction(0, context.getString(R.string.reminders_stop), service(CODE_STOP, dismiss = false))
                .setDeleteIntent(service(CODE_DISMISS, dismiss = true))
        }

        /** False when Android refuses to start it, so the caller can fall back to a channel sound. */
        fun start(context: Context, @RawRes raw: Int, id: Int, playing: Notification, after: Notification): Boolean = try {
            ContextCompat.startForegroundService(context, playIntent(context, raw, id, playing, after))
            true
        } catch (e: IllegalStateException) {
            false // ForegroundServiceStartNotAllowedException on Android 12+
        } catch (e: SecurityException) {
            false
        }

        /** An alarm has started to ring: ends the adhan if one is playing; its reminder stays. */
        fun stopForAlarm(context: Context) {
            if (playingId != null) runCatching { context.startService(stopIntent(context, dismiss = false)) }
        }

        /** Ends the adhan for reminder [id] if it is the one playing (Prayed tapped). */
        fun stop(context: Context, id: Int) {
            if (playingId != id) return
            runCatching { context.startService(stopIntent(context, dismiss = true)) }
        }
    }
}
