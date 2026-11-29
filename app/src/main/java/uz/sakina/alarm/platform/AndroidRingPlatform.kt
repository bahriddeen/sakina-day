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
    private val volume: RingVolume,
) : RingPlatform {
    @Inject constructor(@ApplicationContext context: Context, notices: AlarmNotices, file: RingFile) : this(
        context, notices,
        RingVolume(context.getSystemService(AudioManager::class.java), context.getSystemService(NotificationManager::class.java), file),
    )

    override fun channels(language: String) = notices.createChannels(language)

    override fun startRinging(): Boolean = try {
        ContextCompat.startForegroundService(context, RingService.intent(context))
        true
    } catch (_: IllegalStateException) {
        false // ForegroundServiceStartNotAllowedException, Android 12 and later
    } catch (_: SecurityException) {
        false
    }

    override suspend fun showQuiet(data: RingData) {
        notices.showQuiet(data)
        // The process died while ringing and nothing rings any more: the phone's volume is still the alarm's.
        if (data.state.front == null && data.savedVolume != null && !RingService.running) volume.restore()
    }

    override fun showMissed(alarm: Alarm, at: Instant, language: String) = notices.showMissed(alarm, at, language)
}
