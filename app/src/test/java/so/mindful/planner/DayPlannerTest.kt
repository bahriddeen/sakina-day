package so.mindful.planner

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Test
import so.mindful.prayer.DaySchedule
import so.mindful.prayer.Prayer

class DayPlannerTest {
    private val zone = ZoneId.of("Asia/Tashkent")
    private val oct12 = LocalDate.of(2026, 10, 12)
    private val oct13 = LocalDate.of(2026, 10, 13) // Tuesday
    private fun at(date: LocalDate, hhmm: String, z: ZoneId = zone): Instant =
        LocalDateTime.parse("${date}T$hhmm").atZone(z).toInstant()

    private val schedule = DaySchedule(
        day = oct13,
        start = at(oct13, "00:00"),
        end = at(oct13.plusDays(1), "00:00"),
        times = mapOf(
            Prayer.FAJR to at(oct13, "05:16"),
            Prayer.SUNRISE to at(oct13, "06:32"),
            Prayer.DHUHR to at(oct13, "12:10"),
            Prayer.ASR to at(oct13, "16:02"),
            Prayer.MAGHRIB to at(oct13, "17:46"),
            Prayer.ISHA to at(oct13, "19:01"),
        ),
    )

    private fun activity(
        id: Long, title: String, anchor: Anchor, duration: Int, sort: Int = 0,
        rule: RecurrenceRule = RecurrenceRule.Daily,
    ) = Activity(id, title, Category.SPIRITUAL, anchor, duration, rule, LocalDate.of(2026, 1, 1), null, sort, Instant.EPOCH)

    private val dhikr = activity(1, "Night Dhikr", Anchor.AfterPrayer(Prayer.ISHA), 30, sort = 0)
    private val gym = activity(2, "Gym", Anchor.AfterPrayer(Prayer.ISHA), 90, sort = 1)

    private fun DayPlan.block(p: Prayer) = blocks.single { it.prayer == p }

    @Test
    fun blocksFollowIslamicDayOrder() {
        val plan = DayPlanner.plan(oct13, schedule, zone, emptyList(), emptyList())
        assertThat(plan.blocks.map { it.prayer }).containsExactly(
            Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA,
        ).inOrder()
        assertThat(plan.block(Prayer.ISHA).time).isEqualTo(at(oct13, "19:01"))
    }

    @Test
    fun anchoredTasksChainTwentyThenTenMinutes() {
        val tasks = DayPlanner.plan(oct13, schedule, zone, listOf(gym, dhikr), emptyList()).block(Prayer.ISHA).tasks
        assertThat(tasks.map { it.activity.title }).containsExactly("Night Dhikr", "Gym").inOrder()
        assertThat(tasks[0].start).isEqualTo(at(oct13, "19:21"))
        assertThat(tasks[1].start).isEqualTo(at(oct13, "20:01"))
        assertThat(tasks[1].end).isEqualTo(at(oct13, "21:31"))
    }

    @Test
    fun sortOrderOverrideReordersOnlyThatDay() {
        val overrides = listOf(
            OccurrenceOverride(gym.id, oct13, sortOrderOverride = 0),
            OccurrenceOverride(dhikr.id, oct13, sortOrderOverride = 1),
        )
        val tasks = DayPlanner.plan(oct13, schedule, zone, listOf(dhikr, gym), overrides).block(Prayer.ISHA).tasks
        assertThat(tasks.map { it.activity.title }).containsExactly("Gym", "Night Dhikr").inOrder()
        assertThat(tasks[1].start).isEqualTo(at(oct13, "21:01"))
    }

    @Test
    fun fixedTasksLandInThePeriodTheyFallIn() {
        val evening = activity(3, "Call", Anchor.Fixed(20 * 60), 15)
        val morning = activity(4, "Walk", Anchor.Fixed(8 * 60), 30)
        val noon = activity(5, "Lunch", Anchor.Fixed(12 * 60 + 30), 30)
        val plan = DayPlanner.plan(oct13, schedule, zone, listOf(evening, morning, noon), emptyList())
        assertThat(plan.block(Prayer.ISHA).tasks.single().start).isEqualTo(at(oct13, "20:00"))
        assertThat(plan.block(Prayer.FAJR).tasks.single().start).isEqualTo(at(oct13, "08:00"))
        assertThat(plan.block(Prayer.DHUHR).tasks.single().start).isEqualTo(at(oct13, "12:30"))
    }

    @Test
    fun tasksBeforeFajrFormTheNightGroup() {
        val tahajjud = activity(9, "Tahajjud", Anchor.Fixed(3 * 60), 30)
        val plan = DayPlanner.plan(oct13, schedule, zone, listOf(tahajjud), emptyList())
        assertThat(plan.blocks.flatMap { it.tasks }).isEmpty()
        assertThat(plan.looseTasks.single().start).isEqualTo(at(oct13, "03:00"))
    }

    @Test
    fun skippedIsHiddenAndDoneIsCarried() {
        val overrides = listOf(
            OccurrenceOverride(dhikr.id, oct13, status = OccurrenceStatus.SKIPPED),
            OccurrenceOverride(gym.id, oct13, status = OccurrenceStatus.DONE),
        )
        val tasks = DayPlanner.plan(oct13, schedule, zone, listOf(dhikr, gym), overrides).block(Prayer.ISHA).tasks
        assertThat(tasks.map { it.activity.id }).containsExactly(gym.id)
        assertThat(tasks.single().isDone).isTrue()
        assertThat(tasks.single().start).isEqualTo(at(oct13, "19:21"))
    }

    @Test
    fun activitiesNotOccurringAreExcluded() {
        val tuesdaysOnly = activity(6, "Class", Anchor.AfterPrayer(Prayer.DHUHR), 60, rule = RecurrenceRule.Weekly(setOf(2)))
        assertThat(DayPlanner.plan(oct13, schedule, zone, listOf(tuesdaysOnly), emptyList()).block(Prayer.DHUHR).tasks).hasSize(1)
        val wed = DayPlanner.plan(oct13.plusDays(1), null, zone, listOf(tuesdaysOnly), emptyList())
        assertThat(wed.blocks.flatMap { it.tasks }).isEmpty()
    }

    @Test
    fun movedOccurrenceAppearsOnItsNewDate() {
        val overrides = listOf(OccurrenceOverride(dhikr.id, oct13, movedToDate = oct13.plusDays(1)))
        val today = DayPlanner.plan(oct13, schedule, zone, listOf(dhikr), overrides)
        assertThat(today.blocks.flatMap { it.tasks }).isEmpty()
        val tomorrow = DayPlanner.plan(oct13.plusDays(1), null, zone, listOf(activity(1, "Night Dhikr", Anchor.AfterPrayer(Prayer.ISHA), 30, rule = RecurrenceRule.Once(oct13))), overrides)
        assertThat(tomorrow.blocks.flatMap { it.tasks }.map { it.activity.id }).containsExactly(dhikr.id)
    }

    @Test
    fun withoutScheduleAnchoredTasksHaveNoTimeAndFixedAreLoose() {
        val fixed = activity(7, "Standup", Anchor.Fixed(9 * 60), 15)
        val plan = DayPlanner.plan(oct13, null, zone, listOf(dhikr, fixed), emptyList())
        assertThat(plan.blocks.all { it.time == null }).isTrue()
        assertThat(plan.block(Prayer.ISHA).tasks.single().start).isNull()
        assertThat(plan.looseTasks.single().start).isEqualTo(at(oct13, "09:00"))
    }

    @Test
    fun fixedTaskKeepsWallClockOnDstDay() {
        val london = ZoneId.of("Europe/London")
        val dst = LocalDate.of(2026, 10, 25) // clocks go back at 02:00
        val londonSchedule = DaySchedule(
            day = dst,
            start = dst.atStartOfDay(london).toInstant(),
            end = dst.plusDays(1).atStartOfDay(london).toInstant(),
            times = mapOf(
                Prayer.FAJR to at(dst, "05:20", london),
                Prayer.SUNRISE to at(dst, "06:55", london),
                Prayer.DHUHR to at(dst, "11:50", london),
                Prayer.ASR to at(dst, "14:30", london),
                Prayer.MAGHRIB to at(dst, "16:45", london),
                Prayer.ISHA to at(dst, "18:20", london),
            ),
        )
        val walk = activity(8, "Walk", Anchor.Fixed(8 * 60), 30)
        val task = DayPlanner.plan(dst, londonSchedule, london, listOf(walk), emptyList()).block(Prayer.FAJR).tasks.single()
        assertThat(task.start!!.atZone(london).toLocalTime()).isEqualTo(LocalTime.of(8, 0))
    }

    @Test
    fun quitHabitsNeverAppearOnToday() {
        val smoking = activity(9, "No smoking", Anchor.AfterPrayer(Prayer.ISHA), 0).copy(kind = HabitKind.QUIT)
        val plan = DayPlanner.plan(oct13, schedule, zone, listOf(dhikr, smoking), emptyList())
        assertThat(plan.block(Prayer.ISHA).tasks.map { it.activity.id }).containsExactly(1L)
    }
}
