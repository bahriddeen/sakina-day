package uz.sakina.data.settings

import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.Serializable
import uz.sakina.prayer.CalcMethod
import uz.sakina.prayer.DuhaReminder
import uz.sakina.prayer.HighLatRule
import uz.sakina.prayer.Madhhab
import uz.sakina.prayer.Prayer
import uz.sakina.prayer.PrayerSettings
import uz.sakina.prayer.TahajjudReminder
import uz.sakina.util.InstantSerializer

@Serializable enum class ReminderMode { OFF, ON_TIME, LEAD }
/**
 * A prayer reminder's sound. PHONE is the phone's default notification sound, whatever it is set to. From
 * ABDULBASIT_ABDUSSAMAD on, reciters' adhans played in full ([uz.sakina.notify.AdhanRecordings]). The names are stored
 * in settings and backups: never rename one.
 */
@Serializable enum class AdhanSound {
    ADHAN1, ADHAN2, VIBRATE, PHONE,
    ABDULBASIT_ABDUSSAMAD, AHMAD_AL_NUFAIS, AHMAD_AL_NUFAIS_2, AKNAZAR_MARATULY, ALI_AHMED_MULLA, BAUBEK_BERDIGALIULY,
    MANSOOR_ZAHRANI, MISHARI_RASHID, MUSTAFA_ISMAIL, MUSTAFA_OZCAN, NASSER_AL_QATAMI, RAAD_AL_KURDI, SAIDMUKHAMMED_NYGMAT,
}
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
    /** True once the user picked [highLatRule] in Settings; until then it follows the latitude. */
    val highLatRuleChosen: Boolean = false,
    val madhhab: Madhhab = Madhhab.HANAFI,
    val hijriOffset: Int = 0,
    val language: String = "en",
    val reminders: Map<Prayer, ReminderPref> = Prayer.entries.filter { it.isSalah }.associateWith { ReminderPref() },
    val taskRemindersEnabled: Boolean = true,
    val duha: DuhaReminder = DuhaReminder.OFF,
    val tahajjud: TahajjudReminder = TahajjudReminder.OFF,
    /** Plays a short chime when something is marked done. */
    val completionSound: Boolean = true,
    /** Qazo and Notes buttons under Today's prayer dial. */
    val todayShortcuts: Boolean = true,
    val weekStart: WeekStart = WeekStart.MONDAY,
    /** A [uz.sakina.ui.theme.ThemeCatalog] key, kept as text so a key this build doesn't know falls back to the default. */
    val theme: String = "ink",
    val appearance: Appearance = Appearance.LIGHT,
    /** A [uz.sakina.appicon.AppIcons] key: a theme key, or one ending in "_light", chosen separately from the theme; unknown keys mean Ink. */
    val appIcon: String = "ink",
    @Serializable(with = InstantSerializer::class) val lastAutoBackupAt: Instant? = null,
    /** True once the first-run setup was finished or skipped; see [uz.sakina.ui.onboarding.needsOnboarding]. */
    val onboardingDone: Boolean = false,
) {
    /** The phone's zone when [timezone] is an id this phone doesn't know (a backup from a newer phone), never a crash. */
    val zone: ZoneId get() = runCatching { ZoneId.of(timezone) }.getOrElse { ZoneId.systemDefault() }

    /**
     * The night rule prayer times use. Unless the user picked one, it is "middle of the night" up to [HIGH_LATITUDE]
     * and one-seventh above it, where summer nights are so short that the middle of the night puts Isha on Fajr.
     * A rule other than the old default was picked by hand even in settings saved before [highLatRuleChosen] existed.
     */
    val effectiveHighLatRule: HighLatRule get() = when {
        highLatRuleChosen || highLatRule != HighLatRule.MIDDLE_OF_NIGHT -> highLatRule
        kotlin.math.abs(latitude ?: 0.0) >= HIGH_LATITUDE -> HighLatRule.SEVENTH_OF_NIGHT
        else -> HighLatRule.MIDDLE_OF_NIGHT
    }

    /** The user's own pick in Settings, kept whatever the latitude. */
    fun choosingHighLatRule(rule: HighLatRule): AppSettings = copy(highLatRule = rule, highLatRuleChosen = true)

    fun prayerSettings(): PrayerSettings? {
        val lat = latitude ?: return null
        val lng = longitude ?: return null
        return PrayerSettings(lat, lng, zone, method, effectiveHighLatRule, madhhab)
    }

    companion object {
        /** Degrees north or south from which the night rule defaults to one-seventh. */
        const val HIGH_LATITUDE = 48.0
    }
}
