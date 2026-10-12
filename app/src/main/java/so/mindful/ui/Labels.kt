package so.mindful.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import so.mindful.R
import so.mindful.planner.Category
import so.mindful.planner.IntervalUnit
import so.mindful.planner.RecurrenceRule
import so.mindful.prayer.HijriDate
import so.mindful.prayer.Prayer

private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")

fun clock(instant: Instant, zone: ZoneId): String = CLOCK.format(instant.atZone(zone))

fun clock(minuteOfDay: Int): String = "%02d:%02d".format(minuteOfDay / 60, minuteOfDay % 60)

@Composable
fun prayerName(p: Prayer): String = stringResource(
    when (p) {
        Prayer.FAJR -> R.string.prayer_fajr
        Prayer.SUNRISE -> R.string.prayer_sunrise
        Prayer.DHUHR -> R.string.prayer_dhuhr
        Prayer.ASR -> R.string.prayer_asr
        Prayer.MAGHRIB -> R.string.prayer_maghrib
        Prayer.ISHA -> R.string.prayer_isha
    },
)

@Composable
fun prayerShort(p: Prayer): String = stringResource(
    when (p) {
        Prayer.FAJR -> R.string.prayer_short_fajr
        Prayer.SUNRISE -> R.string.prayer_short_sunrise
        Prayer.DHUHR -> R.string.prayer_short_dhuhr
        Prayer.ASR -> R.string.prayer_short_asr
        Prayer.MAGHRIB -> R.string.prayer_short_maghrib
        Prayer.ISHA -> R.string.prayer_short_isha
    },
)

@Composable
fun categoryName(c: Category): String = stringResource(
    when (c) {
        Category.PHYSICAL -> R.string.cat_physical
        Category.SOCIAL -> R.string.cat_social
        Category.FINANCIAL -> R.string.cat_financial
        Category.EDUCATIONAL -> R.string.cat_educational
        Category.SPIRITUAL -> R.string.cat_spiritual
    },
)

@Composable
fun durationText(minutes: Int): String = when {
    minutes < 60 -> stringResource(R.string.duration_min, minutes)
    minutes % 60 == 0 -> stringResource(R.string.duration_h, minutes / 60)
    else -> stringResource(R.string.duration_hm, minutes / 60, minutes % 60)
}

/** ISO weekday (1 = Monday) to a short name. */
@Composable
fun weekdayShort(iso: Int): String = stringArrayResource(R.array.weekdays_short)[iso - 1]

@Composable
fun repeatText(rule: RecurrenceRule): String? = when (rule) {
    is RecurrenceRule.Once -> null
    RecurrenceRule.Daily -> stringResource(R.string.repeat_daily)
    RecurrenceRule.Weekdays -> stringResource(R.string.repeat_weekdays)
    is RecurrenceRule.Weekly -> {
        // Week starts on Saturday, as in the original app.
        val order = listOf(6, 7, 1, 2, 3, 4, 5)
        val names = stringArrayResource(R.array.weekdays_short)
        stringResource(R.string.repeat_weekly_on, order.filter { it in rule.days }.joinToString(" ") { names[it - 1] })
    }
    is RecurrenceRule.MonthlyDate -> stringResource(R.string.repeat_monthly_on, rule.dayOfMonth)
    is RecurrenceRule.MonthlyFirstWeekday -> stringResource(R.string.repeat_monthly_first, weekdayShort(rule.weekday))
    RecurrenceRule.MonthlyLastDay -> stringResource(R.string.repeat_monthly_last)
    is RecurrenceRule.EveryN -> stringResource(
        if (rule.unit == IntervalUnit.DAYS) R.string.repeat_every_n_days else R.string.repeat_every_n_weeks,
        rule.n,
    )
}

@Composable
fun hijriMonth(h: HijriDate): String = stringArrayResource(R.array.hijri_months)[h.month - 1]
