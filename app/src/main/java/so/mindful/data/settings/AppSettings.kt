package so.mindful.data.settings

import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.Serializable
import so.mindful.prayer.CalcMethod
import so.mindful.prayer.HighLatRule
import so.mindful.prayer.Madhhab
import so.mindful.prayer.Prayer
import so.mindful.prayer.PrayerSettings
import so.mindful.util.InstantSerializer

@Serializable enum class ReminderMode { OFF, ON_TIME, LEAD }
@Serializable enum class AdhanSound { ADHAN1, ADHAN2, VIBRATE }
@Serializable enum class LocationMode { GPS, MANUAL }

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
    @Serializable(with = InstantSerializer::class) val lastAutoBackupAt: Instant? = null,
) {
    val zone: ZoneId get() = ZoneId.of(timezone)

    fun prayerSettings(): PrayerSettings? {
        val lat = latitude ?: return null
        val lng = longitude ?: return null
        return PrayerSettings(lat, lng, zone, method, highLatRule, madhhab)
    }
}
