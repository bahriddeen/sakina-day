package uz.sakina.ui.nav

import kotlinx.serialization.Serializable

@Serializable data object TodayRoute
@Serializable data object HabitsRoute
@Serializable data object StatsRoute
@Serializable data object BooksRoute
@Serializable data object MoreRoute
@Serializable data object SettingsRoute
@Serializable data object PrayerRemindersRoute
@Serializable data object NaflRemindersRoute
@Serializable data class HabitDetailRoute(val activityId: Long)

/**
 * The task and habit editor. [activityId] 0 = new; [date] is the ISO day being edited; prefill fields come from Quick
 * add; [habit] opens a new one as a habit (from the Habits tab).
 */
@Serializable
data class EntryRoute(
    val activityId: Long = 0,
    val date: String? = null,
    val prefillText: String? = null,
    val habit: Boolean = false,
)
