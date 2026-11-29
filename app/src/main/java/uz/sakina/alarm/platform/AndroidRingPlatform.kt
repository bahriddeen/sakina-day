package uz.sakina.alarm.platform

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import uz.sakina.alarm.Alarm

class AndroidRingPlatform @Inject constructor(@param:ApplicationContext private val context: Context) : RingPlatform {
    override fun channels(language: String) {}
    override fun startRinging(): Boolean = true
    override fun showQuiet(data: RingData) {}
    override fun showMissed(alarm: Alarm, at: Instant, language: String) {}
}
