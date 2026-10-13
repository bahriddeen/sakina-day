package so.mindful.testing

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
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import so.mindful.data.BookRepository
import so.mindful.data.PlannerRepository
import so.mindful.data.db.MindfulDatabase
import so.mindful.data.settings.SettingsRepository
import so.mindful.prayer.CalcMethod
import so.mindful.ui.state.DayStateSource

/** In-memory database, temp settings store and a fixed clock at Tashkent, Tuesday 2026-10-13 23:11 (after Isha). */
class TestEnv(now: String = "2026-10-13T23:11") {
    val zone: ZoneId = ZoneId.of("Asia/Tashkent")
    val clock: Clock = Clock.fixed(LocalDateTime.parse(now).atZone(zone).toInstant(), zone)
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val dir: File = Files.createTempDirectory("mindful").toFile()
    val db: MindfulDatabase = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MindfulDatabase::class.java)
        .allowMainThreadQueries().build()
    val settings = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { File(dir, "s.preferences_pb") })
    val planner = PlannerRepository(db)
    val books = BookRepository(db)
    val dayState = DayStateSource(settings, clock)
    val now: Instant get() = clock.instant()

    init {
        Dispatchers.setMain(Dispatchers.Unconfined)
        runBlocking {
            settings.update { it.copy(city = "Tashkent", latitude = 41.31, longitude = 69.28, timezone = zone.id, method = CalcMethod.ISNA) }
        }
    }

    fun close() {
        db.close()
        scope.cancel()
        dir.deleteRecursively()
        Dispatchers.resetMain()
    }
}

/** Waits (up to 5 s) for the first value matching [predicate]. */
fun <T> Flow<T>.await(predicate: (T) -> Boolean): T = runBlocking { withTimeout(5_000) { first(predicate) } }
