package uz.sakina.planner

import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import uz.sakina.prayer.Prayer

@Serializable
enum class Category { PHYSICAL, SOCIAL, FINANCIAL, EDUCATIONAL, SPIRITUAL }

@Serializable
sealed interface Anchor {
    @Serializable @SerialName("prayer")
    data class AfterPrayer(val prayer: Prayer) : Anchor {
        init { require(prayer.isSalah) { "Sunrise cannot anchor a task" } }
    }

    /** Wall-clock minute of day, 0..1439. */
    @Serializable @SerialName("fixed")
    data class Fixed(val minuteOfDay: Int) : Anchor {
        init { require(minuteOfDay in 0 until 1440) }
    }
}

/** Anything with a start date that occurs on some days (an activity, or a habit spanning several linked activities). */
interface Schedulable {
    val startDate: LocalDate
    fun occursOn(date: LocalDate): Boolean
}

data class Activity(
    val id: Long,
    val title: String,
    val category: Category,
    val anchor: Anchor,
    val durationMin: Int,
    val rule: RecurrenceRule,
    override val startDate: LocalDate,
    val endDate: LocalDate?,
    val sortOrder: Int,
    val createdAt: Instant,
    val archived: Boolean = false,
    /** Links the parts of one habit when its schedule changed "from this day on" (null = its own series). */
    val seriesId: Long? = null,
    /** Position in the Habits list (null = after the ordered ones, by creation). */
    val habitOrder: Int? = null,
    val kind: HabitKind = HabitKind.BUILD,
    /** Icon from the picker ("material:…" or "emoji:…"); null = by category. */
    val iconKey: String? = null,
    /** Palette key (see HabitPalette); null = the app's ink. */
    val colorKey: String? = null,
    val description: String? = null,
    /** Days to aim for in a row, e.g. 21 or 40; null = no goal. */
    val streakGoal: Int? = null,
    /**
     * A repeating task shows on the Habits tab (streaks, history) only when this is on. New tasks from the editor or
     * Quick add start off; it defaults on so older data and backups keep their habits.
     */
    val trackHabit: Boolean = true,
) : Schedulable {
    override fun occursOn(date: LocalDate): Boolean = !archived && rule.occursOn(date, startDate, endDate)

    val seriesKey: Long get() = seriesId ?: id
}

/** One habit as the user sees it: all linked parts, the newest one being [current]. */
data class HabitSeries(val members: List<Activity>) : Schedulable {
    val current: Activity = members.maxWith(compareBy<Activity>({ it.startDate }, { it.id }))
    override val startDate: LocalDate = members.minOf { it.startDate }
    override fun occursOn(date: LocalDate): Boolean = members.any { it.occursOn(date) }

    /** The part a given day belongs to (for ticking a day in the past). */
    fun memberFor(date: LocalDate): Activity = members.firstOrNull { it.occursOn(date) } ?: current

    /** Ended before [today]: stopped by the user, or an "until" date that passed. */
    fun isStopped(today: LocalDate): Boolean = current.endDate?.let { it < today } ?: false

    companion object {
        /** Repeating tasks tracked as habits; a habit's newest part decides whether the whole habit is tracked. */
        private fun all(activities: List<Activity>): List<HabitSeries> =
            activities.filter { it.rule.isRepeating }.groupBy { it.seriesKey }.values.map { HabitSeries(it) }.filter { it.current.trackHabit }

        /** Habits still running on [today], in the user's order (then by creation). */
        fun group(activities: List<Activity>, today: LocalDate): List<HabitSeries> =
            all(activities).filterNot { it.isStopped(today) }
                .sortedWith(compareBy({ it.current.habitOrder ?: Int.MAX_VALUE }, { it.current.sortOrder }, { it.current.id }))

        /** Habits that have ended, most recently ended first. */
        fun stopped(activities: List<Activity>, today: LocalDate): List<HabitSeries> =
            all(activities).filter { it.isStopped(today) }.sortedByDescending { it.current.endDate }
    }
}

/** SLIPPED: a "quit" habit's day when it happened anyway. */
enum class OccurrenceStatus { DONE, SKIPPED, SLIPPED }

/** BUILD: do it on its days (it shows on Today). QUIT: mark only the days you slipped; never on Today or in reminders. */
enum class HabitKind { BUILD, QUIT }

/** Per-date exception for one activity occurrence. */
data class OccurrenceOverride(
    val activityId: Long,
    val date: LocalDate,
    val status: OccurrenceStatus? = null,
    val doneAt: Instant? = null,
    val movedToDate: LocalDate? = null,
    val sortOrderOverride: Int? = null,
    /** Minutes when it was done; null for older data (use the activity's duration). */
    val doneMinutes: Int? = null,
)
