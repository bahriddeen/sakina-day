package uz.sakina.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor
import java.util.Locale
import uz.sakina.R
import uz.sakina.planner.Category
import uz.sakina.planner.IntervalUnit
import uz.sakina.planner.RecurrenceRule
import uz.sakina.planner.uzbekToNewAlphabet
import uz.sakina.prayer.HijriDate
import uz.sakina.prayer.Prayer

private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")

fun clock(instant: Instant, zone: ZoneId): String = CLOCK.format(instant.atZone(zone))

fun clock(minuteOfDay: Int): String = "%02d:%02d".format(minuteOfDay / 60, minuteOfDay % 60)

/** Text Android supplies (date and place names), in the app's alphabet when the app is in Uzbek. */
fun inAppAlphabet(text: String, locale: Locale = Locale.getDefault()): String =
    if (locale.language == "uz") uzbekToNewAlphabet(text) else text

/** [value] with its month and weekday names in [locale]; use it for every date shown that has words in it. */
fun DateTimeFormatter.formatUi(value: TemporalAccessor, locale: Locale = Locale.getDefault()): String =
    inAppAlphabet(withLocale(locale).format(value), locale)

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
        val order = uz.sakina.planner.weekOrder(LocalWeekStart.current)
        val names = stringArrayResource(R.array.weekdays_short)
        stringResource(R.string.repeat_weekly_on, order.filter { it in rule.days }.joinToString(" ") { names[it - 1] })
    }
    is RecurrenceRule.MonthlyDate -> stringResource(R.string.repeat_monthly_on, rule.dayOfMonth)
    is RecurrenceRule.MonthlyFirstWeekday -> stringResource(R.string.repeat_monthly_first, weekdayShort(rule.weekday))
    RecurrenceRule.MonthlyLastDay -> stringResource(R.string.repeat_monthly_last)
    is RecurrenceRule.EveryN -> pluralStringResource(
        if (rule.unit == IntervalUnit.DAYS) R.plurals.repeat_every_n_days else R.plurals.repeat_every_n_weeks,
        rule.n,
        rule.n,
    )
}

@Composable
fun hijriMonth(h: HijriDate): String = stringArrayResource(R.array.hijri_months)[h.month - 1]
