package uz.sakina.ui.today

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import org.junit.Test
import uz.sakina.planner.Activity
import uz.sakina.planner.Anchor
import uz.sakina.planner.Category
import uz.sakina.planner.DayPlan
import uz.sakina.planner.PlannedTask
import uz.sakina.planner.PrayerBlock
import uz.sakina.planner.RecurrenceRule
import uz.sakina.prayer.Prayer

class ReorderTest {
    private val day = LocalDate.of(2026, 10, 13)
    private fun task(id: Long, anchor: Anchor = Anchor.AfterPrayer(Prayer.ISHA)) = PlannedTask(
        Activity(id, "t$id", Category.SPIRITUAL, anchor, 30, RecurrenceRule.Daily, day, null, 0, Instant.EPOCH), day, null, null,
    )
    private fun plan(vararg ids: Long) = DayPlan(day, listOf(PrayerBlock(Prayer.ISHA, null, ids.map { task(it) } + task(99, Anchor.Fixed(1300)))), emptyList())

    @Test fun localOrderIsKeptUntilTheStoredPlanMatchesIt() {
        val local = mapOf(Prayer.ISHA to listOf(2L, 1L))
        assertThat(settledReorders(local, plan(1, 2))).isEmpty() // database not updated yet: keep showing 2, 1
        assertThat(settledReorders(local, plan(2, 1))).containsExactly(Prayer.ISHA) // now it matches: drop the local copy
    }

    @Test fun aBlockThatNoLongerExistsIsSettled() {
        val local = mapOf(Prayer.FAJR to listOf(5L))
        assertThat(settledReorders(local, plan(1, 2))).containsExactly(Prayer.FAJR)
    }
}
