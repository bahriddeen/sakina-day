package uz.sakina.planner.parse

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt
import uz.sakina.planner.Category
import uz.sakina.planner.IntervalUnit
import uz.sakina.planner.RecurrenceRule
import uz.sakina.planner.normalizeApostrophes
import uz.sakina.prayer.Prayer

enum class TokenKind { REPEAT, PRAYER, TIME, DURATION, END, DATE, CATEGORY }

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
    /** Last day of a repeat ("until 31 oct", "for 3 weeks"). */
    val endDate: LocalDate? = null,
)

/**
 * Todoist-style parser for one line of English, Uzbek (Latin) or Russian.
 * Each kind is recognised at most once; rules are tried in [RULES] order and the
 * first non-overlapping, non-disabled, valid match of a kind wins.
 */
class SmartAddParser(private val weekStart: () -> DayOfWeek = { DayOfWeek.MONDAY }, private val today: () -> LocalDate) {

    fun parse(input: String, disabled: Set<IntRange> = emptySet()): ParseResult {
        val text = normalizeApostrophes(input)
        val now = today()
        val firstDay = weekStart()
        val accepted = mutableListOf<Accepted>()
        for (rule in RULES) {
            if (accepted.any { it.kind == rule.kind }) continue
            for (match in rule.regex.findAll(text)) {
                val range = match.range
                if (range in disabled) continue
                if (accepted.any { it.range.first <= range.last && range.first <= it.range.last }) continue
                val value = (rule.weekBuild?.invoke(match, now, firstDay) ?: rule.build(match, now)) ?: continue
                accepted += Accepted(rule.kind, range, value)
                break
            }
        }

        val prayerV = accepted.firstValue<Value.PrayerV>()
        val date = accepted.firstValue<Value.Date>()?.date ?: prayerV?.date
        val spec = accepted.firstValue<Value.Repeat>()?.spec
        val base = date ?: now
        val endDate = accepted.firstValue<Value.End>()?.let { e ->
            e.date ?: when (e.unit) {
                "day" -> base.plusDays(e.n - 1L)
                "week" -> base.plusWeeks(e.n.toLong()).minusDays(1)
                else -> base.plusMonths(e.n.toLong()).minusDays(1)
            }
        }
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
            prayer = prayerV?.prayer,
            minuteOfDay = accepted.firstValue<Value.Time>()?.minuteOfDay,
            durationMin = accepted.firstValue<Value.Duration>()?.minutes,
            rule = rule,
            category = accepted.firstValue<Value.Cat>()?.category,
            endDate = endDate,
        )
    }

    private sealed interface RuleSpec {
        data class Concrete(val rule: RecurrenceRule) : RuleSpec
        data object WeeklyOnStart : RuleSpec
        data object MonthlyOnStart : RuleSpec
    }

    private sealed interface Value {
        data class Repeat(val spec: RuleSpec) : Value
        /** [date] is set by words like "tonight" that also imply the day. */
        data class PrayerV(val prayer: Prayer, val date: LocalDate? = null) : Value
        /** Either an explicit last day or a length (n days/weeks/months) counted from the start. */
        data class End(val date: LocalDate?, val n: Int = 0, val unit: String = "") : Value
        data class Time(val minuteOfDay: Int) : Value
        data class Duration(val minutes: Int) : Value
        data class Date(val date: LocalDate) : Value
        data class Cat(val category: Category) : Value
    }

    private data class Accepted(val kind: TokenKind, val range: IntRange, val value: Value)

    private inline fun <reified T : Value> List<Accepted>.firstValue(): T? =
        firstNotNullOfOrNull { it.value as? T }

    /** [weekBuild], when set, is used instead of [build] for rules that depend on the first day of the week. */
    private class Rule(
        val kind: TokenKind,
        pattern: String,
        val weekBuild: ((MatchResult, LocalDate, DayOfWeek) -> Value?)? = null,
        val build: (MatchResult, LocalDate) -> Value?,
    ) {
        // Uzbek keywords are written sh/ch here; each also matches the 2026 alphabet's ş/ç, without
        // changing the input (match positions are shown to the user).
        val regex = Regex(pattern.replace("sh", "(?:sh|ş)").replace("ch", "(?:ch|ç)"))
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
        // Russian words come in several cases ("пятница", "в пятницу", "по пятницам", "15 ноября", "после иши").
        const val WD_RU = "понедельник(?:ам|а)?|вторник(?:ам|а)?|сред(?:ам|а|у|ы)|четверг(?:ам|а)?|пятниц(?:ам|а|у|ы)|" +
            "суббот(?:ам|а|у|ы)|воскресень(?:ям|е|я)|пн|вт|ср|чт|пт|сб|вс"
        const val WDI_RU = "(?:$WD_RU)$E"
        const val MON_RU = "январ[ья]|янв|феврал[ья]|фев|марта?|мар|апрел[ья]|апр|ма[йя]|июн[ья]|июн|июл[ья]|июл|" +
            "августа?|авг|сентябр[ья]|сент?|октябр[ья]|окт|ноябр[ья]|нояб?|декабр[ья]|дек"
        const val PR_RU = "(?:фаджр|фажр|бомдод|зухр|пешин|аср|магриб|шом|хуфтон)а?|иш[аи]"
        const val EVERY_RU = "кажд(?:ый|ую|ое)"

        fun cyrillic(word: String) = word.firstOrNull()?.let { it in 'а'..'я' || it == 'ё' } == true

        fun weekday(word: String): Int = when (uz.sakina.planner.uzbekToDigraphs(word)) {
            "dushanba" -> 1; "seshanba" -> 2; "chorshanba" -> 3; "payshanba" -> 4
            "juma" -> 5; "shanba" -> 6; "yakshanba" -> 7
            else -> if (cyrillic(word)) when (word.take(2)) {
                "по", "пн" -> 1; "вт" -> 2; "ср" -> 3; "че", "чт" -> 4; "пя", "пт" -> 5; "су", "сб" -> 6; else -> 7
            } else when (word.take(3)) {
                "mon" -> 1; "tue" -> 2; "wed" -> 3; "thu" -> 4; "fri" -> 5; "sat" -> 6; else -> 7
            }
        }

        fun month(word: String): Int = when (word) {
            "yanvar" -> 1; "fevral" -> 2; "mart" -> 3; "aprel" -> 4; "iyun" -> 6; "iyul" -> 7
            "avgust" -> 8; "sentabr" -> 9; "oktabr" -> 10; "noyabr" -> 11; "dekabr" -> 12
            else -> if (cyrillic(word)) listOf("янв", "фев", "мар", "апр", "ма", "июн", "июл", "авг", "сен", "окт", "ноя", "дек")
                .indexOfFirst { word.startsWith(it) } + 1
            else listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
                .indexOf(word.take(3)) + 1
        }

        fun prayer(word: String): Prayer = if (cyrillic(word)) when {
            word.startsWith("фа") || word.startsWith("бом") -> Prayer.FAJR
            word.startsWith("зу") || word.startsWith("пеш") -> Prayer.DHUHR
            word.startsWith("аср") -> Prayer.ASR
            word.startsWith("маг") || word.startsWith("шом") -> Prayer.MAGHRIB
            else -> Prayer.ISHA
        } else when (uz.sakina.planner.uzbekToDigraphs(word)) {
            "fajr", "fajer", "subh", "bomdod" -> Prayer.FAJR
            "dhuhr", "duhr", "zuhr", "dhuhur", "peshin" -> Prayer.DHUHR
            "asr" -> Prayer.ASR
            "maghrib", "magrib", "shom" -> Prayer.MAGHRIB
            else -> Prayer.ISHA
        }

        fun weekdays(list: String): Set<Int> = Regex("\\p{L}+").findAll(list).map { it.value }
            .filter { it !in LIST_WORDS }.map(::weekday).toSet()

        val LIST_WORDS = setOf("and", "va", "и", "по", "каждый", "каждую", "каждое")

        /** Russian "7 утра", "3 дня", "8 вечера", "12 ночи" as am/pm. */
        fun partOfDay(word: String?): String? = when (word) {
            "утра", "ночи" -> "am"
            "дня", "вечера" -> "pm"
            else -> null
        }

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

        /** A bare weekday is the coming one (today counts); "next X" is X in the following week, as in Todoist. */
        fun nextWeekday(today: LocalDate, iso: Int, nextWeek: Boolean, weekStart: DayOfWeek = DayOfWeek.MONDAY): LocalDate {
            val dow = DayOfWeek.of(iso)
            return if (nextWeek) today.with(TemporalAdjusters.next(weekStart)).with(TemporalAdjusters.nextOrSame(dow))
            else today.with(TemporalAdjusters.nextOrSame(dow))
        }

        fun absoluteOrNull(day: Int, month: Int, today: LocalDate): LocalDate? = (absoluteDate(day, month, today) as? Value.Date)?.date

        const val EV = "(?:every|ev)"

        fun g(m: MatchResult, i: Int): String? = m.groups[i]?.value

        val RULES: List<Rule> = listOf(
            // REPEAT
            Rule(TokenKind.REPEAT, "${B}(?:$EV\\s+(?:1st|first)\\s+($WD_EN|$WD_UZ)|har\\s+oyning\\s+birinchi\\s+($WD_UZ)(?:si)?)$E") { m, _ ->
                Value.Repeat(RuleSpec.Concrete(RecurrenceRule.MonthlyFirstWeekday(weekday(g(m, 1) ?: g(m, 2)!!))))
            },
            Rule(TokenKind.REPEAT, "${B}(?:$EVERY_RU\\s+перв(?:ый|ую|ое)\\s+($WD_RU)(?:\\s+месяца)?|в\\s+перв(?:ый|ую|ое)\\s+($WD_RU)\\s+каждого\\s+месяца)$E") { m, _ ->
                Value.Repeat(RuleSpec.Concrete(RecurrenceRule.MonthlyFirstWeekday(weekday(g(m, 1) ?: g(m, 2)!!))))
            },
            Rule(TokenKind.REPEAT, "${B}(?:$EV\\s+(?:month\\s+on\\s+the\\s+)?last\\s+day(?:\\s+of\\s+(?:the\\s+)?month)?|har\\s+oyning\\s+oxirgi\\s+kuni|каждый\\s+последний\\s+день\\s+месяца|в\\s+последний\\s+день\\s+каждого\\s+месяца)$E") { _, _ ->
                Value.Repeat(RuleSpec.Concrete(RecurrenceRule.MonthlyLastDay))
            },
            Rule(TokenKind.REPEAT, "${B}(?:$EV\\s+month\\s+on\\s+the\\s+(\\d{1,2})(?:st|nd|rd|th)?|$EV\\s+(\\d{1,2})(?:st|nd|rd|th)\\s+of\\s+(?:the\\s+)?month|har\\s+oyning\\s+(\\d{1,2})(?:-kuni)?)$E") { m, _ ->
                val n = (g(m, 1) ?: g(m, 2) ?: g(m, 3))!!.toInt()
                if (n in 1..31) Value.Repeat(RuleSpec.Concrete(RecurrenceRule.MonthlyDate(n))) else null
            },
            Rule(TokenKind.REPEAT, "${B}(?:каждое\\s+(\\d{1,2})(?:-?е)?\\s+число|(\\d{1,2})(?:-?го)?\\s+числа\\s+каждого\\s+месяца|каждый\\s+месяц\\s+(\\d{1,2})(?:-?го)?\\s+числа)$E") { m, _ ->
                val n = (g(m, 1) ?: g(m, 2) ?: g(m, 3))!!.toInt()
                if (n in 1..31) Value.Repeat(RuleSpec.Concrete(RecurrenceRule.MonthlyDate(n))) else null
            },
            // "через день" is every other day here, not "in a day".
            Rule(TokenKind.REPEAT, "${B}(?:через\\s+(день)|каждые\\s+(\\d{1,3})\\s+(дн(?:я|ей)|день|недел(?:и|ь|ю)))$E") { m, _ ->
                val n = g(m, 2)?.toInt() ?: 2
                val unit = if (g(m, 1) != null || g(m, 3)!!.startsWith("д")) IntervalUnit.DAYS else IntervalUnit.WEEKS
                if (n >= 1) Value.Repeat(RuleSpec.Concrete(RecurrenceRule.EveryN(n, unit))) else null
            },
            Rule(TokenKind.REPEAT, "${B}(?:$EV\\s+other\\s+(day|week)|$EV\\s+(\\d{1,3})\\s+(days?|weeks?)|har\\s+(\\d{1,3})\\s+(kunda|haftada))$E") { m, _ ->
                val n = (g(m, 2) ?: g(m, 4))?.toInt() ?: 2
                val unitWord = g(m, 1) ?: g(m, 3) ?: g(m, 5)!!
                val unit = if (unitWord.startsWith("day") || unitWord == "kunda") IntervalUnit.DAYS else IntervalUnit.WEEKS
                if (n >= 1) Value.Repeat(RuleSpec.Concrete(RecurrenceRule.EveryN(n, unit))) else null
            },
            Rule(TokenKind.REPEAT, "${B}(?:$EV\\s+(?:weekday|workday)|weekdays|ish\\s+kunlari|по\\s+будням|в\\s+будни|каждый\\s+будний\\s+день|по\\s+рабочим\\s+дням)$E") { _, _ ->
                Value.Repeat(RuleSpec.Concrete(RecurrenceRule.Weekdays))
            },
            Rule(TokenKind.REPEAT, "${B}(?:every\\s*day|ev\\s+day|daily|har\\s+kuni|каждый\\s+день|ежедневно|раз\\s+в\\s+день)$E") { _, _ ->
                Value.Repeat(RuleSpec.Concrete(RecurrenceRule.Daily))
            },
            Rule(TokenKind.REPEAT, "${B}$EV\\s+($WDI_EN(?:(?:\\s*,\\s*|\\s+and\\s+|\\s+)$WDI_EN)*)") { m, _ ->
                Value.Repeat(RuleSpec.Concrete(RecurrenceRule.Weekly(weekdays(g(m, 1)!!))))
            },
            Rule(TokenKind.REPEAT, "${B}har\\s+($WDI_UZ(?:(?:\\s*,\\s*|\\s+va\\s+|\\s+)$WDI_UZ)*)") { m, _ ->
                Value.Repeat(RuleSpec.Concrete(RecurrenceRule.Weekly(weekdays(g(m, 1)!!))))
            },
            Rule(TokenKind.REPEAT, "${B}(?:$EVERY_RU|по)\\s+($WDI_RU(?:(?:\\s*,\\s*|\\s+и\\s+|\\s+)(?:$EVERY_RU\\s+|по\\s+)?$WDI_RU)*)") { m, _ ->
                Value.Repeat(RuleSpec.Concrete(RecurrenceRule.Weekly(weekdays(g(m, 1)!!))))
            },
            Rule(TokenKind.REPEAT, "${B}(?:$EV\\s+week|weekly|har\\s+hafta|каждую\\s+неделю|еженедельно|раз\\s+в\\s+неделю)$E") { _, _ -> Value.Repeat(RuleSpec.WeeklyOnStart) },
            Rule(TokenKind.REPEAT, "${B}(?:$EV\\s+month|monthly|har\\s+oy|каждый\\s+месяц|ежемесячно|раз\\s+в\\s+месяц)$E") { _, _ -> Value.Repeat(RuleSpec.MonthlyOnStart) },

            // PRAYER
            Rule(TokenKind.PRAYER, "${B}after\\s+($PR_EN)(?:\\s+prayer)?$E") { m, _ -> Value.PrayerV(prayer(g(m, 1)!!)) },
            Rule(TokenKind.PRAYER, "${B}($PR_UZ)(?:\\s+namozi)?dan\\s+keyin$E") { m, _ -> Value.PrayerV(prayer(g(m, 1)!!)) },
            Rule(TokenKind.PRAYER, "${B}после\\s+(?:намаза\\s+)?($PR_RU)(?:\\s+намаза)?$E") { m, _ -> Value.PrayerV(prayer(g(m, 1)!!)) },
            Rule(TokenKind.PRAYER, "${B}(?:tonight|bugun\\s+kechqurun|сегодня\\s+вечером)$E") { _, t -> Value.PrayerV(Prayer.MAGHRIB, t) },
            Rule(TokenKind.PRAYER, "${B}(?:in\\s+the\\s+morning|this\\s+morning|ertalab|утром|с\\s+утра)$E") { _, _ -> Value.PrayerV(Prayer.FAJR) },
            Rule(TokenKind.PRAYER, "${B}(?:in\\s+the\\s+afternoon|this\\s+afternoon|tushdan\\s+keyin|днём|днем|после\\s+обеда)$E") { _, _ -> Value.PrayerV(Prayer.DHUHR) },
            Rule(TokenKind.PRAYER, "${B}(?:in\\s+the\\s+evening|this\\s+evening|kechqurun|вечером)$E") { _, _ -> Value.PrayerV(Prayer.MAGHRIB) },

            // TIME
            Rule(TokenKind.TIME, "${B}(?:at|@)\\s*(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?$E") { m, _ ->
                clock(g(m, 1)!!.toInt(), g(m, 2)?.toInt() ?: 0, g(m, 3))
            },
            Rule(TokenKind.TIME, "${B}soat\\s+(\\d{1,2})(?::(\\d{2}))?(?:\\s*(?:da|ga))?$E") { m, _ ->
                clock(g(m, 1)!!.toInt(), g(m, 2)?.toInt() ?: 0, null)
            },
            // "в 7", "в 7:30", "в 7 часов", "в 8 вечера"; not "в 15 ноября".
            Rule(TokenKind.TIME, "${B}во?\\s+(\\d{1,2})(?::(\\d{2}))?(?:\\s*(?:час(?:а|ов)?|ч))?(?:\\s+(утра|дня|вечера|ночи))?$E(?!\\s*(?:-?го\\s+)?(?:$MON_RU|числ))") { m, _ ->
                clock(g(m, 1)!!.toInt(), g(m, 2)?.toInt() ?: 0, partOfDay(g(m, 3)))
            },
            // Without "в", "3 дня" is more often "3 days" ("через 3 дня") than 3 pm.
            Rule(TokenKind.TIME, "${B}(\\d{1,2})(?::(\\d{2}))?\\s+(утра|вечера|ночи)$E") { m, _ ->
                clock(g(m, 1)!!.toInt(), g(m, 2)?.toInt() ?: 0, partOfDay(g(m, 3)))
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
            Rule(TokenKind.DURATION, "${B}(?:на\\s+)?(\\d{1,2})\\s*(?:час(?:а|ов)?|ч)\\s*(?:и\\s+)?(\\d{1,2})\\s*(?:мин(?:ут[аы]?)?|м)$E") { m, _ ->
                duration(g(m, 1)!!.toInt() * 60 + g(m, 2)!!.toInt())
            },
            Rule(TokenKind.DURATION, "${B}(?:(?:на\\s+)?(полчаса|полтора\\s+часа)|на\\s+час)$E") { m, _ ->
                duration(when (g(m, 1)) { null -> 60; "полчаса" -> 30; else -> 90 })
            },
            Rule(TokenKind.DURATION, "${B}(?:(?:for|на)\\s+)?(\\d{1,2}(?:[.,]\\d{1,2})?)\\s*(?:hours?|hrs?|h|soat|час(?:а|ов)?|ч)$E") { m, _ ->
                duration((g(m, 1)!!.replace(',', '.').toDouble() * 60).roundToInt())
            },
            Rule(TokenKind.DURATION, "${B}(?:(?:for|на)\\s+)?(\\d{1,4})\\s*(?:minutes?|mins?|m|daqiqa|daq|мин(?:ут[аы]?)?|м)$E") { m, _ ->
                duration(g(m, 1)!!.toInt())
            },

            // END (before DATE so "until 31 oct" is not read as the start date)
            Rule(TokenKind.END, "${B}(?:until|till|ending)\\s+(\\d{1,2})(?:st|nd|rd|th)?[\\s-]+(?:of\\s+)?($MON_EN|$MON_UZ)$E") { m, t ->
                absoluteOrNull(g(m, 1)!!.toInt(), month(g(m, 2)!!), t)?.let { Value.End(it) }
            },
            Rule(TokenKind.END, "${B}(?:until|till|ending)\\s+($MON_EN|$MON_UZ)\\s+(\\d{1,2})(?:st|nd|rd|th)?$E") { m, t ->
                absoluteOrNull(g(m, 2)!!.toInt(), month(g(m, 1)!!), t)?.let { Value.End(it) }
            },
            Rule(TokenKind.END, "${B}(\\d{1,2})[\\s-]+($MON_UZ)gacha$E") { m, t ->
                absoluteOrNull(g(m, 1)!!.toInt(), month(g(m, 2)!!), t)?.let { Value.End(it) }
            },
            Rule(TokenKind.END, "${B}(?:до|по)\\s+(\\d{1,2})(?:-?го)?\\s+($MON_RU)$E") { m, t ->
                absoluteOrNull(g(m, 1)!!.toInt(), month(g(m, 2)!!), t)?.let { Value.End(it) }
            },
            Rule(TokenKind.END, "${B}(?:в\\s+течение|на)\\s+(\\d{1,3})\\s+(дн(?:я|ей)|день|недел(?:ю|и|ь)|месяц(?:а|ев)?)$E") { m, _ ->
                val unit = g(m, 2)!!.let { if (it.startsWith("д")) "day" else if (it.startsWith("н")) "week" else "month" }
                Value.End(null, g(m, 1)!!.toInt(), unit)
            },
            Rule(TokenKind.END, "${B}for\\s+(\\d{1,3})\\s+(days?|weeks?|months?)$E") { m, _ ->
                Value.End(null, g(m, 1)!!.toInt(), g(m, 2)!!.removeSuffix("s"))
            },
            Rule(TokenKind.END, "${B}(\\d{1,3})\\s+(kun|hafta|oy)\\s+davomida$E") { m, _ ->
                val unit = when (g(m, 2)) { "kun" -> "day"; "hafta" -> "week"; else -> "month" }
                Value.End(null, g(m, 1)!!.toInt(), unit)
            },

            // DATE
            Rule(TokenKind.DATE, "${B}(?:starting|from)\\s+(?:on\\s+)?(\\d{1,2})(?:st|nd|rd|th)?[\\s-]+(?:of\\s+)?($MON_EN|$MON_UZ)$E") { m, t ->
                absoluteDate(g(m, 1)!!.toInt(), month(g(m, 2)!!), t)
            },
            Rule(TokenKind.DATE, "${B}(?:starting|from)\\s+(?:on\\s+)?($MON_EN|$MON_UZ)\\s+(\\d{1,2})(?:st|nd|rd|th)?$E") { m, t ->
                absoluteDate(g(m, 2)!!.toInt(), month(g(m, 1)!!), t)
            },
            Rule(TokenKind.DATE, "${B}(?:начиная\\s+)?с\\s+(\\d{1,2})(?:-?го)?\\s+($MON_RU)$E") { m, t ->
                absoluteDate(g(m, 1)!!.toInt(), month(g(m, 2)!!), t)
            },
            Rule(TokenKind.DATE, "${B}(?:day\\s+after\\s+tomorrow|indinga|послезавтра)$E") { _, t -> Value.Date(t.plusDays(2)) },
            Rule(TokenKind.DATE, "${B}(?:today|tod|bugun|сегодня)$E") { _, t -> Value.Date(t) },
            Rule(TokenKind.DATE, "${B}(?:tomorrow|tom|tmrw|ertaga|завтра)$E") { _, t -> Value.Date(t.plusDays(1)) },
            // "next week" = the start of next week (your week-start setting), as in Todoist.
            Rule(TokenKind.DATE, "${B}(?:next\\s+week|keyingi\\s+haftada|keyingi\\s+hafta|на\\s+следующей\\s+неделе)$E", weekBuild = { _, t, ws ->
                Value.Date(t.with(TemporalAdjusters.next(ws)))
            }) { _, _ -> null },
            Rule(TokenKind.DATE, "${B}(?:in\\s+(\\d{1,3})\\s+days?|(\\d{1,3})\\s+kundan\\s+keyin|через\\s+(\\d{1,3})\\s+(?:дн(?:я|ей)|день))$E") { m, t ->
                Value.Date(t.plusDays((g(m, 1) ?: g(m, 2) ?: g(m, 3))!!.toLong()))
            },
            Rule(TokenKind.DATE, "${B}через\\s+неделю$E") { _, t -> Value.Date(t.plusWeeks(1)) },
            Rule(TokenKind.DATE, "${B}(?:on\\s+)?(next\\s+)?($WD_EN)$E", weekBuild = { m, t, ws ->
                Value.Date(nextWeekday(t, weekday(g(m, 2)!!), nextWeek = g(m, 1) != null, weekStart = ws))
            }) { _, _ -> null },
            Rule(TokenKind.DATE, "${B}(keyingi\\s+)?($WD_UZ)(?:\\s+kuni)?$E", weekBuild = { m, t, ws ->
                Value.Date(nextWeekday(t, weekday(g(m, 2)!!), nextWeek = g(m, 1) != null, weekStart = ws))
            }) { _, _ -> null },
            Rule(TokenKind.DATE, "${B}(?:во?\\s+)?(следующ(?:ий|ую|ее)\\s+)?($WD_RU)$E", weekBuild = { m, t, ws ->
                Value.Date(nextWeekday(t, weekday(g(m, 2)!!), nextWeek = g(m, 1) != null, weekStart = ws))
            }) { _, _ -> null },
            Rule(TokenKind.DATE, "${B}(?:on\\s+)?(\\d{1,2})(?:st|nd|rd|th|-?го)?[\\s-]+(?:of\\s+)?($MON_EN|$MON_UZ|$MON_RU)$E") { m, t ->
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
            "физическое" to Category.PHYSICAL, "социальное" to Category.SOCIAL, "финансы" to Category.FINANCIAL,
            "финансовое" to Category.FINANCIAL, "учёба" to Category.EDUCATIONAL, "учеба" to Category.EDUCATIONAL,
            "образование" to Category.EDUCATIONAL, "духовное" to Category.SPIRITUAL,
        )

        fun categoryFor(word: String): Category? {
            if (word.length < 3) return null
            return CATEGORY_NAMES.filterKeys { it.startsWith(word) }.values.toSet().singleOrNull()
        }
    }
}
