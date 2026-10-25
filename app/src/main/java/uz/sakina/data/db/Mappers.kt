package uz.sakina.data.db

import java.time.Instant
import java.time.LocalDate
import uz.sakina.planner.Activity
import uz.sakina.planner.Anchor
import uz.sakina.planner.OccurrenceOverride
import uz.sakina.planner.RuleJson
import uz.sakina.prayer.Prayer

data class PrayerLogEntry(val date: LocalDate, val prayer: Prayer, val prayedAt: Instant)

data class Book(
    val id: Long,
    val title: String,
    val totalPages: Int,
    val currentPage: Int,
    val startedAt: Instant,
    val finishedAt: Instant?,
    val iconKey: String? = null,
    val colorKey: String? = null,
    val description: String? = null,
) {
    val percent: Int get() = currentPage * 100 / totalPages
    val isFinished: Boolean get() = finishedAt != null
}

fun ActivityEntity.toDomain() = Activity(
    id = id,
    title = title,
    category = category,
    anchor = anchorPrayer?.let { Anchor.AfterPrayer(it) } ?: Anchor.Fixed(fixedMinuteOfDay ?: 0),
    durationMin = durationMin,
    rule = RuleJson.decode(ruleJson),
    startDate = startDate,
    endDate = endDate,
    sortOrder = sortOrder,
    createdAt = createdAt,
    archived = archived,
    seriesId = seriesId,
    habitOrder = habitOrder,
    kind = kind,
    iconKey = iconKey,
    colorKey = colorKey,
    description = description,
    streakGoal = streakGoal,
    trackHabit = trackHabit,
)

fun Activity.toEntity() = ActivityEntity(
    id = id,
    title = title,
    category = category,
    anchorPrayer = (anchor as? Anchor.AfterPrayer)?.prayer,
    fixedMinuteOfDay = (anchor as? Anchor.Fixed)?.minuteOfDay,
    durationMin = durationMin,
    ruleJson = RuleJson.encode(rule),
    startDate = startDate,
    endDate = endDate,
    sortOrder = sortOrder,
    createdAt = createdAt,
    archived = archived,
    seriesId = seriesId,
    habitOrder = habitOrder,
    kind = kind,
    iconKey = iconKey,
    colorKey = colorKey,
    description = description,
    streakGoal = streakGoal,
    trackHabit = trackHabit,
)

fun OccurrenceOverrideEntity.toDomain() =
    OccurrenceOverride(activityId, date, status, doneAt, movedToDate, sortOrderOverride, doneMinutes)

fun PrayerLogEntity.toDomain() = PrayerLogEntry(date, prayer, prayedAt)

fun BookEntity.toDomain() = Book(id, title, totalPages, currentPage, startedAt, finishedAt, iconKey, colorKey, description)

fun Book.toEntity() = BookEntity(id, title, totalPages, currentPage, startedAt, finishedAt, iconKey, colorKey, description)
