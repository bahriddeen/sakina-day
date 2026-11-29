package uz.sakina.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentResolver
import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import android.provider.Settings
import uz.sakina.R
import uz.sakina.data.settings.AdhanSound

object Channels {
    const val TASKS = "tasks_v1"

    /** Duha and Tahajjud: the phone's default notification sound, on a channel Android's settings can change apart. */
    const val NAFL = "nafl_v1"

    /** The reciters' channel: no sound of its own, since [AdhanPlayerService] plays the whole adhan. */
    const val PRAYER_RECITED = "prayer_recited_v1"

    fun prayer(sound: AdhanSound): String = when (sound) {
        AdhanSound.ADHAN1 -> "prayer_adhan1_v1"
        AdhanSound.ADHAN2 -> "prayer_adhan2_v1"
        AdhanSound.VIBRATE -> "prayer_vibrate_v1"
        AdhanSound.PHONE -> "prayer_phone_v1"
        else -> PRAYER_RECITED
    }

    /** The prayer channels that play a sound themselves. */
    val prayerSounds: Set<String> = setOf(prayer(AdhanSound.ADHAN1), prayer(AdhanSound.ADHAN2), prayer(AdhanSound.PHONE))

    /** Where each sound plays from; the phone's is a link to its default notification sound, so it follows changes. */
    fun soundUri(context: Context, sound: AdhanSound): Uri? = when (sound) {
        AdhanSound.ADHAN1 -> raw(context, R.raw.adhan1)
        AdhanSound.ADHAN2 -> raw(context, R.raw.adhan2)
        AdhanSound.PHONE -> Settings.System.DEFAULT_NOTIFICATION_URI
        AdhanSound.VIBRATE -> null
        else -> AdhanRecordings.forPrayer(sound, uz.sakina.prayer.Prayer.DHUHR)?.let { raw(context, it) }
    }

    /** What [sound] plays for [prayer]: a reciter's Fajr version at Fajr, otherwise as [soundUri]. */
    fun soundUri(context: Context, sound: AdhanSound, prayer: uz.sakina.prayer.Prayer): Uri? =
        AdhanRecordings.forPrayer(sound, prayer)?.let { raw(context, it) } ?: soundUri(context, sound)

    private fun raw(context: Context, id: Int) = Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/$id")

    /** How prayer sounds play: as notifications, at the notification volume. */
    val prayerAudio: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    fun create(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val attrs = prayerAudio
        fun raw(id: Int) = raw(context, id)

        val adhan1 = NotificationChannel(prayer(AdhanSound.ADHAN1), context.getString(R.string.notif_channel_adhan1), NotificationManager.IMPORTANCE_HIGH)
            .apply { setSound(raw(R.raw.adhan1), attrs); enableVibration(true) }
        val adhan2 = NotificationChannel(prayer(AdhanSound.ADHAN2), context.getString(R.string.notif_channel_adhan2), NotificationManager.IMPORTANCE_HIGH)
            .apply { setSound(raw(R.raw.adhan2), attrs); enableVibration(true) }
        val silent = NotificationChannel(prayer(AdhanSound.VIBRATE), context.getString(R.string.notif_channel_vibrate), NotificationManager.IMPORTANCE_HIGH)
            .apply { setSound(null, null); enableVibration(true); vibrationPattern = longArrayOf(0, 400, 200, 400) }
        val phone = NotificationChannel(prayer(AdhanSound.PHONE), context.getString(R.string.notif_channel_phone), NotificationManager.IMPORTANCE_HIGH)
            .apply { setSound(Settings.System.DEFAULT_NOTIFICATION_URI, attrs); enableVibration(true) }
        val recited = NotificationChannel(PRAYER_RECITED, context.getString(R.string.notif_channel_recited), NotificationManager.IMPORTANCE_HIGH)
            .apply { setSound(null, null); enableVibration(true) }
        val tasks = NotificationChannel(TASKS, context.getString(R.string.notif_channel_tasks), NotificationManager.IMPORTANCE_HIGH)
            .apply { enableVibration(true) }
        val nafl = NotificationChannel(NAFL, context.getString(R.string.nafl_title), NotificationManager.IMPORTANCE_HIGH)
            .apply { setSound(Settings.System.DEFAULT_NOTIFICATION_URI, attrs); enableVibration(true) }
        manager.createNotificationChannels(listOf(adhan1, adhan2, silent, phone, recited, tasks, nafl))
    }
}
