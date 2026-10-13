package so.mindful.qazo

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.Test

class QazoEstimatorTest {
    private val today = LocalDate.of(2026, 10, 13)
    private val man = QazoProfile(birthDate = LocalDate.of(2000, 1, 1), gender = Gender.MALE, pubertyAge = 15, startAge = 20)
    private val woman = man.copy(gender = Gender.FEMALE, avgHayzDays = 7)
    private fun d(s: String) = LocalDate.parse(s)
    private fun ok(p: QazoProfile, periods: List<QazoPeriod> = emptyList()) =
        (QazoEstimator.estimate(p, periods, today) as QazoEstimateResult.Ok).estimate

    @Test fun countsEveryDayFromPubertyUntilRegularPrayerForSixPrayers() {
        val e = ok(man)
        assertThat(e.from).isEqualTo(d("2015-01-01"))
        assertThat(e.until).isEqualTo(d("2020-01-01"))
        assertThat(e.days).isEqualTo(1826) // 2015–2019, one leap year
        assertThat(e.perPrayer).isEqualTo(1826)
        assertThat(e.prayers).containsExactlyElementsIn(QazoPrayer.entries).inOrder()
        assertThat(e.total).isEqualTo(1826 * 6)
    }

    @Test fun witrCanBeLeftOut() {
        val e = ok(man.copy(includeWitr = false))
        assertThat(e.prayers).doesNotContain(QazoPrayer.WITR)
        assertThat(e.total).isEqualTo(1826 * 5)
    }

    @Test fun prayedPeriodsAreSubtractedOnlyInsideTheWindowAndOverlapsCountOnce() {
        val e = ok(
            man,
            listOf(
                QazoPeriod(kind = PeriodKind.PRAYED, start = d("2014-06-01"), end = d("2015-01-10")), // 10 days inside
                QazoPeriod(kind = PeriodKind.PRAYED, start = d("2015-01-05"), end = d("2015-01-20")), // 10 new days
            ),
        )
        assertThat(e.prayedDays).isEqualTo(20)
        assertThat(e.perPrayer).isEqualTo(1806)
    }

    @Test fun womenSubtractTheirAverageHayzDaysPerThirtyDays() {
        val e = ok(woman)
        assertThat(e.averageHayzDays).isEqualTo(426) // 1826 × 7 / 30 = 426.07
        assertThat(e.perPrayer).isEqualTo(1826 - 426)
    }

    @Test fun nifasIsAtMostFortyDaysAndHayzAverageSkipsDatedDays() {
        val e = ok(woman, listOf(QazoPeriod(kind = PeriodKind.NIFAS, start = d("2018-03-01"), end = d("2018-04-19")))) // 50 days
        assertThat(e.datedHayzNifasDays).isEqualTo(40)
        assertThat(e.notes).contains(QazoNote.NIFAS_CLAMPED)
        assertThat(e.averageHayzDays).isEqualTo(417) // (1826 − 40) × 7 / 30 = 416.7
        assertThat(e.perPrayer).isEqualTo(1826 - 40 - 417)
    }

    @Test fun hayzPeriodsShorterThanThreeDaysAreIstihadaAndLongerOnesStopAtTen() {
        val e = ok(
            woman.copy(avgHayzDays = null),
            listOf(
                QazoPeriod(kind = PeriodKind.HAYZ, start = d("2016-05-01"), end = d("2016-05-02")), // 2 days: not hayz
                QazoPeriod(kind = PeriodKind.HAYZ, start = d("2016-06-01"), end = d("2016-06-12")), // 12 days → 10
            ),
        )
        assertThat(e.datedHayzNifasDays).isEqualTo(10)
        assertThat(e.notes).containsAtLeast(QazoNote.HAYZ_PERIOD_TOO_SHORT, QazoNote.HAYZ_PERIOD_CLAMPED, QazoNote.HAYZ_AVERAGE_NOT_SET)
        assertThat(e.averageHayzDays).isEqualTo(0)
    }

    @Test fun averageHayzIsKeptBetweenThreeAndTenDays() {
        assertThat(ok(woman.copy(avgHayzDays = 12)).notes).contains(QazoNote.HAYZ_AVERAGE_CLAMPED)
        assertThat(ok(woman.copy(avgHayzDays = 12)).averageHayzDays).isEqualTo(ok(woman.copy(avgHayzDays = 10)).averageHayzDays)
        assertThat(ok(woman.copy(avgHayzDays = 1)).averageHayzDays).isEqualTo(ok(woman.copy(avgHayzDays = 3)).averageHayzDays)
    }

    @Test fun menIgnoreHayzAndNifas() {
        val e = ok(man.copy(avgHayzDays = 7), listOf(QazoPeriod(kind = PeriodKind.NIFAS, start = d("2018-03-01"), end = d("2018-03-30"))))
        assertThat(e.averageHayzDays).isEqualTo(0)
        assertThat(e.datedHayzNifasDays).isEqualTo(0)
        assertThat(e.perPrayer).isEqualTo(1826)
    }

    @Test fun notYetPrayingRegularlyCountsUntilToday() {
        val e = ok(man.copy(startAge = 40))
        assertThat(e.until).isEqualTo(today)
        assertThat(e.notes).contains(QazoNote.COUNTED_UNTIL_TODAY)
    }

    @Test fun profileProblemsAreReportedInsteadOfGuessed() {
        fun issues(p: QazoProfile) = (QazoEstimator.estimate(p, emptyList(), today) as QazoEstimateResult.Invalid).issues
        assertThat(issues(man.copy(pubertyAge = 8))).contains(QazoIssue.PUBERTY_AGE_OUT_OF_RANGE)
        assertThat(issues(man.copy(pubertyAge = 19))).contains(QazoIssue.PUBERTY_AGE_OUT_OF_RANGE)
        assertThat(issues(man.copy(startAge = 14))).contains(QazoIssue.START_BEFORE_PUBERTY)
        assertThat(issues(man.copy(birthDate = null))).contains(QazoIssue.MISSING_BIRTH_DATE)
        assertThat(issues(man.copy(gender = null))).contains(QazoIssue.MISSING_GENDER)
        assertThat(issues(man.copy(birthDate = d("2027-01-01")))).contains(QazoIssue.BIRTH_DATE_IN_FUTURE)
    }

    @Test fun startingAtPubertyMeansNothingMissed() {
        assertThat(ok(man.copy(startAge = 15)).total).isEqualTo(0)
    }

    @Test fun remainingFinishDateAndRecalculation() {
        assertThat(QazoMath.remaining(baseline = 100, added = 5, madeUp = 30)).isEqualTo(75)
        assertThat(QazoMath.remaining(baseline = 10, added = 0, madeUp = 30)).isEqualTo(0)
        // 12 left at 5 a day: today, tomorrow and the day after.
        assertThat(QazoMath.finishDate(12, 5, today)).isEqualTo(today.plusDays(2))
        assertThat(QazoMath.finishDate(5, 5, today)).isEqualTo(today)
        assertThat(QazoMath.finishDate(0, 5, today)).isNull()
        // Setting a counter directly: the baseline absorbs what's logged, so remaining becomes exactly that.
        assertThat(QazoMath.baselineFor(remaining = 40, added = 5, madeUp = 30)).isEqualTo(65)
    }
}
