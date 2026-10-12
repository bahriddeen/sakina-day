package so.mindful.data.backup

import androidx.room.withTransaction
import java.io.File
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import so.mindful.data.db.ActivityEntity
import so.mindful.data.db.BookEntity
import so.mindful.data.db.MindfulDatabase
import so.mindful.data.db.OccurrenceOverrideEntity
import so.mindful.data.db.PrayerLogEntity
import so.mindful.data.settings.AppSettings
import so.mindful.data.settings.SettingsRepository
import so.mindful.planner.RuleJson
import so.mindful.util.InstantSerializer
import so.mindful.util.MindfulJson

const val CURRENT_SCHEMA_VERSION = 1

@Serializable
data class BackupFile(
    val schemaVersion: Int,
    @Serializable(with = InstantSerializer::class) val exportedAt: Instant,
    val activities: List<ActivityEntity>,
    val overrides: List<OccurrenceOverrideEntity>,
    val prayerLog: List<PrayerLogEntity>,
    val books: List<BookEntity>,
    val settings: AppSettings,
)

data class BackupSummary(val exportedAt: Instant, val activities: Int, val books: Int, val prayerLogEntries: Int)

enum class BackupError { NOT_A_BACKUP, NEWER_VERSION, CORRUPT_DATA }

sealed interface BackupParseResult {
    data class Valid(val file: BackupFile, val summary: BackupSummary) : BackupParseResult
    data class Invalid(val error: BackupError) : BackupParseResult
}

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class SnapshotFile

@Singleton
class BackupManager @Inject constructor(
    private val db: MindfulDatabase,
    private val settings: SettingsRepository,
    @SnapshotFile private val snapshotFile: File,
    private val clock: Clock,
) {

    suspend fun exportJson(): String {
        val file = BackupFile(
            schemaVersion = CURRENT_SCHEMA_VERSION,
            exportedAt = clock.instant(),
            activities = db.activityDao().getAll(),
            overrides = db.overrideDao().getAll(),
            prayerLog = db.prayerLogDao().getAll(),
            books = db.bookDao().getAll(),
            settings = settings.current(),
        )
        return MindfulJson.encodeToString(BackupFile.serializer(), file)
    }

    /** Validates the whole file without touching stored data. */
    fun parse(json: String): BackupParseResult {
        val root = runCatching { MindfulJson.parseToJsonElement(json).jsonObject }.getOrNull()
            ?: return BackupParseResult.Invalid(BackupError.NOT_A_BACKUP)
        val version = root["schemaVersion"]?.jsonPrimitive?.intOrNull
            ?: return BackupParseResult.Invalid(BackupError.NOT_A_BACKUP)
        if (version > CURRENT_SCHEMA_VERSION) return BackupParseResult.Invalid(BackupError.NEWER_VERSION)
        if (version < 1) return BackupParseResult.Invalid(BackupError.NOT_A_BACKUP)
        val file = runCatching { MindfulJson.decodeFromJsonElement(BackupFile.serializer(), root) }.getOrNull()
            ?: return BackupParseResult.Invalid(BackupError.CORRUPT_DATA)
        val ids = file.activities.map { it.id }.toSet()
        val consistent = file.overrides.all { it.activityId in ids } &&
            file.activities.all { runCatching { RuleJson.decode(it.ruleJson) }.isSuccess } &&
            file.books.all { it.totalPages > 0 && it.currentPage in 0..it.totalPages }
        if (!consistent) return BackupParseResult.Invalid(BackupError.CORRUPT_DATA)
        return BackupParseResult.Valid(
            file,
            BackupSummary(file.exportedAt, file.activities.size, file.books.size, file.prayerLog.size),
        )
    }

    /** Replaces all data with [file], keeping a snapshot of the current data for [undoLast]. */
    suspend fun import(file: BackupFile) {
        writeSnapshot()
        replaceAll(file)
    }

    suspend fun resetAll() {
        writeSnapshot()
        replaceAll(BackupFile(CURRENT_SCHEMA_VERSION, clock.instant(), emptyList(), emptyList(), emptyList(), emptyList(), AppSettings()))
    }

    suspend fun undoLast(): Boolean {
        val json = withContext(Dispatchers.IO) { snapshotFile.takeIf { it.exists() }?.readText() } ?: return false
        val parsed = parse(json) as? BackupParseResult.Valid ?: return false
        replaceAll(parsed.file)
        withContext(Dispatchers.IO) { snapshotFile.delete() }
        return true
    }

    fun hasUndo(): Boolean = snapshotFile.exists()

    private suspend fun writeSnapshot() {
        val json = exportJson()
        withContext(Dispatchers.IO) { snapshotFile.writeText(json) }
    }

    private suspend fun replaceAll(file: BackupFile) {
        db.withTransaction {
            db.overrideDao().deleteAll()
            db.activityDao().deleteAll()
            db.prayerLogDao().deleteAll()
            db.bookDao().deleteAll()
            db.activityDao().insertAll(file.activities)
            db.overrideDao().insertAll(file.overrides)
            db.prayerLogDao().insertAll(file.prayerLog)
            db.bookDao().insertAll(file.books)
        }
        settings.replace(file.settings)
    }
}
