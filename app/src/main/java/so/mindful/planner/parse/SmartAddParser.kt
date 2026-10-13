package so.mindful.planner.parse

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt
import so.mindful.planner.Category
import so.mindful.planner.IntervalUnit
import so.mindful.planner.RecurrenceRule
import so.mindful.planner.normalizeApostrophes
import so.mindful.prayer.Prayer

enum class TokenKind { REPEAT, PRAYER, TIME, DURATION, DATE, CATEGORY }

data class Token(val kind: TokenKind, val range: IntRange, val text: String)

data class ParseResult(
    val title: String,
    val tokens: List<Token>,
    val date: LocalDate?,
    val prayer: Prayer?,
    val minuteOfDay: Int?,
    val durationMin: Int?,
    val rule: RecurrenceRule?,
    val category: Category?,
)

/**
 * Todoist-style parser for one line of English or Uzbek (Latin).
 * Each kind is recognised at most once; rules are tried in [RULES] order and the
 * first non-overlapping, non-disabled, valid match of a kind wins.
 */
class SmartAddParser(private val today: () -> LocalDate) {

    fun parse(input: String, disabled: Set<IntRange> = emptySet()): ParseResult {
        val text = normalizeApostrophes(input)
        val now = today()
        val accepted = mutableListOf<Accepted>()
        for (rule in RULES) {
            if (accepted.any { it.kind == rule.kind }) continue
            for (match in rule.regex.findAll(text)) {
                val range = match.range
                if (range in disabled) continue
                if (accepted.any { it.range.first <= range.last && range.first <= it.range.last }) continue
                val value = rule.build(match, now) ?: continue
                accepted += Accepted(rule.kind, range, value)
                break
            }
        }

        val date = accepted.firstValue<Value.Date>()?.date
        val spec = accepted.firstValue<Value.Repeat>()?.spec
        val base = date ?: now
        val rule = when (spec) {
            null -> null
            is RuleSpec.Concrete -> spec.rule
            RuleSpec.WeeklyOnStart -> RecurrenceRule.Weekly(setOf(base.dayOfWeek.value))
            RuleSpec.MonthlyOnStart -> RecurrenceRule.MonthlyDate(base.dayOfMonth)
        }

        val title = buildString {
            input.forEachIndexed { i, c -> if (accepted.none { i in it.range }) append(c) }
        }.replace(WHITESPACE, " ").trim().trim(',', '.', ';', '-', ' ')

        return ParseResult(
            title = title,
            tokens = accepted.sortedBy { it.range.first }.map { Token(it.kind, it.range, input.substring(it.range)) },
            date = date,
            prayer = accepted.firstValue<Value.PrayerV>()?.prayer,
            minuteOfDay = accepted.firstValue<Value.Time>()?.minuteOfDay,
            durationMin = accepted.firstValue<Value.Duration>()?.minutes,
            rule = rule,
            category = accepted.firstValue<Value.Cat>()?.category,
        )
    }

    private sealed interface RuleSpec {
        data class Concrete(val rule: RecurrenceRule) : RuleSpec
        data object WeeklyOnStart : RuleSpec
        data object MonthlyOnStart : RuleSpec
    }

    private sealed interface Value {
        data class Repeat(val spec: RuleSpec) : Value
        data class PrayerV(val prayer: Prayer) : Value
        data class Time(val minuteOfDay: Int) : Value
        data class Duration(val minutes: Int) : Value
        data class Date(val date: LocalDate) : Value
        data class Cat(val category: Category) : Value
    }

    private data class Accepted(val kind: TokenKind, val range: IntRange, val value: Value)

    private inline fun <reified T : Value> List<Accepted>.firstValue(): T? =
        firstNotNullOfOrNull { it.value as? T }

    private class Rule(val kind: TokenKind, pattern: String, val build: (MatchResult, LocalDate) -> Value?) {
        val regex = Regex(pattern)
    }

    private companion object {
        val WHITESPACE = Regex("\\s+")
        const val B = "(?<![\\p{L}\\d'])"
        const val E = "(?![\\p{L}\\d'])"
        const val WD_EN = "mon(?:day)?|tue(?:s(?:day)?)?|wed(?:nesday)?|thu(?:r(?:s(?:day)?)?)?|fri(?:day)?|sat(?:urday)?|sun(?:day)?"
        const val WD_UZ = "dushanba|seshanba|chorshanba|payshanba|yakshanba|shanba|juma"
        const val MON_EN = "jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?"
        const val MON_UZ = "yanvar|fevral|mart|aprel|iyun|iyul|avgust|sentabr|oktabr|noyabr|dekabr"
        const val PR_EN = "fajr|fajer|subh|dhuhr|duhr|zuhr|dhuhur|asr|maghrib|magrib|isha|ishaa"
        const val PR_UZ = "bomdod|peshin|asr|shom|xufton|hufton"
        const val WDI_EN = "(?:$WD_EN)$E"
        const val WDI_UZ = "(?:$WD_UZ)$E"

        fun weekday(word: String): Int = when (word) {
            "dushanba" -> 1; "seshanba" -> 2; "chorshanba" -> 3; "payshanba" -> 4
            "juma" -> 5; "shanba" -> 6; "yakshanba" -> 7
            else -> when (word.take(3)) {
                "mon" -> 1; "tue" -> 2; "wed" -> 3; "thu" -> 4; "fri" -> 5; "sat" -> 6; else -> 7
            }
        }

        fun month(word: String): Int = when (word) {
            "yanvar" -> 1; "fevral" -> 2; "mart" -> 3; "aprel" -> 4; "iyun" -> 6; "iyul" -> 7
            "avgust" -> 8; "sentabr" -> 9; "oktabr" -> 10; "noyabr" -> 11; "dekabr" -> 12
            else -> listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
                .indexOf(word.take(3)) + 1
        }

        fun prayer(word: String): Prayer = when (word) {
            "fajr", "fajer", "subh", "bomdod" -> Prayer.FAJR
            "dhuhr", "duhr", "zuhr", "dhuhur", "peshin" -> Prayer.DHUHR
            "asr" -> Prayer.ASR
            "maghrib", "magrib", "shom" -> Prayer.MAGHRIB
            else -> Prayer.ISHA
        }

        fun weekdays(list: String): Set<Int> = Regex("\\p{L}+").findAll(list).map { it.value }
            .filter { it != "and" && it != "va" }.map(::weekday).toSet()

        fun clock(hour: Int, minute: Int, ampm: String?): Value? {
            var h = hour
            when (ampm) {
                "pm" -> if (h in 1..11) h += 12
                "am" -> if (h == 12) h = 0
            }
            if (ampm != null && hour !in 1..12) return null
            return if (h in 0..23 && minute in 0..59) Value.Time(h * 60 + minute) else null
        }

        fun duration(minutes: Int): Value? = if (minutes in 1..1440) Value.Duration(minutes) else null

        fun absoluteDate(day: Int, month: Int, today: LocalDate): Value? {
            if (month !in 1..12) return null
            val date = runCatching { LocalDate.of(today.year, month, day) }.getOrNull() ?: return null
            return Value.Date(if (date < today) date.plusYears(1) else date)
        }

        fun nextWeekday(today: LocalDate, iso: Int, strictlyAfter: Boolean): LocalDate {
            val dow = DayOfWeek.of(iso)
            return today.with(if (strictlyAfter) TemporalAdjusters.next(dow) else TemporalAdjusters.nextOrSame(dow))
        }

        fun g(m: MatchResult, i: Int): String? = m.groups[i]?.value

        val RULES: List<Rule> = listOf(
            // REPEAT
            Rule(TokenKind.REPEAT, "${B}(?:every\\s+(?:1st|first)\\s+($WD_EN|$WD_UZ)|har\\s+oyning\\s+birinchi\\s+($WD_UZ)(?:si)?)$E") { m, _ ->
                Value.Repeat(RuleSpec.Concrete(RecurrenceRule.MonthlyFirstWeekday(weekday(g(m, 1) ?: g(m, 2)!!))))
            },
            Rule(TokenKind.REPEAT, "${B}(?:every\\s+(?:month\\s+on\\s+the\\s+)?last\\s+day(?:\\s+of\\s+(?:the\\s+)?month)?|har\\s+oyning\\s+oxirgi\\s+kuni)$E") { _, _ ->
                Value.Repeat(RuleSpec.Concrete(RecurrenceRule.MonthlyLastDay))
            },
            Rule(TokenKind.REPEAT, "${B}(?:every\\s+month\\s+on\\s+the\\s+(\\d{1,2})(?:st|nd|rd|th)?|every\\s+(\\d{1,2})(?:st|nd|rd|th)\\s+of\\s+(?:the\\s+)?month|har\\s+oyning\\s+(\\d{1,2})(?:-kuni)?)$E") { m, _ ->
                val n = (g(m, 1) ?: g(m, 2) ?: g(m, 3))!!.toInt()
                if (n in 1..31) Value.Repeat(RuleSpec.Concrete(RecurrenceRule.MonthlyDate(n))) else null
            },
            Rule(TokenKind.REPEAT, "${B}(?:every\\s+other\\s+(day|week)|every\\s+(\\d{1,3})\\s+(days?|weeks?)|har\\s+(\\d{1,3})\\s+(kunda|haftada))$E") { m, _ ->
                val n = (g(m, 2) ?: g(m, 4))?.toInt() ?: 2
                val unitWord = g(m, 1) ?: g(m, 3) ?: g(m, 5)!!
                val unit = if (unitWord.startsWith("day") || unitWord == "kunda") IntervalUnit.DAYS else IntervalUnit.WEEKS
                if (n >= 1) Value.Repeat(RuleSpec.Concrete(RecurrenceRule.EveryN(n, unit))) else null
            },
            Rule(TokenKind.REPEAT, "${B}(?:every\\s+(?:weekday|workday)|weekdays|ish\\s+kunlari)$E") { _, _ ->
                Value.Repeat(RuleSpec.Concrete(RecurrenceRule.Weekdays))
            },
            Rule(TokenKind.REPEAT, "${B}(?:every\\s*day|daily|har\\s+kuni)$E") { _, _ ->
                Value.Repeat(RuleSpec.Concrete(RecurrenceRule.Daily))
            },
            Rule(TokenKind.REPEAT, "${B}every\\s+($WDI_EN(?:(?:\\s*,\\s*|\\s+and\\s+|\\s+)$WDI_EN)*)") { m, _ ->
                Value.Repeat(RuleSpec.Concrete(RecurrenceRule.Weekly(weekdays(g(m, 1)!!))))
            },
            Rule(TokenKind.REPEAT, "${B}har\\s+($WDI_UZ(?:(?:\\s*,\\s*|\\s+va\\s+|\\s+)$WDI_UZ)*)") { m, _ ->
                Value.Repeat(RuleSpec.Concrete(RecurrenceRule.Weekly(weekdays(g(m, 1)!!))))
            },
            Rule(TokenKind.REPEAT, "${B}(?:every\\s+week|weekly|har\\s+hafta)$E") { _, _ -> Value.Repeat(RuleSpec.WeeklyOnStart) },
            Rule(TokenKind.REPEAT, "${B}(?:every\\s+month|monthly|har\\s+oy)$E") { _, _ -> Value.Repeat(RuleSpec.MonthlyOnStart) },

            // PRAYER
            Rule(TokenKind.PRAYER, "${B}after\\s+($PR_EN)(?:\\s+prayer)?$E") { m, _ -> Value.PrayerV(prayer(g(m, 1)!!)) },
            Rule(TokenKind.PRAYER, "${B}($PR_UZ)(?:\\s+namozi)?dan\\s+keyin$E") { m, _ -> Value.PrayerV(prayer(g(m, 1)!!)) },

            // TIME
            Rule(TokenKind.TIME, "${B}(?:at|@)\\s*(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?$E") { m, _ ->
                clock(g(m, 1)!!.toInt(), g(m, 2)?.toInt() ?: 0, g(m, 3))
            },
            Rule(TokenKind.TIME, "${B}soat\\s+(\\d{1,2})(?::(\\d{2}))?(?:\\s*(?:da|ga))?$E") { m, _ ->
                clock(g(m, 1)!!.toInt(), g(m, 2)?.toInt() ?: 0, null)
            },
            Rule(TokenKind.TIME, "${B}(\\d{1,2}):(\\d{2})\\s*(am|pm)?$E") { m, _ ->
                clock(g(m, 1)!!.toInt(), g(m, 2)!!.toInt(), g(m, 3))
            },
            Rule(TokenKind.TIME, "${B}(\\d{1,2})\\s*(am|pm)$E") { m, _ -> clock(g(m, 1)!!.toInt(), 0, g(m, 2)) },

            // DURATION
            Rule(TokenKind.DURATION, "${B}(?:for\\s+)?(\\d{1,2})\\s*h(?:ours?|rs?)?\\s*(?:and\\s+)?(\\d{1,2})\\s*m(?:in(?:ute)?s?)?$E") { m, _ ->
                duration(g(m, 1)!!.toInt() * 60 + g(m, 2)!!.toInt())
            },
            Rule(TokenKind.DURATION, "${B}(\\d{1,2})\\s*soat\\s+(\\d{1,2})\\s*(?:daqiqa|daq|min)$E") { m, _ ->
                duration(g(m, 1)!!.toInt() * 60 + g(m, 2)!!.toInt())
            },
            Rule(TokenKind.DURATION, "${B}(?:for\\s+)?(\\d{1,2}(?:[.,]\\d{1,2})?)\\s*(?:hours?|hrs?|h|soat)$E") { m, _ ->
                duration((g(m, 1)!!.replace(',', '.').toDouble() * 60).roundToInt())
            },
            Rule(TokenKind.DURATION, "${B}(?:for\\s+)?(\\d{1,4})\\s*(?:minutes?|mins?|m|daqiqa|daq)$E") { m, _ ->
                duration(g(m, 1)!!.toInt())
            },

            // DATE
            Rule(TokenKind.DATE, "${B}(?:day\\s+after\\s+tomorrow|indinga)$E") { _, t -> Value.Date(t.plusDays(2)) },
            Rule(TokenKind.DATE, "${B}(?:today|bugun)$E") { _, t -> Value.Date(t) },
            Rule(TokenKind.DATE, "${B}(?:tomorrow|tmrw|ertaga)$E") { _, t -> Value.Date(t.plusDays(1)) },
            Rule(TokenKind.DATE, "${B}(?:next\\s+week|keyingi\\s+haftada|keyingi\\s+hafta)$E") { _, t -> Value.Date(t.plusDays(7)) },
            Rule(TokenKind.DATE, "${B}(?:in\\s+(\\d{1,3})\\s+days?|(\\d{1,3})\\s+kundan\\s+keyin)$E") { m, t ->
                Value.Date(t.plusDays((g(m, 1) ?: g(m, 2))!!.toLong()))
            },
            Rule(TokenKind.DATE, "${B}(?:on\\s+)?(next\\s+)?($WD_EN)$E") { m, t ->
                Value.Date(nextWeekday(t, weekday(g(m, 2)!!), strictlyAfter = g(m, 1) != null))
            },
            Rule(TokenKind.DATE, "${B}($WD_UZ)(?:\\s+kuni)?$E") { m, t ->
                Value.Date(nextWeekday(t, weekday(g(m, 1)!!), strictlyAfter = false))
            },
            Rule(TokenKind.DATE, "${B}(?:on\\s+)?(\\d{1,2})(?:st|nd|rd|th)?[\\s-]+(?:of\\s+)?($MON_EN|$MON_UZ)$E") { m, t ->
                absoluteDate(g(m, 1)!!.toInt(), month(g(m, 2)!!), t)
            },
            Rule(TokenKind.DATE, "${B}(?:on\\s+)?($MON_EN|$MON_UZ)\\s+(\\d{1,2})(?:st|nd|rd|th)?$E") { m, t ->
                absoluteDate(g(m, 2)!!.toInt(), month(g(m, 1)!!), t)
            },

            // CATEGORY
            Rule(TokenKind.CATEGORY, "#([\\p{L}']+)") { m, _ -> categoryFor(g(m, 1)!!)?.let { Value.Cat(it) } },
        )

        val CATEGORY_NAMES: Map<String, Category> = mapOf(
            "physical" to Category.PHYSICAL, "jismoniy" to Category.PHYSICAL,
            "social" to Category.SOCIAL, "ijtimoiy" to Category.SOCIAL,
            "financial" to Category.FINANCIAL, "moliyaviy" to Category.FINANCIAL,
            "educational" to Category.EDUCATIONAL, "ta'limiy" to Category.EDUCATIONAL,
            "spiritual" to Category.SPIRITUAL, "ma'naviy" to Category.SPIRITUAL,
        )

        fun categoryFor(word: String): Category? {
            if (word.length < 3) return null
            return CATEGORY_NAMES.filterKeys { it.startsWith(word) }.values.toSet().singleOrNull()
        }
    }
}
