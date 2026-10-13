package so.mindful.planner.parse

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.Test
import so.mindful.planner.Anchor
import so.mindful.planner.Category
import so.mindful.planner.CategoryClassifier
import so.mindful.planner.RecurrenceRule
import so.mindful.prayer.Prayer

class QuickAddResolverTest {
    private val today = LocalDate.of(2026, 10, 13)
    private val parser = SmartAddParser { today }
    private val resolver = QuickAddResolver(CategoryClassifier.load())
    private val ctx = QuickAddContext(
        today = today,
        nextPrayer = Prayer.FAJR,
        lastDurationFor = { if (it.equals("Gym", ignoreCase = true)) 90 else null },
        lastCategoryFor = { if (it == "Xyzzy") Category.FINANCIAL else null },
    )
    private fun r(s: String) = resolver.resolve(parser.parse(s), ctx)

    @Test fun defaultsToNextPrayerOnceTodayAndThirtyMinutes() {
        val d = r("Zzz plan")!!
        assertThat(d.anchor).isEqualTo(Anchor.AfterPrayer(Prayer.FAJR))
        assertThat(d.rule).isEqualTo(RecurrenceRule.Once(today))
        assertThat(d.startDate).isEqualTo(today)
        assertThat(d.durationMin).isEqualTo(QuickAddResolver.DEFAULT_DURATION_MIN)
        assertThat(d.category).isEqualTo(Category.SPIRITUAL)
    }

    @Test fun fixedTimeBeatsPrayer() {
        assertThat(r("Call after isha at 21:00")!!.anchor).isEqualTo(Anchor.Fixed(21 * 60))
    }

    @Test fun reusesLastDurationForSameTitle() {
        assertThat(r("Gym")!!.durationMin).isEqualTo(90)
        assertThat(r("Gym 45 min")!!.durationMin).isEqualTo(45)
    }

    @Test fun categoryPrecedence() {
        assertThat(r("Gym #social")!!.category).isEqualTo(Category.SOCIAL)
        assertThat(r("Gym")!!.category).isEqualTo(Category.PHYSICAL)
        assertThat(r("Xyzzy")!!.category).isEqualTo(Category.FINANCIAL)
    }

    @Test fun dateBecomesStartAndOnceDate() {
        val d = r("Dentist tomorrow")!!
        assertThat(d.startDate).isEqualTo(today.plusDays(1))
        assertThat(d.rule).isEqualTo(RecurrenceRule.Once(today.plusDays(1)))
        val weekly = r("Gym every sat")!!
        assertThat(weekly.startDate).isEqualTo(today)
        assertThat(weekly.rule).isEqualTo(RecurrenceRule.Weekly(setOf(6)))
    }

    @Test fun blankTitleYieldsNoDraft() {
        assertThat(r("after isha 20 min")).isNull()
        assertThat(r("   ")).isNull()
    }

    @Test fun endDateAndStartingAreCarriedToTheDraft() {
        val d = r("Read daily until 31 oct")!!
        assertThat(d.endDate).isEqualTo(LocalDate.of(2026, 10, 31))
        assertThat(r("Gym every mon starting 2 nov")!!.startDate).isEqualTo(LocalDate.of(2026, 11, 2))
    }
}
