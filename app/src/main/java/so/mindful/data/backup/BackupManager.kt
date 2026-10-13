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
import kotlinx.serialization.json.JsonElement
import so.mindful.more.MiniAppBackup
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
    /** Each mini-app's own data, by [so.mindful.more.MiniAppBackup.key]. Absent in files from before the More hub. */
    val extras: Map<String, JsonElement> = emptyMap(),
    /** Pages read per day and day notes (schema v6); absent in older files. */
    val bookLog: List<so.mindful.data.db.BookLogEntity> = emptyList(),
    val notes: List<so.mindful.data.db.NoteEntity> = emptyList(),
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
    private val miniApps: Set<@JvmSuppressWildcards MiniAppBackup>,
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
            extras = miniApps.associate { it.key to it.export() },
            bookLog = db.bookDao().getAllLogs(),
            notes = db.noteDao().getAll(),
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
            file.books.all { it.totalPages > 0 && it.currentPage in 0..it.totalPages } &&
            miniApps.all { m -> file.extras[m.key]?.let(m::isValid) ?: true } &&
            file.bookLog.all { log -> log.pages > 0 && file.books.any { it.id == log.bookId } } &&
            file.notes.all { it.text.isNotBlank() }
        if (!consistent) return BackupParseResult.Invalid(BackupError.CORRUPT_DATA)
        return BackupParseResult.Valid(
            file,
            BackupSummary(file.exportedAt, file.activities.size, file.books.size, file.prayerLog.size),
        )
    }

    /** Replaces all data with [file], keeping a snapshot of the current data for [undoLast]. */
    suspend fun import(file: BackupFile) {
        writeSnapshot()
        replaceAll(file, clearMissingMiniApps = false)
    }

    suspend fun resetAll() {
        writeSnapshot()
        replaceAll(
            BackupFile(CURRENT_SCHEMA_VERSION, clock.instant(), emptyList(), emptyList(), emptyList(), emptyList(), AppSettings()),
            clearMissingMiniApps = true,
        )
    }

    suspend fun undoLast(): Boolean {
        val json = withContext(Dispatchers.IO) { snapshotFile.takeIf { it.exists() }?.readText() } ?: return false
        val parsed = parse(json) as? BackupParseResult.Valid ?: return false
        replaceAll(parsed.file, clearMissingMiniApps = false)
        withContext(Dispatchers.IO) { snapshotFile.delete() }
        return true
    }

    fun hasUndo(): Boolean = snapshotFile.exists()

    private suspend fun writeSnapshot() {
        val json = exportJson()
        withContext(Dispatchers.IO) { snapshotFile.writeText(json) }
    }

    /**
     * [clearMissingMiniApps] false: a mini-app with no data in [file] (a file from before it existed) keeps
     * what it has, so importing an old backup never wipes, say, the Qazo tracker. Reset passes true.
     */
    private suspend fun replaceAll(file: BackupFile, clearMissingMiniApps: Boolean) {
        db.withTransaction {
            db.overrideDao().deleteAll()
            db.activityDao().deleteAll()
            db.prayerLogDao().deleteAll()
            db.bookDao().deleteAll()
            db.activityDao().insertAll(file.activities)
            db.overrideDao().insertAll(file.overrides)
            db.prayerLogDao().insertAll(file.prayerLog)
            db.bookDao().insertAll(file.books)
            db.bookDao().deleteAllLogs()
            db.bookDao().insertLogs(file.bookLog)
            db.noteDao().deleteAll()
            db.noteDao().insertAll(file.notes)
            for (m in miniApps) {
                val data = file.extras[m.key]
                if (data != null || clearMissingMiniApps) m.restore(data)
            }
        }
        settings.replace(file.settings)
        miniApps.forEach { it.afterRestore() }
    }
}
