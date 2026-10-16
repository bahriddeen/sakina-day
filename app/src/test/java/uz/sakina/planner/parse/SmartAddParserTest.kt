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
}
