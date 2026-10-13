package so.mindful.ui.today

import so.mindful.planner.Anchor
import so.mindful.planner.DayPlan
import so.mindful.prayer.Prayer

/**
 * Prayers whose dragged order is now reflected by the stored plan (or whose block is gone), so the
 * temporary on-screen order can be dropped without the list flashing back to the old order.
 */
fun settledReorders(local: Map<Prayer, List<Long>>, plan: DayPlan): Set<Prayer> =
    local.filter { (prayer, order) ->
        val block = plan.blocks.firstOrNull { it.prayer == prayer } ?: return@filter true
        block.tasks.filter { it.activity.anchor is Anchor.AfterPrayer }.map { it.activity.id } == order
    }.keys
