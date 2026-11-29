package uz.sakina.alarm.platform

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.Settings
import androidx.annotation.RawRes
import uz.sakina.R
import uz.sakina.alarm.AlarmAnchor
import uz.sakina.data.settings.AdhanSound
import uz.sakina.notify.AdhanRecordings
import uz.sakina.prayer.Prayer

/**
 * An alarm's sound as it is stored: "tone:<name>" (ours), "adhan:<AdhanSound>", "phone:default" or "phone:<uri>" (the
 * phone's alarm sounds), or "none". The keys are in databases and backups: never rename one.
 */
object AlarmSounds {
    const val NONE = "none"
    const val PHONE_DEFAULT = "phone:default"

    val tones: List<String> = listOf("tone:dawn", "tone:bell", "tone:pulse")

    /** The recordings. The other two are a notification's sound and its vibration. */
    val adhans: List<AdhanSound> = AdhanSound.entries - listOf(AdhanSound.VIBRATE, AdhanSound.PHONE)

    fun adhan(sound: AdhanSound): String = "adhan:${sound.name}"
    fun phone(uri: Uri): String = "phone:$uri"

    /** What to play, in the order to try. The last is always Dawn, which is in the app and can always be opened; none for [NONE]. */
    fun uris(context: Context, key: String, anchor: AlarmAnchor?): List<Uri> {
        if (key == NONE) return emptyList()
        val value = key.substringAfter(':', "")
        val picked = when (key.substringBefore(':')) {
            "tone" -> when (value) {
                "bell" -> raw(context, R.raw.alarm_bell)
                "pulse" -> raw(context, R.raw.alarm_pulse)
                else -> null
            }
            "adhan" -> adhans.firstOrNull { it.name == value }?.let { raw(context, recording(it, anchor)) }
            "phone" -> if (value == "default") Settings.System.DEFAULT_ALARM_ALERT_URI else value.takeIf { it.isNotEmpty() }?.let(Uri::parse)
            else -> null
        }
        return listOfNotNull(picked, raw(context, R.raw.alarm_dawn))
    }

    @RawRes
    private fun recording(sound: AdhanSound, anchor: AlarmAnchor?): Int = when (sound) {
        AdhanSound.ADHAN1 -> R.raw.adhan1
        AdhanSound.ADHAN2 -> R.raw.adhan2
        // "Prayer is better than sleep" belongs in the Fajr adhan only.
        else -> AdhanRecordings.forPrayer(sound, if (anchor == AlarmAnchor.FAJR) Prayer.FAJR else Prayer.DHUHR)!!
    }

    private fun raw(context: Context, @RawRes id: Int): Uri =
        Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/$id")
}
