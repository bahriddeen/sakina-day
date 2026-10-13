package so.mindful.planner

import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import so.mindful.prayer.Prayer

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

data class Activity(
    val id: Long,
    val title: String,
    val category: Category,
    val anchor: Anchor,
    val durationMin: Int,
    val rule: RecurrenceRule,
    val startDate: LocalDate,
    val endDate: LocalDate?,
    val sortOrder: Int,
    val createdAt: Instant,
    val archived: Boolean = false,
) {
    fun occursOn(date: LocalDate): Boolean = !archived && rule.occursOn(date, startDate, endDate)
}

enum class OccurrenceStatus { DONE, SKIPPED }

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
