package so.mindful.planner.parse

import java.time.LocalDate
import so.mindful.planner.Anchor
import so.mindful.planner.Category
import so.mindful.planner.CategoryClassifier
import so.mindful.planner.RecurrenceRule
import so.mindful.prayer.Prayer

data class QuickAddContext(
    val today: LocalDate,
    val nextPrayer: Prayer?,
    val lastDurationFor: (String) -> Int?,
    val lastCategoryFor: (String) -> Category?,
)

data class Draft(
    val title: String,
    val category: Category,
    val anchor: Anchor,
    val durationMin: Int,
    val rule: RecurrenceRule,
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
)

class QuickAddResolver(private val classifier: CategoryClassifier) {

    fun resolve(parse: ParseResult, ctx: QuickAddContext): Draft? {
        val title = parse.title.trim()
        if (title.isEmpty()) return null
        val anchor = parse.minuteOfDay?.let { Anchor.Fixed(it) }
            ?: parse.prayer?.let { Anchor.AfterPrayer(it) }
            ?: Anchor.AfterPrayer(ctx.nextPrayer ?: Prayer.FAJR)
        val startDate = parse.date ?: ctx.today
        return Draft(
            title = title,
            category = parse.category
                ?: classifier.classify(title)
                ?: ctx.lastCategoryFor(title)
                ?: Category.SPIRITUAL,
            anchor = anchor,
            durationMin = parse.durationMin ?: ctx.lastDurationFor(title) ?: DEFAULT_DURATION_MIN,
            rule = parse.rule ?: RecurrenceRule.Once(startDate),
            startDate = startDate,
            endDate = parse.endDate?.takeIf { parse.rule != null && it >= startDate },
        )
    }

    companion object {
        const val DEFAULT_DURATION_MIN = 30
    }
}
