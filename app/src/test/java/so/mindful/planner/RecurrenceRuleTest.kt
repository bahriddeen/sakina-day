package so.mindful.planner

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.Test

class RecurrenceRuleTest {
    private fun d(s: String) = LocalDate.parse(s)
    private val start = d("2026-10-01") // a Thursday

    @Test
    fun onceOnlyOnItsDate() {
        val rule = RecurrenceRule.Once(start)
        assertThat(rule.occursOn(start, start, null)).isTrue()
        assertThat(rule.occursOn(d("2026-10-02"), start, null)).isFalse()
        assertThat(rule.isRepeating).isFalse()
    }

    @Test
    fun dailyRespectsStartAndEnd() {
        val rule = RecurrenceRule.Daily
        assertThat(rule.occursOn(d("2026-09-30"), start, null)).isFalse()
        assertThat(rule.occursOn(d("2026-10-05"), start, d("2026-10-05"))).isTrue()
        assertThat(rule.occursOn(d("2026-10-06"), start, d("2026-10-05"))).isFalse()
    }

    @Test
    fun weekdaysAreMondayToFriday() {
        val rule = RecurrenceRule.Weekdays
        assertThat(rule.occursOn(d("2026-10-02"), start, null)).isTrue()  // Fri
        assertThat(rule.occursOn(d("2026-10-03"), start, null)).isFalse() // Sat
        assertThat(rule.occursOn(d("2026-10-04"), start, null)).isFalse() // Sun
        assertThat(rule.occursOn(d("2026-10-05"), start, null)).isTrue()  // Mon
    }

    @Test
    fun weeklyMatchesChosenDays() {
        val rule = RecurrenceRule.Weekly(setOf(2, 4, 6, 7)) // Tue Thu Sat Sun
        assertThat(rule.occursOn(d("2026-10-01"), start, null)).isTrue()  // Thu
        assertThat(rule.occursOn(d("2026-10-02"), start, null)).isFalse() // Fri
        assertThat(rule.occursOn(d("2026-10-04"), start, null)).isTrue()  // Sun
        assertThat(rule.occursOn(d("2026-10-06"), start, null)).isTrue()  // Tue
    }

    @Test
    fun monthlyDateClampsToLastDayOfShortMonth() {
        val rule = RecurrenceRule.MonthlyDate(31)
        assertThat(rule.occursOn(d("2026-10-31"), start, null)).isTrue()
        assertThat(rule.occursOn(d("2026-11-30"), start, null)).isTrue()
        assertThat(rule.occursOn(d("2026-11-29"), start, null)).isFalse()
        assertThat(rule.occursOn(d("2027-02-28"), start, null)).isTrue()
    }

    @Test
    fun monthlyFirstWeekday() {
        val rule = RecurrenceRule.MonthlyFirstWeekday(5) // first Friday
        assertThat(rule.occursOn(d("2026-10-02"), start, null)).isTrue()
        assertThat(rule.occursOn(d("2026-10-09"), start, null)).isFalse()
        assertThat(rule.occursOn(d("2026-11-06"), start, null)).isTrue()
    }

    @Test
    fun monthlyLastDay() {
        val rule = RecurrenceRule.MonthlyLastDay
        assertThat(rule.occursOn(d("2026-10-31"), start, null)).isTrue()
        assertThat(rule.occursOn(d("2026-10-30"), start, null)).isFalse()
        assertThat(rule.occursOn(d("2026-11-30"), start, null)).isTrue()
    }

    @Test
    fun everyNWeeksCountsFromStart() {
        val rule = RecurrenceRule.EveryN(2, IntervalUnit.WEEKS)
        assertThat(rule.occursOn(d("2026-10-01"), start, null)).isTrue()
        assertThat(rule.occursOn(d("2026-10-08"), start, null)).isFalse()
        assertThat(rule.occursOn(d("2026-10-15"), start, null)).isTrue()
    }

    @Test
    fun everyNDays() {
        val rule = RecurrenceRule.EveryN(3, IntervalUnit.DAYS)
        assertThat(rule.occursOn(d("2026-10-04"), start, null)).isTrue()
        assertThat(rule.occursOn(d("2026-10-05"), start, null)).isFalse()
    }

    @Test
    fun nextOccurrenceAndCount() {
        val rule = RecurrenceRule.Weekly(setOf(1, 2, 3, 4, 5)) // Mon–Fri as explicit days
        assertThat(rule.nextOccurrence(d("2026-10-03"), start, null)).isEqualTo(d("2026-10-05"))
        assertThat(rule.countIn(d("2026-10-01"), d("2026-10-31"), start, null)).isEqualTo(22)
        assertThat(RecurrenceRule.Once(start).nextOccurrence(d("2026-10-02"), start, null)).isNull()
    }

    @Test
    fun jsonRoundTripForEveryRule() {
        val rules = listOf(
            RecurrenceRule.Once(start), RecurrenceRule.Daily, RecurrenceRule.Weekdays,
            RecurrenceRule.Weekly(setOf(6, 7)), RecurrenceRule.MonthlyDate(15),
            RecurrenceRule.MonthlyFirstWeekday(5), RecurrenceRule.MonthlyLastDay,
            RecurrenceRule.EveryN(2, IntervalUnit.WEEKS),
        )
        for (rule in rules) assertThat(RuleJson.decode(RuleJson.encode(rule))).isEqualTo(rule)
    }
}
