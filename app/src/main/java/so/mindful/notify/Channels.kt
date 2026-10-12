package so.mindful.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentResolver
import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import so.mindful.R
import so.mindful.data.settings.AdhanSound

object Channels {
    const val TASKS = "tasks_v1"

    fun prayer(sound: AdhanSound): String = when (sound) {
        AdhanSound.ADHAN1 -> "prayer_adhan1_v1"
        AdhanSound.ADHAN2 -> "prayer_adhan2_v1"
        AdhanSound.VIBRATE -> "prayer_vibrate_v1"
    }

    fun create(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        fun raw(id: Int) = Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/$id")

        val adhan1 = NotificationChannel(prayer(AdhanSound.ADHAN1), context.getString(R.string.notif_channel_adhan1), NotificationManager.IMPORTANCE_HIGH)
            .apply { setSound(raw(R.raw.adhan1), attrs); enableVibration(true) }
        val adhan2 = NotificationChannel(prayer(AdhanSound.ADHAN2), context.getString(R.string.notif_channel_adhan2), NotificationManager.IMPORTANCE_HIGH)
            .apply { setSound(raw(R.raw.adhan2), attrs); enableVibration(true) }
        val silent = NotificationChannel(prayer(AdhanSound.VIBRATE), context.getString(R.string.notif_channel_vibrate), NotificationManager.IMPORTANCE_HIGH)
            .apply { setSound(null, null); enableVibration(true); vibrationPattern = longArrayOf(0, 400, 200, 400) }
        val tasks = NotificationChannel(TASKS, context.getString(R.string.notif_channel_tasks), NotificationManager.IMPORTANCE_HIGH)
            .apply { enableVibration(true) }
        manager.createNotificationChannels(listOf(adhan1, adhan2, silent, tasks))
    }
}
