package so.mindful.planner

import com.google.common.truth.Truth.assertThat
import java.time.DayOfWeek
import java.time.LocalDate
import org.junit.Test
import so.mindful.planner.parse.SmartAddParser

class WeekStartTest {
    private val tue = LocalDate.of(2026, 10, 13)
    private val sun = LocalDate.of(2026, 10, 18)

    @Test fun weekOrderRotatesFromTheChosenDay() {
        assertThat(weekOrder(DayOfWeek.MONDAY)).containsExactly(1, 2, 3, 4, 5, 6, 7).inOrder()
        assertThat(weekOrder(DayOfWeek.SUNDAY)).containsExactly(7, 1, 2, 3, 4, 5, 6).inOrder()
        assertThat(weekOrder(DayOfWeek.SATURDAY)).containsExactly(6, 7, 1, 2, 3, 4, 5).inOrder()
    }

    @Test fun startOfWeekFollowsTheSetting() {
        assertThat(tue.startOfWeek(DayOfWeek.MONDAY)).isEqualTo(LocalDate.of(2026, 10, 12))
        assertThat(tue.startOfWeek(DayOfWeek.SUNDAY)).isEqualTo(LocalDate.of(2026, 10, 11))
        assertThat(tue.startOfWeek(DayOfWeek.SATURDAY)).isEqualTo(LocalDate.of(2026, 10, 10))
        assertThat(sun.startOfWeek(DayOfWeek.SUNDAY)).isEqualTo(sun)
    }

    @Test fun quickAddNextWeekMeansTheStartOfNextWeek() {
        fun date(text: String, start: DayOfWeek, today: LocalDate) = SmartAddParser({ start }) { today }.parse(text).date
        // On a Sunday: with Monday weeks "next week" is tomorrow; with Sunday weeks it is a week away.
        assertThat(date("Gym next week", DayOfWeek.MONDAY, sun)).isEqualTo(LocalDate.of(2026, 10, 19))
        assertThat(date("Gym next week", DayOfWeek.SUNDAY, sun)).isEqualTo(LocalDate.of(2026, 10, 25))
        assertThat(date("Gym next tuesday", DayOfWeek.MONDAY, sun)).isEqualTo(LocalDate.of(2026, 10, 20))
        assertThat(date("Gym next tuesday", DayOfWeek.SUNDAY, sun)).isEqualTo(LocalDate.of(2026, 10, 27))
        assertThat(date("Gym next week", DayOfWeek.SATURDAY, tue)).isEqualTo(LocalDate.of(2026, 10, 17))
    }

    @Test fun habitWeekRingsUseTheChosenWeek() {
        val daily = Activity(1, "Read", Category.EDUCATIONAL, Anchor.Fixed(600), 20, RecurrenceRule.Daily, LocalDate.of(2026, 9, 1), null, 0, java.time.Instant.EPOCH)
        val done = setOf(LocalDate.of(2026, 10, 11)) // Sunday before
        // Monday weeks: the week is Mon 12–Sun 18, so Sunday the 11th doesn't count.
        assertThat(HabitAnalytics.weekProgress(daily, done, tue).done).isEqualTo(0)
        // Sunday weeks: the week is Sun 11–Sat 17.
        assertThat(HabitAnalytics.weekProgress(daily, done, tue, weekStart = DayOfWeek.SUNDAY).done).isEqualTo(1)
    }

    @Test fun calendarLeadingBlanksFollowTheWeekStart() {
        val oct1 = LocalDate.of(2026, 10, 1) // Thursday
        assertThat(calendarLead(oct1, DayOfWeek.MONDAY)).isEqualTo(3)
        assertThat(calendarLead(oct1, DayOfWeek.SUNDAY)).isEqualTo(4)
        assertThat(calendarLead(oct1, DayOfWeek.SATURDAY)).isEqualTo(5)
    }
}
