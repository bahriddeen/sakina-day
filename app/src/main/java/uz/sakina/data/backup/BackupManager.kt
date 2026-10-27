package uz.sakina.data.backup

import androidx.room.withTransaction
import java.io.File
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import uz.sakina.more.MiniAppBackup
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import uz.sakina.data.db.ActivityEntity
import uz.sakina.data.db.BookEntity
import uz.sakina.data.db.MindfulDatabase
import uz.sakina.data.db.OccurrenceOverrideEntity
import uz.sakina.data.db.PrayerLogEntity
import uz.sakina.data.db.toDomain
import uz.sakina.data.settings.AppSettings
import uz.sakina.data.settings.SettingsRepository
import uz.sakina.util.InstantSerializer
import uz.sakina.util.MindfulJson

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
    /** Each mini-app's own data, by [uz.sakina.more.MiniAppBackup.key]. Absent in files from before the More hub. */
    val extras: Map<String, JsonElement> = emptyMap(),
    /** Pages read per day and day notes (schema v6); absent in older files. */
    val bookLog: List<uz.sakina.data.db.BookLogEntity> = emptyList(),
    val notes: List<uz.sakina.data.db.NoteEntity> = emptyList(),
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

    /** Off the main thread: with Notes pictures and recordings in it, the file can run to megabytes. */
    suspend fun exportJson(): String = withContext(Dispatchers.Default) {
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
        MindfulJson.encodeToString(BackupFile.serializer(), file)
    }

    /** Validates the whole file without touching stored data. Heavy for a large file: call it off the main thread. */
    fun parse(json: String): BackupParseResult {
        // A leading byte-order mark: some Windows editors add one when they save a UTF-8 file.
        val root = runCatching { MindfulJson.parseToJsonElement(json.removePrefix("\uFEFF")).jsonObject }.getOrNull()
            ?: return BackupParseResult.Invalid(BackupError.NOT_A_BACKUP)
        val version = root["schemaVersion"]?.jsonPrimitive?.intOrNull
            ?: return BackupParseResult.Invalid(BackupError.NOT_A_BACKUP)
        if (version > CURRENT_SCHEMA_VERSION) return BackupParseResult.Invalid(BackupError.NEWER_VERSION)
        if (version < 1) return BackupParseResult.Invalid(BackupError.NOT_A_BACKUP)
        val file = runCatching { MindfulJson.decodeFromJsonElement(BackupFile.serializer(), root) }.getOrNull()
            ?: return BackupParseResult.Invalid(BackupError.CORRUPT_DATA)
        val ids = file.activities.map { it.id }.toSet()
        val consistent = file.overrides.all { it.activityId in ids } &&
            // Everything a read of the activity checks (its rule and anchor), so nothing that imports breaks later.
            file.activities.all { runCatching { it.toDomain() }.isSuccess } &&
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

    /**
     * Replaces all data with [file], keeping a snapshot of the current data for [undoLast]. Like [resetAll] and
     * [undoLast], it finishes once started even if the screen that started it goes away (Back, a rotation): stopping
     * after the data but before the settings would mix the file with the phone.
     */
    suspend fun import(file: BackupFile) = withContext(NonCancellable) {
        writeSnapshot()
        replaceAll(file, clearMissingMiniApps = false)
    }

    suspend fun resetAll() = withContext(NonCancellable) {
        writeSnapshot()
        replaceAll(
            BackupFile(CURRENT_SCHEMA_VERSION, clock.instant(), emptyList(), emptyList(), emptyList(), emptyList(), AppSettings()),
            clearMissingMiniApps = true,
        )
    }

    suspend fun undoLast(): Boolean = withContext(NonCancellable) {
        val json = withContext(Dispatchers.IO) { snapshotFile.takeIf { it.exists() }?.readText() } ?: return@withContext false
        val parsed = withContext(Dispatchers.Default) { parse(json) } as? BackupParseResult.Valid ?: return@withContext false
        replaceAll(parsed.file, clearMissingMiniApps = false)
        withContext(Dispatchers.IO) { snapshotFile.delete() }
        true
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
