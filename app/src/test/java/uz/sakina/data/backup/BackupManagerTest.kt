package uz.sakina.data.backup

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import uz.sakina.data.BookRepository
import uz.sakina.data.PlannerRepository
import uz.sakina.data.db.MindfulDatabase
import uz.sakina.data.settings.SettingsRepository
import uz.sakina.planner.Activity
import uz.sakina.planner.Anchor
import uz.sakina.planner.Category
import uz.sakina.planner.OccurrenceStatus
import uz.sakina.planner.RecurrenceRule
import uz.sakina.prayer.Prayer

@RunWith(AndroidJUnit4::class)
class BackupManagerTest {
    @get:Rule val tmp = TemporaryFolder()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val clock = Clock.fixed(Instant.ofEpochMilli(1_791_900_000_000), ZoneOffset.UTC)
    private val day = LocalDate.of(2026, 10, 13)
    private val opened = mutableListOf<MindfulDatabase>()

    private inner class Env(name: String) {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MindfulDatabase::class.java)
            .allowMainThreadQueries().build().also { opened += it }
        val settings = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { File(tmp.root, "$name.preferences_pb") })
        val planner = PlannerRepository(db)
        val books = BookRepository(db)
        val backup = BackupManager(db, settings, File(tmp.root, "$name-snapshot.json"), clock, emptySet())
    }

    @After fun tearDown() {
        opened.forEach { it.close() }
        scope.cancel()
    }

    private suspend fun Env.seed() {
        val id = planner.saveActivity(
            Activity(0, "Gym", Category.PHYSICAL, Anchor.AfterPrayer(Prayer.ISHA), 90, RecurrenceRule.Weekly(setOf(2, 4)), day, null, 0, clock.instant()),
        )
        planner.setStatus(id, day, OccurrenceStatus.DONE, clock.instant())
        planner.setPrayed(day, Prayer.FAJR, true, clock.instant())
        val bookId = books.addBook("Fotimaning bolasi", 176, clock.instant())
        books.advance(bookId, 12, clock.instant(), day)
        uz.sakina.data.NoteRepository(db).save(uz.sakina.data.db.NoteOwner.BOOK, bookId, day, "Chapter 2", clock.instant())
        uz.sakina.data.NoteRepository(db).save(uz.sakina.data.db.NoteOwner.HABIT, id, day, "Felt strong", clock.instant())
        settings.update { it.copy(city = "Andijon", latitude = 40.78, longitude = 72.34) }
    }

    @Test fun roundTripReproducesIdenticalData() = runBlocking {
        val a = Env("a").apply { seed() }
        val json = a.backup.exportJson()
        val parsed = a.backup.parse(json) as BackupParseResult.Valid
        assertThat(parsed.summary.activities).isEqualTo(1)
        assertThat(parsed.summary.books).isEqualTo(1)

        val b = Env("b")
        b.backup.import(parsed.file)
        assertThat(b.backup.exportJson()).isEqualTo(json)
        assertThat(b.settings.current().city).isEqualTo("Andijon")
        // Notes and pages per day travel too.
        val bookId = b.books.observeBooks().first().single().id
        assertThat(b.books.observeLog(bookId).first().single().pages).isEqualTo(12)
        assertThat(uz.sakina.data.NoteRepository(b.db).observe(uz.sakina.data.db.NoteOwner.BOOK, bookId).first().single().text).isEqualTo("Chapter 2")
        assertThat(uz.sakina.data.NoteRepository(b.db).observe(uz.sakina.data.db.NoteOwner.HABIT, 1).first().single().text).isEqualTo("Felt strong")
    }

    @Test fun rejectsTruncatedNewerAndInconsistentFiles() = runBlocking {
        val a = Env("a").apply { seed() }
        val json = a.backup.exportJson()
        assertThat((a.backup.parse("hello") as BackupParseResult.Invalid).error).isEqualTo(BackupError.NOT_A_BACKUP)
        assertThat((a.backup.parse(json.dropLast(40)) as BackupParseResult.Invalid).error).isEqualTo(BackupError.NOT_A_BACKUP)
        val newer = json.replace("\"schemaVersion\":1", "\"schemaVersion\":99")
        assertThat((a.backup.parse(newer) as BackupParseResult.Invalid).error).isEqualTo(BackupError.NEWER_VERSION)
        val orphan = json.replace("\"activityId\":1", "\"activityId\":777")
        assertThat((a.backup.parse(orphan) as BackupParseResult.Invalid).error).isEqualTo(BackupError.CORRUPT_DATA)
        // Parsing never touches stored data.
        assertThat(a.planner.observeActivities().first()).hasSize(1)
        assertThat(a.backup.hasUndo()).isFalse()
    }

    @Test fun textInEveryScriptSurvivesTheFile() = runBlocking {
        val a = Env("a")
        val title = "Qurʼon oʻqish · Çorşanba gʻöğ · Чтение Корана 🕌 \"tafsir\" \\ end"
        val note = "Первая строка\nIkkinchi qator ʻ’‘\r\n🤲 \"quoted\" \t tab"
        val id = a.planner.saveActivity(
            Activity(0, title, Category.SPIRITUAL, Anchor.AfterPrayer(Prayer.FAJR), 15, RecurrenceRule.Daily, day, null, 0, clock.instant()),
        )
        uz.sakina.data.NoteRepository(a.db).save(uz.sakina.data.db.NoteOwner.HABIT, id, day, note, clock.instant())
        a.books.addBook("Saodat asri qissalari — «Ёқубий»", 300, clock.instant())
        a.settings.update { it.copy(displayName = "Oʻgʻiloy 👋", city = "Санкт-Петербург") }

        // Written and read back the way Settings does: UTF-8 bytes through a file.
        val bytes = a.backup.exportJson().toByteArray()
        val b = Env("b")
        b.backup.import((b.backup.parse(bytes.decodeToString()) as BackupParseResult.Valid).file)
        assertThat(b.planner.observeActivities().first().single().title).isEqualTo(title)
        assertThat(uz.sakina.data.NoteRepository(b.db).observe(uz.sakina.data.db.NoteOwner.HABIT, id).first().single().text).isEqualTo(note)
        assertThat(b.books.observeBooks().first().single().title).isEqualTo("Saodat asri qissalari — «Ёқубий»")
        assertThat(b.settings.current().displayName).isEqualTo("Oʻgʻiloy 👋")
        assertThat(b.settings.current().city).isEqualTo("Санкт-Петербург")
    }

    @Test fun aFileSavedWithAByteOrderMarkImports() = runBlocking {
        val a = Env("a").apply { seed() }
        // Some Windows editors put U+FEFF in front of a UTF-8 file they save.
        assertThat(a.backup.parse("﻿" + a.backup.exportJson())).isInstanceOf(BackupParseResult.Valid::class.java)
    }

    @Test fun rejectsAnActivityTheAppCouldNotRead() = runBlocking {
        val a = Env("a").apply { seed() }
        val json = a.backup.exportJson()
        assertThat(json).contains("\"anchorPrayer\":\"ISHA\",\"fixedMinuteOfDay\":null")
        // Sunrise can't anchor a task, and a minute of day runs 0..1439; imported, either would break every read.
        val sunrise = json.replace("\"anchorPrayer\":\"ISHA\"", "\"anchorPrayer\":\"SUNRISE\"")
        val midnight = json.replace("\"anchorPrayer\":\"ISHA\",\"fixedMinuteOfDay\":null", "\"anchorPrayer\":null,\"fixedMinuteOfDay\":1440")
        assertThat(a.backup.parse(sunrise)).isEqualTo(BackupParseResult.Invalid(BackupError.CORRUPT_DATA))
        assertThat(a.backup.parse(midnight)).isEqualTo(BackupParseResult.Invalid(BackupError.CORRUPT_DATA))
        // The same activity at 23:59 is fine.
        assertThat(a.backup.parse(midnight.replace("\"fixedMinuteOfDay\":1440", "\"fixedMinuteOfDay\":1439")))
            .isInstanceOf(BackupParseResult.Valid::class.java)
    }

    @Test fun anImportWhoseScreenGoesAwayStillFinishes() = runBlocking {
        val a = Env("a").apply { seed() }
        val file = (a.backup.parse(a.backup.exportJson()) as BackupParseResult.Valid).file
        val b = Env("b")
        var job: kotlinx.coroutines.Job? = null
        // Back or a rotation while the import runs cancels the screen's scope, here half-way through the transaction.
        val leaving = object : uz.sakina.more.MiniAppBackup {
            override val key = "leaving"
            override suspend fun export(): kotlinx.serialization.json.JsonElement = kotlinx.serialization.json.JsonObject(emptyMap())
            override fun isValid(data: kotlinx.serialization.json.JsonElement) = true
            override suspend fun restore(data: kotlinx.serialization.json.JsonElement?) { job?.cancel() }
        }
        val backup = BackupManager(b.db, b.settings, File(tmp.root, "leaving-snapshot.json"), clock, setOf(leaving))
        val running = launch { backup.import(file.copy(extras = mapOf("leaving" to kotlinx.serialization.json.JsonObject(emptyMap())))) }
        job = running
        running.join()
        // All of it or none of it, never the file's data with the phone's settings: once started, it finishes.
        assertThat(b.planner.observeActivities().first().map { it.title }).containsExactly("Gym")
        assertThat(b.settings.current().city).isEqualTo("Andijon")
    }

    @Test fun resetThenUndoRestoresEverything() = runBlocking {
        val a = Env("a").apply { seed() }
        val before = a.backup.exportJson()
        a.backup.resetAll()
        assertThat(a.planner.observeActivities().first()).isEmpty()
        assertThat(a.settings.current().city).isEmpty()
        assertThat(a.backup.hasUndo()).isTrue()
        assertThat(a.backup.undoLast()).isTrue()
        assertThat(a.backup.exportJson()).isEqualTo(before)
        assertThat(a.backup.hasUndo()).isFalse()
        assertThat(a.backup.undoLast()).isFalse()
    }
}
