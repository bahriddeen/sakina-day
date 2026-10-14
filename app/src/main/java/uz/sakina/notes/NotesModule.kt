package uz.sakina.notes

import uz.sakina.ui.icons.Cupertino
import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import androidx.room.withTransaction
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.io.File
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import uz.sakina.R
import uz.sakina.data.db.MindfulDatabase
import uz.sakina.more.MiniApp
import uz.sakina.more.MiniAppBackup
import uz.sakina.more.MiniAppLifecycle
import uz.sakina.more.MiniAppStatus
import uz.sakina.notes.data.NoteFiles
import uz.sakina.notes.data.NotesFolderEntity
import uz.sakina.notes.data.NotesNoteEntity
import uz.sakina.notes.data.NotesRepository
import uz.sakina.notes.data.NotesSettingsEntity
import uz.sakina.notes.data.withoutLock
import uz.sakina.notes.ui.AddToNoteRoute
import uz.sakina.notes.ui.AddToNoteScreen
import uz.sakina.notes.ui.FoldersScreen
import uz.sakina.notes.ui.MathGuideRoute
import uz.sakina.notes.ui.MathGuideScreen
import uz.sakina.notes.ui.NoteListRoute
import uz.sakina.notes.ui.NoteListScreen
import uz.sakina.notes.ui.NotesRoute
import uz.sakina.notes.ui.NotesSettingsRoute
import uz.sakina.notes.ui.NotesSettingsScreen
import uz.sakina.notes.ui.editor.NoteEditorRoute
import uz.sakina.notes.ui.editor.NoteEditorScreen
import uz.sakina.util.MindfulJson

/** Saves that must finish after the screen that started them is gone (leaving a note saves it). */
@Singleton
class NotesWriter @Inject constructor() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}

class NotesMiniApp @Inject constructor(private val repo: NotesRepository) : MiniApp {
    override val id = NOTES_ID
    override val order = 30
    override val title = R.string.notes_app_title
    override val description = R.string.notes_description
    override val icon: ImageVector = Cupertino.SquarePencil
    override val route: Any = NotesRoute

    override fun status(): Flow<MiniAppStatus?> = combine(repo.rows, repo.folders) { rows, folders ->
        when {
            rows.isEmpty() -> MiniAppStatus(null, R.string.notes_status_empty)
            else -> MiniAppStatus(null, R.string.notes_status, listOf(rows.size, folders.size))
        }
    }

    /** "quick": a new Quick Note (the Quick Settings tile); "share/<text>": add shared text to a note. */
    override fun deepLink(path: String): Any? = when {
        path == "quick" -> NoteEditorRoute(quick = true)
        path.startsWith("share/") -> AddToNoteRoute(path.removePrefix("share/"))
        else -> null
    }

    override fun NavGraphBuilder.screens(nav: NavController) {
        composable<NotesRoute> {
            FoldersScreen(
                onBack = { nav.popBackStack() },
                onOpenList = { scope, folderId -> nav.navigate(NoteListRoute(scope.name, folderId)) },
                onOpenNote = { nav.navigate(NoteEditorRoute(noteId = it)) },
                onNewNote = { nav.navigate(NoteEditorRoute()) },
                onOpenSettings = { nav.navigate(NotesSettingsRoute) },
            )
        }
        composable<NoteListRoute> { back ->
            val r = back.toRoute<NoteListRoute>()
            NoteListScreen(
                onBack = { nav.popBackStack() },
                onOpenNote = { nav.navigate(NoteEditorRoute(noteId = it)) },
                onNewNote = { folderId, quick -> nav.navigate(NoteEditorRoute(folderId = folderId, quick = quick)) },
                onOpenFolder = { nav.navigate(NoteListRoute(NoteScope.FOLDER.name, it)) },
                key = r,
                onOpenSettings = { nav.navigate(NotesSettingsRoute) },
            )
        }
        composable<NoteEditorRoute> { back ->
            NoteEditorScreen(
                onBack = { nav.popBackStack() },
                onOpenNote = { nav.navigate(NoteEditorRoute(noteId = it)) },
                onNewNote = { folderId -> nav.navigate(NoteEditorRoute(folderId = folderId)) { popUpTo<NoteEditorRoute> { inclusive = true } } },
                onOpenMathGuide = { nav.navigate(MathGuideRoute) },
                key = back.toRoute<NoteEditorRoute>(),
            )
        }
        composable<NotesSettingsRoute> { NotesSettingsScreen(onBack = { nav.popBackStack() }, onOpenMathGuide = { nav.navigate(MathGuideRoute) }) }
        composable<MathGuideRoute> { MathGuideScreen(onBack = { nav.popBackStack() }) }
        composable<AddToNoteRoute> { back ->
            AddToNoteScreen(
                text = back.toRoute<AddToNoteRoute>().text,
                onDone = { noteId -> nav.navigate(NoteEditorRoute(noteId = noteId)) { popUpTo<AddToNoteRoute> { inclusive = true } } },
                onBack = { nav.popBackStack() },
            )
        }
    }

    companion object {
        const val NOTES_ID = "notes"
    }
}

/** Empties Recently Deleted after 30 days (on app start, boot and update). */
class NotesLifecycle @Inject constructor(private val repo: NotesRepository) : MiniAppLifecycle {
    override suspend fun restore() {
        repo.clearLocks()
        repo.purgeExpired()
    }
}

@Serializable
data class NotesBackupData(
    val settings: NotesSettingsEntity? = null,
    val folders: List<NotesFolderEntity> = emptyList(),
    val notes: List<NotesNoteEntity> = emptyList(),
    /** Attachment files by id, Base64. */
    val files: Map<String, String> = emptyMap(),
)

/** Notes, folders, settings and attachment files. */
class NotesBackup @Inject constructor(private val db: MindfulDatabase, private val files: NoteFiles) : MiniAppBackup {
    private val dao = db.notesDao()
    override val key = "notes"

    override suspend fun export(): JsonElement = withContext(Dispatchers.IO) {
        val notes = dao.getAllNotes()
        val used = notes.flatMap { it.files.split(',') }.filter { it.isNotEmpty() && NoteFiles.isValidId(it) }.toSet()
        val enc = Base64.getEncoder()
        MindfulJson.encodeToJsonElement(
            NotesBackupData.serializer(),
            NotesBackupData(
                settings = dao.getSettings(),
                folders = dao.getFolders(),
                notes = notes,
                files = used.mapNotNull { id -> files.file(id).takeIf { it.exists() }?.let { id to enc.encodeToString(it.readBytes()) } }.toMap(),
            ),
        )
    }

    override fun isValid(data: JsonElement): Boolean {
        val d = runCatching { MindfulJson.decodeFromJsonElement(NotesBackupData.serializer(), data) }.getOrNull() ?: return false
        val folderIds = d.folders.map { it.id }.toSet()
        return folderIds.size == d.folders.size &&
            d.notes.map { it.id }.distinct().size == d.notes.size &&
            d.folders.all { it.parentId == null || it.parentId in folderIds } &&
            d.notes.all { n -> n.files.split(',').all { it.isEmpty() || NoteFiles.isValidId(it) } } &&
            d.files.keys.all(NoteFiles::isValidId)
    }

    override suspend fun restore(data: JsonElement?) = db.withTransaction {
        dao.clearNotes(); dao.clearFolders(); dao.clearSettings()
        val d = data?.let { MindfulJson.decodeFromJsonElement(NotesBackupData.serializer(), it) } ?: return@withTransaction
        d.settings?.let { dao.upsertSettings(it) }
        d.folders.forEach { dao.insertFolder(it) }
        dao.insertNotes(d.notes.map { it.withoutLock() })
        val dec = Base64.getDecoder()
        withContext(Dispatchers.IO) {
            files.dir.mkdirs()
            for ((id, b64) in d.files) runCatching { File(files.dir, id).writeBytes(dec.decode(b64)) }
        }
    }

    /** Files of notes that weren't in the backup go once the import has committed. */
    override suspend fun afterRestore() = withContext(Dispatchers.IO) {
        val used = dao.allFiles().flatMap { it.split(',') }.filter { it.isNotEmpty() }.toSet()
        files.delete(files.all().filter { it !in used })
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class NotesModule {
    @Binds @IntoSet abstract fun miniApp(app: NotesMiniApp): MiniApp
    @Binds @IntoSet abstract fun lifecycle(l: NotesLifecycle): MiniAppLifecycle
    @Binds @IntoSet abstract fun backup(b: NotesBackup): MiniAppBackup

    companion object {
        @Provides @Singleton
        fun files(@ApplicationContext context: Context): NoteFiles = NoteFiles(File(context.filesDir, "notes").apply { mkdirs() })
    }
}
