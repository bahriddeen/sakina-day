package uz.sakina.data.settings

import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.Serializable
import uz.sakina.prayer.CalcMethod
import uz.sakina.prayer.HighLatRule
import uz.sakina.prayer.Madhhab
import uz.sakina.prayer.Prayer
import uz.sakina.prayer.PrayerSettings
import uz.sakina.util.InstantSerializer

@Serializable enum class ReminderMode { OFF, ON_TIME, LEAD }
@Serializable enum class AdhanSound { ADHAN1, ADHAN2, VIBRATE }
@Serializable enum class LocationMode { GPS, MANUAL }

/** First day of the week for calendars, habit weeks and "next week" (Monday by default, as in Uzbekistan). */
@Serializable enum class WeekStart(val day: java.time.DayOfWeek) {
    MONDAY(java.time.DayOfWeek.MONDAY),
    SATURDAY(java.time.DayOfWeek.SATURDAY),
    SUNDAY(java.time.DayOfWeek.SUNDAY),
}

/** Light or dark surfaces; SYSTEM follows the phone. Light by default, the look the app has always had. */
@Serializable enum class Appearance { SYSTEM, LIGHT, DARK }

@Serializable
data class ReminderPref(
    val mode: ReminderMode = ReminderMode.ON_TIME,
    val leadMin: Int = 10,
    val sound: AdhanSound = AdhanSound.ADHAN1,
)

@Serializable
data class AppSettings(
    val displayName: String = "",
    val locationMode: LocationMode = LocationMode.GPS,
    val city: String = "",
    val country: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val timezone: String = ZoneId.systemDefault().id,
    val method: CalcMethod = CalcMethod.MWL,
    val highLatRule: HighLatRule = HighLatRule.MIDDLE_OF_NIGHT,
    val madhhab: Madhhab = Madhhab.HANAFI,
    val hijriOffset: Int = 0,
    val language: String = "en",
    val reminders: Map<Prayer, ReminderPref> = Prayer.entries.filter { it.isSalah }.associateWith { ReminderPref() },
    val taskRemindersEnabled: Boolean = true,
    /** Plays a short chime when something is marked done. */
    val completionSound: Boolean = true,
    val weekStart: WeekStart = WeekStart.MONDAY,
    /** A [uz.sakina.ui.theme.ThemeCatalog] key, kept as text so a key this build doesn't know falls back to the default. */
    val theme: String = "ink",
    val appearance: Appearance = Appearance.LIGHT,
    @Serializable(with = InstantSerializer::class) val lastAutoBackupAt: Instant? = null,
) {
    /** The phone's zone when [timezone] is an id this phone doesn't know (a backup from a newer phone), never a crash. */
    val zone: ZoneId get() = runCatching { ZoneId.of(timezone) }.getOrElse { ZoneId.systemDefault() }

    fun prayerSettings(): PrayerSettings? {
        val lat = latitude ?: return null
        val lng = longitude ?: return null
        return PrayerSettings(lat, lng, zone, method, highLatRule, madhhab)
    }
}
