package uz.sakina.testing

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.nio.file.Files
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import uz.sakina.data.BookRepository
import uz.sakina.data.PlannerRepository
import uz.sakina.data.db.MindfulDatabase
import uz.sakina.data.settings.SettingsRepository
import uz.sakina.prayer.CalcMethod
import uz.sakina.ui.state.DayStateSource

/** In-memory database, temp settings store and a fixed clock at Tashkent, Tuesday 2026-10-13 23:11 (after Isha). */
class TestEnv(now: String = "2026-10-13T23:11") {
    val zone: ZoneId = ZoneId.of("Asia/Tashkent")
    val clock: Clock = Clock.fixed(LocalDateTime.parse(now).atZone(zone).toInstant(), zone)
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val dir: File = Files.createTempDirectory("mindful").toFile()
    val db: MindfulDatabase = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MindfulDatabase::class.java)
        .allowMainThreadQueries().build()
    val store = PreferenceDataStoreFactory.create(scope = scope) { File(dir, "s.preferences_pb") }
    val settings = SettingsRepository(store)
    val planner = PlannerRepository(db)
    val books = BookRepository(db)
    val notes = uz.sakina.data.NoteRepository(db)
    val qazo = uz.sakina.qazo.data.QazoRepository(db)
    val focus = uz.sakina.focus.data.FocusRepository(db)
    val alarms = uz.sakina.alarm.data.AlarmRepository(db)
    val notebook = uz.sakina.notes.data.NotesRepository(db, clock, uz.sakina.notes.data.NoteFiles(File(dir, "notes").apply { mkdirs() }))
    val dayState = DayStateSource(settings, clock)
    /** Give this to every Notes screen's view model: what it saves on the way out is waited for in [close]. */
    val writer = uz.sakina.notes.NotesWriter()
    val now: Instant get() = clock.instant()

    init {
        installMainOnce()
        runBlocking {
            settings.update { it.copy(city = "Tashkent", latitude = 41.31, longitude = 69.28, timezone = zone.id, method = CalcMethod.ISNA) }
        }
    }

    private val viewModels = androidx.lifecycle.ViewModelStore()
    private var vmCount = 0

    /** Creates a ViewModel that is cleared (its coroutines cancelled) in [close], like leaving a screen. */
    fun <T : androidx.lifecycle.ViewModel> vm(create: () -> T): T {
        val vm = create()
        viewModels.put("vm-${vmCount++}", vm)
        return vm
    }

    fun close() {
        viewModels.clear()
        // Leaving a note saves it after its screen is gone; on a closed database that fails in whichever test comes next.
        runBlocking { withTimeout(5_000) { writer.scope.coroutineContext.job.children.forEach { it.join() } } }
        db.close()
        scope.cancel()
        dir.deleteRecursively()
        // Main stays installed: ViewModels from a finished test may still be emitting, and swapping
        // Dispatchers.Main underneath them throws "used concurrently with setting it".
    }

    private companion object {
        @Volatile private var mainInstalled = false

        @Synchronized fun installMainOnce() {
            if (!mainInstalled) {
                Dispatchers.setMain(Dispatchers.Unconfined)
                mainInstalled = true
            }
        }
    }
}

/** Waits (up to 5 s) for the first value matching [predicate]. */
fun <T> Flow<T>.await(predicate: (T) -> Boolean): T = runBlocking { withTimeout(5_000) { first(predicate) } }
