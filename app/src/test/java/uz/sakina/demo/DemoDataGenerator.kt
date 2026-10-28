package uz.sakina.demo

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlin.random.Random
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.data.backup.BackupFile
import uz.sakina.data.backup.BackupManager
import uz.sakina.data.backup.BackupParseResult
import uz.sakina.data.backup.CURRENT_SCHEMA_VERSION
import uz.sakina.data.db.ActivityEntity
import uz.sakina.data.db.BookEntity
import uz.sakina.data.db.BookLogEntity
import uz.sakina.data.db.NoteEntity
import uz.sakina.data.db.NoteOwner
import uz.sakina.data.db.OccurrenceOverrideEntity
import uz.sakina.data.db.PrayerLogEntity
import uz.sakina.data.settings.AppSettings
import uz.sakina.data.settings.LocationMode
import uz.sakina.focus.FocusBackup
import uz.sakina.focus.FocusEngine
import uz.sakina.focus.platform.FocusController
import uz.sakina.notes.NotesBackup
import uz.sakina.notes.data.NotesRepository
import uz.sakina.notes.doc.Block
import uz.sakina.notes.doc.BlockType
import uz.sakina.notes.doc.NoteDoc
import uz.sakina.notes.doc.Span
import uz.sakina.notes.doc.SpanKind
import uz.sakina.planner.Category
import uz.sakina.planner.HabitKind
import uz.sakina.planner.OccurrenceStatus
import uz.sakina.planner.RecurrenceRule
import uz.sakina.planner.RuleJson
import uz.sakina.prayer.AdhanPrayerTimesSource
import uz.sakina.prayer.CalcMethod
import uz.sakina.prayer.DayScheduleFactory
import uz.sakina.prayer.Prayer
import uz.sakina.qazo.QazoBackup
import uz.sakina.qazo.QazoPrayer
import uz.sakina.qazo.notify.QazoReminders
import uz.sakina.testing.TestEnv

/**
 * Builds a demo backup with two months of believable use, through the app's own code, and exports it the way
 * Settings › Export backup does: build/demo/sakina-day-demo.json. Copy it to docs/demo/ to publish a new one.
 * Deterministic (fixed seed), so running it again gives the same file. For a demo that ends today, set DEMO_NOW:
 * `DEMO_NOW=2026-10-28T09:15 ./gradlew testDebugUnitTest --tests 'uz.sakina.demo.DemoDataGenerator' --rerun`.
 */
@RunWith(AndroidJUnit4::class)
class DemoDataGenerator {
    /** "Now" for the demo: DEMO_NOW (e.g. 2026-10-28T09:15, Tashkent time) for a file that ends today, else 15 Oct 20:30. */
    private val now = System.getenv("DEMO_NOW") ?: "2026-10-15T20:30"
    private val today = java.time.LocalDateTime.parse(now).toLocalDate()
    private val env = TestEnv(now)
    private val zone = env.zone
    private val rnd = Random(2026)
    private val start = today.minusDays(60)

    @After fun tearDown() = env.close()

    private val settings = AppSettings(
        locationMode = LocationMode.MANUAL, city = "Andijon", country = "Uzbekistan",
        latitude = 40.7821, longitude = 72.3442, timezone = "Asia/Tashkent", method = CalcMethod.ISNA,
    )
    private val times = DayScheduleFactory(AdhanPrayerTimesSource(settings.prayerSettings()!!), zone)

    private fun at(day: LocalDate, minute: Int): Instant = day.atTime(LocalTime.of(minute / 60, minute % 60)).atZone(zone).toInstant()
    private fun prayerTime(day: LocalDate, p: Prayer): Instant = times.schedule(day).timeOf(p).truncatedTo(java.time.temporal.ChronoUnit.MINUTES)

    /** One habit or task: [rate] is how often it was done, rising a little over the two months. */
    private data class Spec(
        val title: String, val category: Category, val prayer: Prayer?, val minute: Int?, val minutes: Int,
        val rule: RecurrenceRule, val rate: Double, val icon: String? = null, val color: String? = null,
        val description: String? = null, val goal: Int? = null, val kind: HabitKind = HabitKind.BUILD,
        val startDate: LocalDate? = null,
    )

    private val specs = listOf(
        Spec("Morning Dhikr", Category.SPIRITUAL, Prayer.FAJR, null, 15, RecurrenceRule.Daily, 0.92, "material:dhikr", "teal", "Morning adhkar after Fajr", 30),
        Spec("Quran recitation", Category.SPIRITUAL, Prayer.FAJR, null, 20, RecurrenceRule.Daily, 0.85, "material:quran", "green", "Half a juz a day", 40),
        Spec("Morning walk", Category.PHYSICAL, null, 7 * 60, 20, RecurrenceRule.Daily, 0.7, "material:walk", "orange"),
        Spec("Deep work", Category.FINANCIAL, null, 9 * 60, 120, RecurrenceRule.Weekdays, 0.8, "material:laptop", "blue"),
        Spec("English lesson", Category.EDUCATIONAL, Prayer.DHUHR, null, 45, RecurrenceRule.Weekly(setOf(1, 3, 5)), 0.78, "material:language", "violet"),
        Spec("Sadaqa", Category.FINANCIAL, Prayer.DHUHR, null, 10, RecurrenceRule.Weekly(setOf(5)), 0.95, "material:charity", "amber", "Something every Friday, however small"),
        Spec("Arabic vocabulary", Category.EDUCATIONAL, Prayer.ASR, null, 20, RecurrenceRule.EveryN(2, uz.sakina.planner.IntervalUnit.DAYS), 0.75, "material:books", "slate"),
        Spec("Family dinner", Category.SOCIAL, Prayer.MAGHRIB, null, 60, RecurrenceRule.Daily, 0.88, "material:meal", "red"),
        Spec("Call parents", Category.SOCIAL, Prayer.MAGHRIB, null, 20, RecurrenceRule.Weekly(setOf(3, 7)), 0.9, "material:call", "pink"),
        Spec("Gym", Category.PHYSICAL, Prayer.ISHA, null, 60, RecurrenceRule.Weekly(setOf(2, 4, 6)), 0.68, "material:gym", "red", null, 12),
        Spec("Read a book", Category.EDUCATIONAL, Prayer.ISHA, null, 30, RecurrenceRule.Daily, 0.8, "material:stories", "brown"),
        Spec("Night Dhikr", Category.SPIRITUAL, Prayer.ISHA, null, 10, RecurrenceRule.Daily, 0.86, "material:night", "teal"),
        Spec("Tahajjud", Category.SPIRITUAL, null, 4 * 60 + 15, 20, RecurrenceRule.Weekly(setOf(1, 4)), 0.55, "material:mosque", "violet"),
        Spec("Plan the week", Category.FINANCIAL, Prayer.ISHA, null, 30, RecurrenceRule.Weekly(setOf(7)), 0.85, "material:event", "blue"),
        Spec("Pay bills", Category.FINANCIAL, null, 10 * 60, 30, RecurrenceRule.MonthlyDate(1), 1.0, "material:pay", "green"),
        Spec("No social media after Isha", Category.SPIRITUAL, Prayer.ISHA, null, 1, RecurrenceRule.Daily, 0.22, "material:no-phone", "slate", kind = HabitKind.QUIT),
        Spec("No sweets", Category.PHYSICAL, Prayer.FAJR, null, 1, RecurrenceRule.Daily, 0.18, "material:no-sugar", "pink", kind = HabitKind.QUIT, startDate = today.minusDays(30)),
        // One-off tasks around today.
        Spec("Car service", Category.FINANCIAL, null, 10 * 60, 60, RecurrenceRule.Once(today.minusDays(2)), 1.0),
        Spec("Groceries", Category.PHYSICAL, Prayer.ASR, null, 40, RecurrenceRule.Once(today), 1.0),
        Spec("Meet Aziz", Category.SOCIAL, Prayer.MAGHRIB, null, 90, RecurrenceRule.Once(today.plusDays(1)), 0.0),
        Spec("Dentist", Category.PHYSICAL, null, 11 * 60, 60, RecurrenceRule.Once(today.plusDays(2)), 0.0),
    )

    /** When an occurrence would be done: after its prayer (or at its time), plus a little. */
    private fun doneAt(s: Spec, day: LocalDate): Instant =
        (s.prayer?.let { prayerTime(day, it).plusSeconds(60L * (10 + rnd.nextInt(25))) } ?: at(day, s.minute!!))
            .plusSeconds(60L * s.minutes)

    /** At 20:30 today: things scheduled before now are done, the evening ones are still open. */
    private fun isPastNow(s: Spec, day: LocalDate): Boolean =
        day < today || (s.prayer?.let { prayerTime(day, it) } ?: at(day, s.minute!!)) < env.now.minusSeconds(3600)

    @Test fun generate(): Unit = runBlocking {
        val activities = specs.mapIndexed { i, s ->
            ActivityEntity(
                id = i + 1L, title = s.title, category = s.category, anchorPrayer = s.prayer, fixedMinuteOfDay = s.minute,
                durationMin = s.minutes, ruleJson = RuleJson.encode(s.rule),
                startDate = s.startDate ?: (s.rule as? RecurrenceRule.Once)?.date ?: start,
                endDate = null, sortOrder = i, createdAt = at(s.startDate ?: start, 8 * 60), archived = false,
                habitOrder = if (s.rule is RecurrenceRule.Once) null else i,
                kind = s.kind, iconKey = s.icon, colorKey = s.color, description = s.description, streakGoal = s.goal,
            )
        }

        val overrides = mutableListOf<OccurrenceOverrideEntity>()
        for ((a, s) in activities.zip(specs)) {
            var day = a.startDate
            while (day <= today) {
                // Later weeks go a little better than the first ones.
                val progress = (day.toEpochDay() - start.toEpochDay()) / 60.0
                when {
                    s.kind == HabitKind.QUIT -> if (day < today && rnd.nextDouble() < s.rate * (1.3 - progress)) {
                        overrides += OccurrenceOverrideEntity(a.id, day, OccurrenceStatus.SLIPPED, null, null, null)
                    }
                    !s.rule.occursOn(day, a.startDate, null) || !isPastNow(s, day) -> {}
                    rnd.nextDouble() < (s.rate - 0.12 + 0.2 * progress).coerceAtMost(1.0) ->
                        overrides += OccurrenceOverrideEntity(a.id, day, OccurrenceStatus.DONE, doneAt(s, day), null, null, s.minutes)
                    rnd.nextDouble() < 0.25 -> overrides += OccurrenceOverrideEntity(a.id, day, OccurrenceStatus.SKIPPED, null, null, null)
                }
                day = day.plusDays(1)
            }
        }

        // Prayers: most on time, Fajr the hardest; today up to Maghrib.
        val prayerLog = mutableListOf<PrayerLogEntity>()
        var day = start
        while (day <= today) {
            for (p in listOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)) {
                if (day == today && (p == Prayer.ISHA || prayerTime(day, p) > env.now)) continue
                val chance = if (p == Prayer.FAJR) 0.82 else 0.95
                if (rnd.nextDouble() < chance) prayerLog += PrayerLogEntity(day, p, prayerTime(day, p).plusSeconds(60L * (5 + rnd.nextInt(30))))
            }
            day = day.plusDays(1)
        }

        // Books: one finished, two in progress, one just started; pages logged on the days they were read.
        val bookLog = mutableListOf<BookLogEntity>()
        fun readBook(id: Long, from: LocalDate, to: LocalDate, pages: Int): Int {
            var left = pages
            var d = from
            while (d <= to && left > 0) {
                if (rnd.nextDouble() < 0.75) {
                    val n = minOf(left, 6 + rnd.nextInt(14))
                    bookLog += BookLogEntity(id, d, n)
                    left -= n
                }
                d = d.plusDays(1)
            }
            if (left == pages) { bookLog += BookLogEntity(id, to, minOf(pages, 10)); left -= minOf(pages, 10) }
            return pages - left
        }
        val atomic = readBook(1, start, today.minusDays(16), 320)
        val riyad = readBook(2, start.plusDays(10), today, 268)
        val otkan = readBook(3, today.minusDays(14), today, 95)
        val nectar = readBook(4, today.minusDays(4), today, 24)
        val books = listOf(
            BookEntity(1, "Atomic Habits", 320, atomic, at(start, 21 * 60), at(today.minusDays(16), 22 * 60), iconKey = "material:idea", colorKey = "amber"),
            BookEntity(2, "Riyad as-Salihin", 420, riyad, at(start.plusDays(10), 21 * 60), null, iconKey = "material:quran", colorKey = "green"),
            BookEntity(3, "O‘tkan kunlar", 384, otkan, at(today.minusDays(14), 21 * 60), null, iconKey = "material:stories", colorKey = "brown"),
            BookEntity(4, "The Sealed Nectar", 600, nectar, at(today.minusDays(4), 21 * 60), null, iconKey = "material:books", colorKey = "teal"),
        )
        val dayNotes = listOf(
            NoteEntity(0, NoteOwner.HABIT, 2, today.minusDays(3), "Finished Surah Al-Kahf before work. Slow and steady.", at(today.minusDays(3), 7 * 60)),
            NoteEntity(0, NoteOwner.HABIT, 10, today.minusDays(1), "New personal best on squats. Knee felt fine.", at(today.minusDays(1), 21 * 60)),
            NoteEntity(0, NoteOwner.BOOK, 1, today.minusDays(16), "Best idea: make it obvious, easy, attractive, satisfying.", at(today.minusDays(16), 22 * 60)),
            NoteEntity(0, NoteOwner.BOOK, 2, today.minusDays(2), "The chapter on sincerity (ikhlas) is worth re-reading.", at(today.minusDays(2), 21 * 60)),
        )

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val miniApps = setOf(
            QazoBackup(env.db, QazoReminders(context, env.qazo, env.clock, env.dayState, env.settings)),
            FocusBackup(env.db, FocusController(context, env.focus, env.clock, env.dayState, env.settings)),
            NotesBackup(env.db, env.notebook.files),
        )
        val backup = BackupManager(env.db, env.settings, File.createTempFile("snap", ".json").apply { delete() }, env.clock, miniApps)
        backup.import(BackupFile(CURRENT_SCHEMA_VERSION, env.now, activities, overrides, prayerLog, books, settings, bookLog = bookLog, notes = dayNotes))

        // Qazo: counts entered by hand, a daily goal of 5, made up most days for three weeks.
        env.qazo.startManual()
        val owed = mapOf(QazoPrayer.FAJR to 860, QazoPrayer.DHUHR to 640, QazoPrayer.ASR to 655, QazoPrayer.MAGHRIB to 610, QazoPrayer.ISHA to 720, QazoPrayer.WITR to 700)
        owed.forEach { (p, n) -> env.qazo.setRemaining(p, n) }
        env.qazo.setDailyGoal(5)
        env.qazo.addReminder(21 * 60)
        for (back in 21 downTo 0) {
            val d = today.minusDays(back.toLong())
            if (back > 0 && rnd.nextDouble() < 0.2) continue
            val count = if (back == 0) 3 else 2 + rnd.nextInt(5)
            repeat(count) { i -> env.qazo.madeUp(QazoPrayer.entries[i % 6], minOf(at(d, 20 * 60 + 5 * i), env.now.minusSeconds(600L * (count - i)))) }
        }

        // Pomodoro: focus sessions on most weekdays for the last two weeks, with labels.
        val labels = listOf("Deep work", "Arabic", "Reading", "Deep work", "Emails")
        for (back in 14 downTo 0) {
            val d = today.minusDays(back.toLong())
            if (d.dayOfWeek.value >= 6 && rnd.nextDouble() < 0.6) continue
            val sessions = if (back == 0) 3 else 2 + rnd.nextInt(5)
            var t = at(d, 9 * 60 + rnd.nextInt(30))
            repeat(sessions) {
                if (t.plus(Duration.ofMinutes(25)) > env.now) return@repeat
                val label = labels[rnd.nextInt(labels.size)]
                env.focus.update { timer, s -> FocusEngine.start(timer, s, t, label) }
                t = t.plus(Duration.ofMinutes(25))
                env.focus.update { timer, s -> FocusEngine.finish(timer, s, t) }
                env.focus.update { timer, s -> FocusEngine.skip(timer, s, t) }
                t = t.plus(Duration.ofMinutes(5))
            }
        }

        // Notes: three folders and notes edited over the last weeks.
        fun notesAt(day: LocalDate, minute: Int) =
            NotesRepository(env.db, java.time.Clock.fixed(minOf(at(day, minute), env.now), zone), env.notebook.files)
        var nextId = 1L
        fun b(type: BlockType, text: String = "", checked: Boolean = false, spans: List<Span> = emptyList(), indent: Int = 0) =
            Block(nextId++, type, text, spans, indent, checked)
        fun doc(vararg blocks: Block) = NoteDoc(blocks.toList())

        val n = notesAt(today.minusDays(20), 9 * 60)
        val islamic = n.createFolder("Islamic studies", null, "emoji:🕌", "green")
        val personal = n.createFolder("Personal", null, "material:home", "blue")
        val shopping = n.createFolder("Shopping", null, "emoji:🛒", "orange")

        notesAt(today.minusDays(18), 21 * 60).createNote(doc(
            b(BlockType.TITLE, "Tafsir — Surah Al-Kahf"),
            b(BlockType.BODY, "Four stories, four trials:"),
            b(BlockType.NUMBERED, "The people of the cave — trial of faith"),
            b(BlockType.NUMBERED, "The owner of two gardens — trial of wealth"),
            b(BlockType.NUMBERED, "Musa and Khidr — trial of knowledge"),
            b(BlockType.NUMBERED, "Dhul-Qarnayn — trial of power"),
            b(BlockType.QUOTE, "Recite it on Fridays: a light between the two Fridays."),
            b(BlockType.BODY, "Next week: verses 60–82, Musa and Khidr.", spans = listOf(Span(0, 10, SpanKind.BOLD))),
        ), islamic)
        notesAt(today.minusDays(4), 17 * 60).createNote(doc(
            b(BlockType.TITLE, "Arabic words this week"),
            b(BlockType.BULLET, "صبر (sabr) — patience"),
            b(BlockType.BULLET, "شكر (shukr) — gratitude"),
            b(BlockType.BULLET, "توكل (tawakkul) — trust in Allah"),
            b(BlockType.BULLET, "إحسان (ihsan) — excellence"),
            b(BlockType.BODY, "Review on Sunday", spans = listOf(Span(0, 16, SpanKind.HIGHLIGHT))),
        ), islamic)
        val goals = notesAt(today.minusDays(1), 22 * 60).createNote(doc(
            b(BlockType.TITLE, "Weekly goals"),
            b(BlockType.CHECK, "Fajr on time all week", checked = true),
            b(BlockType.CHECK, "Gym three times", checked = true),
            b(BlockType.CHECK, "Finish chapter 3 of Riyad as-Salihin"),
            b(BlockType.CHECK, "Call grandmother"),
            b(BlockType.CHECK, "No phone in bed"),
        ), personal)
        notesAt(today.minusDays(9), 20 * 60).createNote(doc(
            b(BlockType.TITLE, "Trip to Samarkand"),
            b(BlockType.SUBHEADING, "Places"),
            b(BlockType.DASHED, "Registan"),
            b(BlockType.DASHED, "Shah-i-Zinda"),
            b(BlockType.DASHED, "Bibi-Khanym Mosque"),
            b(BlockType.SUBHEADING, "Budget"),
            b(BlockType.BODY, "Train 2 × 180 000 = 360000", spans = listOf(Span(20, 26, SpanKind.MATH))),
            b(BlockType.BODY, "Hotel, 2 nights: book before November", spans = listOf(Span(17, 37, SpanKind.COLOR, "red"))),
        ), personal)
        notesAt(today, 16 * 60).createNote(doc(
            b(BlockType.TITLE, "Groceries"),
            b(BlockType.CHECK, "Bread", checked = true),
            b(BlockType.CHECK, "Rice (5 kg)", checked = true),
            b(BlockType.CHECK, "Tomatoes"),
            b(BlockType.CHECK, "Dates"),
            b(BlockType.CHECK, "Green tea"),
        ), shopping)
        notesAt(today.minusDays(6), 13 * 60).createNote(doc(
            b(BlockType.TITLE, "Books to read next"),
            b(BlockType.BULLET, "The Sealed Nectar — Safiur Rahman Mubarakpuri"),
            b(BlockType.BULLET, "Deep Work — Cal Newport"),
            b(BlockType.BULLET, "Kecha va kunduz — Cho‘lpon"),
        ), null)
        notesAt(today, 12 * 60).createNote(doc(
            b(BlockType.TITLE, "Idea"),
            b(BlockType.BODY, "Ask Aziz about the Arabic course on Saturday."),
        ), null, quick = true)
        env.notebook.setPinned(listOf(goals), true)

        // Export exactly as the app does, then prove the file reads back.
        val json = backup.exportJson()
        val parsed = backup.parse(json)
        assertThat(parsed).isInstanceOf(BackupParseResult.Valid::class.java)
        val out = File("build/demo/sakina-day-demo.json").apply { parentFile.mkdirs() }
        out.writeText(json)
        println("Demo backup: ${out.absolutePath} (${activities.size} activities, ${overrides.size} overrides, ${prayerLog.size} prayers, ${books.size} books)")
        assertThat(env.planner.observeActivities().first()).hasSize(activities.size)
    }
}
