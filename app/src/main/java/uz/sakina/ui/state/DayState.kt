package uz.sakina.ui.state

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flow
import uz.sakina.data.settings.AppSettings
import uz.sakina.data.settings.SettingsRepository
import uz.sakina.prayer.AdhanPrayerTimesSource
import uz.sakina.prayer.DaySchedule
import uz.sakina.prayer.DayScheduleFactory
import uz.sakina.prayer.Hijri
import uz.sakina.prayer.HijriDate
import uz.sakina.prayer.Prayer

/** Everything time-related a screen needs, recomputed every minute and on settings changes. */
class DayState private constructor(
    val settings: AppSettings,
    val now: Instant,
    val zone: ZoneId,
    private val factory: DayScheduleFactory?,
) {
    val hasLocation: Boolean get() = factory != null

    /** Today's calendar date (days run midnight to midnight). */
    val today: LocalDate = now.atZone(zone).toLocalDate()

    val currentPeriod: Prayer? get() = factory?.currentPeriod(now)

    val next: Pair<Prayer, Instant>? get() = factory?.next(now)

    fun schedule(day: LocalDate): DaySchedule? = factory?.schedule(day)

    fun hijri(day: LocalDate): HijriDate = Hijri.of(day, settings.hijriOffset)

    fun dayOf(instant: Instant): LocalDate = factory?.dayOf(instant) ?: instant.atZone(zone).toLocalDate()



    companion object {
        fun from(settings: AppSettings, now: Instant): DayState {
            val prayer = settings.prayerSettings()
            val factory = prayer?.let { DayScheduleFactory(AdhanPrayerTimesSource(it), it.zone) }
            return DayState(settings, now, settings.zone, factory)
        }
    }
}

/** The app's today and timezone: the saved location's, not the phone's. */
data class AppDay(val today: LocalDate, val zone: ZoneId)

@Singleton
class DayStateSource @Inject constructor(settings: SettingsRepository, private val clock: Clock) {

    /** Emits now, then again at the start of every minute. */
    val ticks: Flow<Instant> = flow {
        while (true) {
            val now = clock.instant()
            emit(now)
            delay(60_000 - now.toEpochMilli() % 60_000)
        }
    }

    val state: Flow<DayState> = combine(settings.settings, ticks) { s, now -> DayState.from(s, now) }

    /** Emits again at the app's midnight and when the saved timezone changes, so screens left open roll over. */
    val day: Flow<AppDay> = state.map { AppDay(it.today, it.zone) }.distinctUntilChanged()
}
