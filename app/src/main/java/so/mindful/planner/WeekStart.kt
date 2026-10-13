package so.mindful.planner

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** The first day of the week containing this date, for a week starting on [first]. */
fun LocalDate.startOfWeek(first: DayOfWeek): LocalDate = with(TemporalAdjusters.previousOrSame(first))

/** ISO day numbers (1 = Monday … 7 = Sunday) in display order for a week starting on [first]. */
fun weekOrder(first: DayOfWeek): List<Int> = (0..6).map { (first.value - 1 + it) % 7 + 1 }

/** Empty cells before the 1st in a month grid whose columns start on [first]. */
fun calendarLead(firstOfMonth: LocalDate, first: DayOfWeek): Int = (firstOfMonth.dayOfWeek.value - first.value + 7) % 7
