package so.mindful.qazo

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import so.mindful.qazo.data.QazoStats
import so.mindful.qazo.data.Recalc
import so.mindful.testing.TestEnv

@RunWith(AndroidJUnit4::class)
class QazoRepositoryTest {
    private val env = TestEnv()
    private val repo = env.qazo
    private val today = LocalDate.of(2026, 10, 13)
    private val man = QazoProfile(birthDate = LocalDate.of(2000, 1, 1), gender = Gender.MALE, pubertyAge = 15, startAge = 20)

    @After fun tearDown() = env.close()

    private suspend fun state() = repo.observe().first()
    private suspend fun remaining(p: QazoPrayer) = state().counts.single { it.prayer == p }.remaining

    @Test fun nothingIsTrackedUntilStarted() = runBlocking {
        assertThat(state().started).isFalse()
        assertThat(state().totalRemaining).isEqualTo(0)
    }

    @Test fun savingAProfileFillsEveryCounterFromTheEstimate() = runBlocking {
        repo.saveProfile(man, emptyList(), Recalc.KEEP_PROGRESS, today)
        val s = state()
        assertThat(s.started).isTrue()
        assertThat(s.counts.map { it.prayer }).containsExactlyElementsIn(QazoPrayer.entries).inOrder()
        assertThat(s.counts.map { it.remaining }.distinct()).containsExactly(1826)
        assertThat(s.totalRemaining).isEqualTo(1826 * 6)
    }

    @Test fun leavingOutWitrHidesItsCounter() = runBlocking {
        repo.saveProfile(man.copy(includeWitr = false), emptyList(), Recalc.KEEP_PROGRESS, today)
        assertThat(state().counts.map { it.prayer }).doesNotContain(QazoPrayer.WITR)
        assertThat(state().totalRemaining).isEqualTo(1826 * 5)
    }

    @Test fun anInvalidProfileChangesNothing() = runBlocking {
        val result = repo.saveProfile(man.copy(startAge = 10), emptyList(), Recalc.KEEP_PROGRESS, today)
        assertThat(result).isInstanceOf(QazoEstimateResult.Invalid::class.java)
        assertThat(state().started).isFalse()
    }

    @Test fun makingUpAddingAndUndoing() = runBlocking {
        repo.startManual()
        repo.setRemaining(QazoPrayer.FAJR, 10)
        val id = repo.madeUp(QazoPrayer.FAJR, env.now)!!
        repo.madeUp(QazoPrayer.FAJR, env.now)
        repo.addMissed(QazoPrayer.FAJR, 3, env.now)
        assertThat(remaining(QazoPrayer.FAJR)).isEqualTo(11)
        assertThat(state().totalMadeUp).isEqualTo(2)
        repo.undo(id)
        assertThat(remaining(QazoPrayer.FAJR)).isEqualTo(12)
    }

    @Test fun nothingCanBeMadeUpBelowZero() = runBlocking {
        repo.startManual()
        assertThat(repo.madeUp(QazoPrayer.ASR, env.now)).isNull()
        assertThat(remaining(QazoPrayer.ASR)).isEqualTo(0)
        assertThat(state().totalMadeUp).isEqualTo(0)
    }

    @Test fun settingACounterMakesItExactlyThatEvenWithHistory() = runBlocking {
        repo.startManual()
        repo.setRemaining(QazoPrayer.ISHA, 50)
        repeat(5) { repo.madeUp(QazoPrayer.ISHA, env.now) }
        repo.setRemaining(QazoPrayer.ISHA, 100)
        assertThat(remaining(QazoPrayer.ISHA)).isEqualTo(100)
        assertThat(state().totalMadeUp).isEqualTo(5) // history kept
    }

    @Test fun recalculatingCanKeepProgressStartOverOrKeepTheCounts() = runBlocking {
        repo.saveProfile(man, emptyList(), Recalc.KEEP_PROGRESS, today)
        repeat(30) { repo.madeUp(QazoPrayer.FAJR, env.now) }
        val older = man.copy(startAge = 21) // one more year: 2020 has 366 days

        repo.saveProfile(older, emptyList(), Recalc.KEEP_COUNTS, today)
        assertThat(remaining(QazoPrayer.FAJR)).isEqualTo(1826 - 30)

        repo.saveProfile(older, emptyList(), Recalc.KEEP_PROGRESS, today)
        assertThat(remaining(QazoPrayer.FAJR)).isEqualTo(1826 + 366 - 30)
        assertThat(remaining(QazoPrayer.DHUHR)).isEqualTo(1826 + 366)

        repo.saveProfile(older, emptyList(), Recalc.FULL, today)
        assertThat(remaining(QazoPrayer.FAJR)).isEqualTo(1826 + 366)
        assertThat(state().totalMadeUp).isEqualTo(0)
    }

    @Test fun periodsAreSavedWithTheProfile() = runBlocking {
        val prayed = QazoPeriod(kind = PeriodKind.PRAYED, start = LocalDate.parse("2016-01-01"), end = LocalDate.parse("2016-01-10"))
        repo.saveProfile(man, listOf(prayed), Recalc.KEEP_PROGRESS, today)
        assertThat(state().periods.map { it.copy(id = 0) }).containsExactly(prayed)
        assertThat(remaining(QazoPrayer.FAJR)).isEqualTo(1816)
    }

    @Test fun dailyGoalIsKeptInRange() = runBlocking {
        repo.startManual()
        repo.setDailyGoal(80)
        assertThat(state().profile.dailyGoal).isEqualTo(50)
        repo.setDailyGoal(0)
        assertThat(state().profile.dailyGoal).isEqualTo(1)
    }

    @Test fun progressIsCountedPerLocalDay() = runBlocking {
        repo.startManual()
        repo.setRemaining(QazoPrayer.FAJR, 100)
        val yesterday = env.now.minusSeconds(24 * 3600)
        repeat(3) { repo.madeUp(QazoPrayer.FAJR, yesterday) }
        repeat(2) { repo.madeUp(QazoPrayer.FAJR, env.now) }
        repo.addMissed(QazoPrayer.FAJR, 4, env.now) // adding isn't progress
        val days = QazoStats.madeUpPerDay(repo.observeLogSince(today.minusDays(6), env.zone).first(), env.zone, today, 7)
        assertThat(days.last()).isEqualTo(today to 2)
        assertThat(days[5]).isEqualTo(today.minusDays(1) to 3)
        assertThat(days).hasSize(7)
    }

    @Test fun remindersAndReset() = runBlocking {
        repo.startManual()
        val id = repo.addReminder(21 * 60)
        repo.addReminder(6 * 60)
        repo.setReminderEnabled(id, false)
        val reminders = repo.observeReminders().first()
        assertThat(reminders.map { it.minuteOfDay }).containsExactly(6 * 60, 21 * 60).inOrder()
        assertThat(reminders.single { it.id == id }.enabled).isFalse()

        repo.reset()
        assertThat(state().started).isFalse()
        assertThat(repo.observeReminders().first()).isEmpty()
    }

    @Test fun hidingWitrKeepsItsCounterForLater() = runBlocking {
        repo.saveProfile(man, emptyList(), Recalc.KEEP_PROGRESS, today)
        repo.saveProfileFlags(state().profile.copy(includeWitr = false))
        assertThat(state().counts.map { it.prayer }).doesNotContain(QazoPrayer.WITR)
        repo.saveProfileFlags(state().profile.copy(includeWitr = true))
        assertThat(remaining(QazoPrayer.WITR)).isEqualTo(1826)
    }
}
