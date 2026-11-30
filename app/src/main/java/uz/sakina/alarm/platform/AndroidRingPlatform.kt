package uz.sakina.alarm.platform

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import uz.sakina.alarm.Alarm

class AndroidRingPlatform internal constructor(
    private val context: Context,
    private val notices: AlarmNotices,
    private val file: RingFile,
    private val volume: RingVolume,
    private val awake: RingAwake,
) : RingPlatform {
    @Inject constructor(@ApplicationContext context: Context, notices: AlarmNotices, file: RingFile, awake: RingAwake) : this(
        context, notices, file,
        RingVolume(context.getSystemService(AudioManager::class.java), context.getSystemService(NotificationManager::class.java), file), awake,
    )

    override fun channels(language: String) = notices.createChannels(language)

    override fun startRinging(): Boolean = try {
        awake.hold()
        ContextCompat.startForegroundService(context, RingService.intent(context))
        true
    } catch (_: IllegalStateException) {
        refused() // ForegroundServiceStartNotAllowedException, Android 12 and later
    } catch (_: SecurityException) {
        refused()
    }

    /** The page opens without it and, being on the screen, may start it. The service's own notification then replaces this. */
    private fun refused(): Boolean {
        val d = file.data.value
        d.state.front?.let { front ->
            runCatching { context.getSystemService(NotificationManager::class.java).notify(AlarmNotices.RING_ID, notices.ringing(d, front)) }
        }
        return false
    }

    override suspend fun showQuiet(data: RingData) {
        notices.showQuiet(data)
        // The process died while ringing and nothing rings any more: the phone's volume is still the alarm's.
        if (data.state.front == null && data.savedVolume != null && !RingService.running) volume.restore()
    }

    override fun showMissed(alarm: Alarm, at: Instant, language: String) = notices.showMissed(alarm, at, language)
}
