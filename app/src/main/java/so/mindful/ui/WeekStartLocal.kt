package so.mindful.ui

import androidx.compose.runtime.staticCompositionLocalOf
import java.time.DayOfWeek

/** The user's first day of the week (Settings › Week starts on), provided at the root for calendars and week rows. */
val LocalWeekStart = staticCompositionLocalOf { DayOfWeek.MONDAY }
