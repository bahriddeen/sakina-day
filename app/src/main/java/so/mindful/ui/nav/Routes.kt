package so.mindful.ui.nav

import kotlinx.serialization.Serializable

@Serializable data object TodayRoute
@Serializable data object HabitsRoute
@Serializable data object StatsRoute
@Serializable data object BooksRoute
@Serializable data object MoreRoute
@Serializable data object SettingsRoute
@Serializable data object PrayerRemindersRoute
@Serializable data class HabitDetailRoute(val activityId: Long)

/** Entry editor. [activityId] 0 = new; [date] is the ISO day being edited; prefill fields come from Quick add. */
@Serializable
data class EntryRoute(
    val activityId: Long = 0,
    val date: String? = null,
    val prefillText: String? = null,
)
