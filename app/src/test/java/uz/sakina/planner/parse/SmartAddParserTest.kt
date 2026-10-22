package uz.sakina.planner.parse

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.Test
import uz.sakina.planner.Category
import uz.sakina.planner.IntervalUnit
import uz.sakina.planner.RecurrenceRule
import uz.sakina.prayer.Prayer

class SmartAddParserTest {
    private val today = LocalDate.of(2026, 10, 13) // Tuesday
    private val parser = SmartAddParser { today }
    private fun p(s: String) = parser.parse(s)

    @Test fun durationAndPrayer() {
        val r = p("read 20 mins after Isha")
        assertThat(r.title).isEqualTo("read")
        assertThat(r.durationMin).isEqualTo(20)
        assertThat(r.prayer).isEqualTo(Prayer.ISHA)
    }

    @Test fun tokenRangesIndexTheOriginalText() {
        val r = p("read 20 mins after Isha")
        assertThat(r.tokens.map { it.kind to it.range }).containsExactly(
            TokenKind.DURATION to 5..11,
            TokenKind.PRAYER to 13..22,
        ).inOrder()
        assertThat(r.tokens[1].text).isEqualTo("after Isha")
    }

    @Test fun everythingAtOnce() {
        val r = p("Gym every Tue Thu Sat after Isha 90 min #physical")
        assertThat(r.title).isEqualTo("Gym")
        assertThat(r.rule).isEqualTo(RecurrenceRule.Weekly(setOf(2, 4, 6)))
        assertThat(r.prayer).isEqualTo(Prayer.ISHA)
        assertThat(r.durationMin).isEqualTo(90)
        assertThat(r.category).isEqualTo(Category.PHYSICAL)
    }

    @Test fun dateAndPmTime() {
        val r = p("Call mom tomorrow at 7pm")
        assertThat(r.title).isEqualTo("Call mom")
        assertThat(r.date).isEqualTo(LocalDate.of(2026, 10, 14))
        assertThat(r.minuteOfDay).isEqualTo(19 * 60)
    }

    @Test fun uzbekDailyAfterFajr() {
        val r = p("Quran har kuni bomdoddan keyin 15 daqiqa")
        assertThat(r.title).isEqualTo("Quran")
        assertThat(r.rule).isEqualTo(RecurrenceRule.Daily)
        assertThat(r.prayer).isEqualTo(Prayer.FAJR)
        assertThat(r.durationMin).isEqualTo(15)
    }

    @Test fun uzbekDateAndTimeKeepTitleApostrophe() {
        val r = p("kitob o'qish ertaga soat 21:30")
        assertThat(r.title).isEqualTo("kitob o'qish")
        assertThat(r.date).isEqualTo(LocalDate.of(2026, 10, 14))
        assertThat(r.minuteOfDay).isEqualTo(21 * 60 + 30)
    }

    @Test fun uzbekPrayerWithNamozi() {
        assertThat(p("Yugurish shomdan keyin 30 daqiqa").prayer).isEqualTo(Prayer.MAGHRIB)
        assertThat(p("Zikr asr namozidan keyin").prayer).isEqualTo(Prayer.ASR)
    }

    @Test fun monthlyRules() {
        assertThat(p("Pay rent every month on the 1st").rule).isEqualTo(RecurrenceRule.MonthlyDate(1))
        assertThat(p("Pay rent every month on the 1st").title).isEqualTo("Pay rent")
        assertThat(p("Jumu'ah prep every 1st friday").rule).isEqualTo(RecurrenceRule.MonthlyFirstWeekday(5))
        assertThat(p("Accounts every last day").rule).isEqualTo(RecurrenceRule.MonthlyLastDay)
        assertThat(p("Budget monthly").rule).isEqualTo(RecurrenceRule.MonthlyDate(13))
    }

    @Test fun intervalRules() {
        assertThat(p("Swim every other week").rule).isEqualTo(RecurrenceRule.EveryN(2, IntervalUnit.WEEKS))
        assertThat(p("Water plants every 3 days").rule).isEqualTo(RecurrenceRule.EveryN(3, IntervalUnit.DAYS))
        assertThat(p("Stretch weekdays").rule).isEqualTo(RecurrenceRule.Weekdays)
        assertThat(p("Review every week").rule).isEqualTo(RecurrenceRule.Weekly(setOf(2)))
    }

    @Test fun weeklyNamedDays() {
        val r = p("Family check-in every sunday after maghrib")
        assertThat(r.title).isEqualTo("Family check-in")
        assertThat(r.rule).isEqualTo(RecurrenceRule.Weekly(setOf(7)))
        assertThat(r.prayer).isEqualTo(Prayer.MAGHRIB)
        assertThat(p("Sadaqa har juma").rule).isEqualTo(RecurrenceRule.Weekly(setOf(5)))
    }

    @Test fun relativeAndAbsoluteDates() {
        assertThat(p("Review notes in 3 days").date).isEqualTo(LocalDate.of(2026, 10, 16))
        assertThat(p("Meeting next week").date).isEqualTo(LocalDate.of(2026, 10, 19)) // next Monday
        assertThat(p("Dentist 15 oct at 10:00").date).isEqualTo(LocalDate.of(2026, 10, 15))
        assertThat(p("Dentist 15 oct at 10:00").minuteOfDay).isEqualTo(600)
        assertThat(p("Dentist 5 oct").date).isEqualTo(LocalDate.of(2027, 10, 5))
        assertThat(p("Visit 3 noyabr").date).isEqualTo(LocalDate.of(2026, 11, 3))
        assertThat(p("Call on friday").date).isEqualTo(LocalDate.of(2026, 10, 16))
        assertThat(p("Call today").date).isEqualTo(today)
    }

    @Test fun durationForms() {
        assertThat(p("Walk 1.5h after asr").durationMin).isEqualTo(90)
        assertThat(p("Deep work 2h 30m after dhuhr").durationMin).isEqualTo(150)
        assertThat(p("Dars 1 soat 30 daqiqa").durationMin).isEqualTo(90)
    }

    @Test fun timeForms() {
        assertThat(p("Run daily at 6am").minuteOfDay).isEqualTo(6 * 60)
        assertThat(p("Tahajjud every day at 3:30").minuteOfDay).isEqualTo(3 * 60 + 30)
        assertThat(p("Lunch 12pm").minuteOfDay).isEqualTo(12 * 60)
    }

    @Test fun invalidTimeStaysInTitle() {
        val r = p("Sleep at 25:00")
        assertThat(r.minuteOfDay).isNull()
        assertThat(r.title).isEqualTo("Sleep at 25:00")
    }

    @Test fun categoryTagWithUzbekApostropheAndPrefix() {
        val r = p("Kurs ishi #ta’limiy")
        assertThat(r.category).isEqualTo(Category.EDUCATIONAL)
        assertThat(r.title).isEqualTo("Kurs ishi")
        assertThat(p("Jog #phys").category).isEqualTo(Category.PHYSICAL)
        assertThat(p("Note #s").category).isNull()
    }

    @Test fun disabledTokenBecomesTitleText() {
        val input = "Read Hadith of Monday"
        val withDate = parser.parse(input)
        assertThat(withDate.date).isEqualTo(LocalDate.of(2026, 10, 19))
        val dateToken = withDate.tokens.single { it.kind == TokenKind.DATE }
        val disabled = parser.parse(input, setOf(dateToken.range))
        assertThat(disabled.date).isNull()
        assertThat(disabled.title).isEqualTo("Read Hadith of Monday")
    }

    @Test fun onlyTokensGiveBlankTitle() {
        assertThat(p("after isha 20 min").title).isEmpty()
    }

    @Test fun nextWeekdayMeansTheFollowingWeekLikeTodoist() {
        assertThat(p("Call next friday").date).isEqualTo(LocalDate.of(2026, 10, 23))
        assertThat(p("Call next monday").date).isEqualTo(LocalDate.of(2026, 10, 19))
        assertThat(p("Call friday").date).isEqualTo(LocalDate.of(2026, 10, 16))
    }

    @Test fun partsOfTheDayMapToPrayers() {
        assertThat(p("Walk in the morning").prayer).isEqualTo(Prayer.FAJR)
        assertThat(p("Walk in the afternoon").prayer).isEqualTo(Prayer.DHUHR)
        assertThat(p("Read in the evening").prayer).isEqualTo(Prayer.MAGHRIB)
        val tonight = p("Call mom tonight")
        assertThat(tonight.prayer).isEqualTo(Prayer.MAGHRIB)
        assertThat(tonight.date).isEqualTo(today)
        assertThat(tonight.title).isEqualTo("Call mom")
        assertThat(p("Yugurish ertalab").prayer).isEqualTo(Prayer.FAJR)
        assertThat(p("Kitob kechqurun").prayer).isEqualTo(Prayer.MAGHRIB)
    }

    @Test fun shortFormsLikeTodoist() {
        assertThat(p("Call tom").date).isEqualTo(LocalDate.of(2026, 10, 14))
        assertThat(p("Call tod").date).isEqualTo(today)
        assertThat(p("Gym ev mon, fri").rule).isEqualTo(RecurrenceRule.Weekly(setOf(1, 5)))
    }

    @Test fun startingUntilAndForDurations() {
        val until = p("Read daily until 31 oct")
        assertThat(until.rule).isEqualTo(RecurrenceRule.Daily)
        assertThat(until.endDate).isEqualTo(LocalDate.of(2026, 10, 31))
        assertThat(until.title).isEqualTo("Read")
        val starting = p("Gym every mon starting 2 nov")
        assertThat(starting.date).isEqualTo(LocalDate.of(2026, 11, 2))
        assertThat(starting.rule).isEqualTo(RecurrenceRule.Weekly(setOf(1)))
        val forWeeks = p("Walk every day for 3 weeks")
        assertThat(forWeeks.endDate).isEqualTo(today.plusWeeks(3).minusDays(1))
        assertThat(p("Dars har kuni 3 hafta davomida").endDate).isEqualTo(today.plusWeeks(3).minusDays(1))
    }

    @Test fun uzbekInTheNewAlphabetIsUnderstoodToo() {
        // The 2026 alphabet writes sh, ch, oʻ, gʻ as ş, ç, ö, ğ; people will type both for a long time.
        assertThat(p("Kitob peşindan keyin").prayer).isEqualTo(Prayer.DHUHR)
        assertThat(p("Kitob şomdan keyin").prayer).isEqualTo(Prayer.MAGHRIB)
        assertThat(p("Kitob keçqurun").prayer).isEqualTo(Prayer.MAGHRIB)
        assertThat(p("Ingliz tili har çorşanba").rule).isEqualTo(RecurrenceRule.Weekly(setOf(3)))
        val r = p("Yugurish şanba")
        assertThat(r.date).isEqualTo(LocalDate.of(2026, 10, 17))
        assertThat(r.title).isEqualTo("Yugurish")
        assertThat(p("Arab tili iş kunlari").rule).isEqualTo(RecurrenceRule.Weekdays)
    }

    @Test fun russianDurationAndPrayer() {
        // The hint in the Quick Add field.
        val r = p("читать 20 мин после иши")
        assertThat(r.title).isEqualTo("читать")
        assertThat(r.durationMin).isEqualTo(20)
        assertThat(r.prayer).isEqualTo(Prayer.ISHA)
        assertThat(p("Коран после Фаджра").prayer).isEqualTo(Prayer.FAJR)
        assertThat(p("Зикр после намаза Магриб").prayer).isEqualTo(Prayer.MAGHRIB)
        assertThat(p("Чтение после зухра").prayer).isEqualTo(Prayer.DHUHR)
        assertThat(p("Чай после асра").prayer).isEqualTo(Prayer.ASR)
    }

    @Test fun russianEverythingAtOnce() {
        val r = p("Спортзал каждый вт, чт и сб после намаза Иша 90 мин #физ")
        assertThat(r.title).isEqualTo("Спортзал")
        assertThat(r.rule).isEqualTo(RecurrenceRule.Weekly(setOf(2, 4, 6)))
        assertThat(r.prayer).isEqualTo(Prayer.ISHA)
        assertThat(r.durationMin).isEqualTo(90)
        assertThat(r.category).isEqualTo(Category.PHYSICAL)
    }

    @Test fun russianTimes() {
        val r = p("Позвонить маме завтра в 19:30")
        assertThat(r.title).isEqualTo("Позвонить маме")
        assertThat(r.date).isEqualTo(LocalDate.of(2026, 10, 14))
        assertThat(r.minuteOfDay).isEqualTo(19 * 60 + 30)
        assertThat(p("Прогулка в 7 утра").minuteOfDay).isEqualTo(7 * 60)
        assertThat(p("Ужин в 8 вечера").minuteOfDay).isEqualTo(20 * 60)
        assertThat(p("Звонок в 3 часа дня").minuteOfDay).isEqualTo(15 * 60)
        assertThat(p("Тахаджуд в 12 ночи").minuteOfDay).isEqualTo(0)
        assertThat(p("Прогулка 6 утра").minuteOfDay).isEqualTo(6 * 60)
        assertThat(p("Урок в 9").minuteOfDay).isEqualTo(9 * 60)
        // A date after "в" is a date, not a time.
        val date = p("Сдать отчёт в 15 ноября")
        assertThat(date.minuteOfDay).isNull()
        assertThat(date.date).isEqualTo(LocalDate.of(2026, 11, 15))
    }

    @Test fun russianDurations() {
        assertThat(p("Чтение 1 ч 30 мин").durationMin).isEqualTo(90)
        assertThat(p("Чтение 1,5 часа").durationMin).isEqualTo(90)
        assertThat(p("Чтение 2 часа").durationMin).isEqualTo(120)
        assertThat(p("Учёба на 45 минут").durationMin).isEqualTo(45)
        assertThat(p("Прогулка на полчаса").durationMin).isEqualTo(30)
        assertThat(p("Прогулка на час").durationMin).isEqualTo(60)
        assertThat(p("Прогулка полтора часа").durationMin).isEqualTo(90)
    }

    @Test fun russianRepeats() {
        assertThat(p("Отжимания каждый день").rule).isEqualTo(RecurrenceRule.Daily)
        assertThat(p("Отжимания ежедневно").rule).isEqualTo(RecurrenceRule.Daily)
        assertThat(p("Арабский по будням").rule).isEqualTo(RecurrenceRule.Weekdays)
        assertThat(p("Уборка по субботам").rule).isEqualTo(RecurrenceRule.Weekly(setOf(6)))
        assertThat(p("Бассейн каждую среду и пятницу").rule).isEqualTo(RecurrenceRule.Weekly(setOf(3, 5)))
        assertThat(p("Звонок родителям каждое воскресенье").rule).isEqualTo(RecurrenceRule.Weekly(setOf(7)))
        assertThat(p("Отчёт каждую неделю").rule).isEqualTo(RecurrenceRule.Weekly(setOf(2)))
        assertThat(p("Бюджет каждый месяц").rule).isEqualTo(RecurrenceRule.MonthlyDate(13))
        assertThat(p("Зарплата каждое 25 число").rule).isEqualTo(RecurrenceRule.MonthlyDate(25))
        assertThat(p("Квартплата 10-го числа каждого месяца").rule).isEqualTo(RecurrenceRule.MonthlyDate(10))
        assertThat(p("Счета в последний день каждого месяца").rule).isEqualTo(RecurrenceRule.MonthlyLastDay)
        assertThat(p("Собрание каждый первый понедельник месяца").rule).isEqualTo(RecurrenceRule.MonthlyFirstWeekday(1))
        assertThat(p("Бег через день").rule).isEqualTo(RecurrenceRule.EveryN(2, IntervalUnit.DAYS))
        assertThat(p("Курс каждые 3 дня").rule).isEqualTo(RecurrenceRule.EveryN(3, IntervalUnit.DAYS))
        assertThat(p("Курс каждые 2 недели").rule).isEqualTo(RecurrenceRule.EveryN(2, IntervalUnit.WEEKS))
    }

    @Test fun russianDates() {
        assertThat(p("Позвонить сегодня").date).isEqualTo(today)
        assertThat(p("Позвонить послезавтра").date).isEqualTo(LocalDate.of(2026, 10, 15))
        assertThat(p("Встреча в пятницу").date).isEqualTo(LocalDate.of(2026, 10, 16))
        assertThat(p("Встреча во вторник").date).isEqualTo(today)
        assertThat(p("Встреча в следующую пятницу").date).isEqualTo(LocalDate.of(2026, 10, 23))
        assertThat(p("Встреча через 3 дня").date).isEqualTo(LocalDate.of(2026, 10, 16))
        assertThat(p("Встреча через неделю").date).isEqualTo(LocalDate.of(2026, 10, 20))
        assertThat(p("Встреча на следующей неделе").date).isEqualTo(LocalDate.of(2026, 10, 19))
        assertThat(p("Экзамен 5 января").date).isEqualTo(LocalDate.of(2027, 1, 5))
        assertThat(p("Экзамен 1-го марта").date).isEqualTo(LocalDate.of(2027, 3, 1))
        val r = p("Тахаджуд сегодня вечером")
        assertThat(r.prayer).isEqualTo(Prayer.MAGHRIB)
        assertThat(r.date).isEqualTo(today)
        assertThat(r.title).isEqualTo("Тахаджуд")
        assertThat(p("Прогулка утром").prayer).isEqualTo(Prayer.FAJR)
        assertThat(p("Прогулка днём").prayer).isEqualTo(Prayer.DHUHR)
        assertThat(p("Чтение вечером").prayer).isEqualTo(Prayer.MAGHRIB)
    }

    @Test fun russianStartAndEnd() {
        val until = p("Коран каждый день после фаджра до 31 декабря")
        assertThat(until.title).isEqualTo("Коран")
        assertThat(until.rule).isEqualTo(RecurrenceRule.Daily)
        assertThat(until.prayer).isEqualTo(Prayer.FAJR)
        assertThat(until.endDate).isEqualTo(LocalDate.of(2026, 12, 31))
        val forMonths = p("Курс каждые 2 недели в течение 3 месяцев")
        assertThat(forMonths.endDate).isEqualTo(today.plusMonths(3).minusDays(1))
        assertThat(p("Прогулка каждый день на 2 недели").endDate).isEqualTo(today.plusWeeks(2).minusDays(1))
        val starting = p("Спортзал по понедельникам с 2 ноября")
        assertThat(starting.date).isEqualTo(LocalDate.of(2026, 11, 2))
        assertThat(starting.rule).isEqualTo(RecurrenceRule.Weekly(setOf(1)))
        assertThat(starting.title).isEqualTo("Спортзал")
    }

    @Test fun russianCategoryTags() {
        assertThat(p("Зикр #дух").category).isEqualTo(Category.SPIRITUAL)
        assertThat(p("Курс #учёба").category).isEqualTo(Category.EDUCATIONAL)
        assertThat(p("Курс #учеба").category).isEqualTo(Category.EDUCATIONAL)
        assertThat(p("Налоги #фин").category).isEqualTo(Category.FINANCIAL)
        assertThat(p("Гости #соц").category).isEqualTo(Category.SOCIAL)
    }
}
