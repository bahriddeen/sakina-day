package so.mindful.ui.state

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import so.mindful.data.settings.AppSettings
import so.mindful.data.settings.SettingsRepository
import so.mindful.prayer.AdhanPrayerTimesSource
import so.mindful.prayer.DaySchedule
import so.mindful.prayer.DayScheduleFactory
import so.mindful.prayer.Hijri
import so.mindful.prayer.HijriDate
import so.mindful.prayer.Prayer

/** Everything time-related a screen needs, recomputed every minute and on settings changes. */
class DayState private constructor(
    val settings: AppSettings,
    val now: Instant,
    val zone: ZoneId,
    private val factory: DayScheduleFactory?,
) {
    val hasLocation: Boolean get() = factory != null

    /** The current Islamic day key; the civil date when no location is set. */
    val today: LocalDate = factory?.dayOf(now) ?: now.atZone(zone).toLocalDate()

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
}
