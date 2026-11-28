package uz.sakina.notes.ui

import uz.sakina.ui.icons.Cupertino
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.sakina.R
import uz.sakina.notes.FolderLine
import uz.sakina.notes.NoteLists
import uz.sakina.notes.NoteScope
import uz.sakina.notes.data.NoteRow
import uz.sakina.notes.data.NotesFolderEntity
import uz.sakina.notes.data.NotesRepository
import uz.sakina.notes.data.NotesWelcome
import uz.sakina.notes.doc.WelcomeTexts

data class FoldersUi(
    val all: Int = 0,
    val pinned: Int = 0,
    val quick: Int = 0,
    val trash: Int = 0,
    val lines: List<FolderLine> = emptyList(),
    val folders: List<NotesFolderEntity> = emptyList(),
)

@HiltViewModel
class FoldersViewModel @Inject constructor(
    private val repo: NotesRepository,
    private val clock: Clock,
    dayState: uz.sakina.ui.state.DayStateSource,
    private val welcome: NotesWelcome,
) : ViewModel() {
    val query = MutableStateFlow("")
    private val expanded = MutableStateFlow<Set<Long>>(emptySet())
    /** The app's today and timezone for "Today", "Yesterday" and times on rows; rolls over at the app's midnight. */
    val day: StateFlow<uz.sakina.ui.state.AppDay> = dayState.day
        .stateIn(viewModelScope, SharingStarted.Eagerly, uz.sakina.ui.state.AppDay(LocalDate.now(clock), clock.zone))
    fun file(id: String): File = repo.files.file(id)

    val ui: StateFlow<FoldersUi> = combine(repo.folders, repo.rows, repo.deletedRows, repo.deletedFolders, expanded) { folders, rows, deleted, deletedFolders, open ->
        FoldersUi(
            all = rows.size,
            pinned = rows.count { it.pinned },
            quick = rows.count { it.quick },
            trash = deleted.size + deletedFolders.count { f -> deletedFolders.none { it.id == f.parentId } },
            lines = NoteLists.folderLines(folders, rows, open),
            folders = folders,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FoldersUi())

    /** Search results across all notes; null while the search field is empty. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val results: StateFlow<List<NoteRow>?> = query.flatMapLatest { q ->
        if (q.isBlank()) flowOf(null) else repo.search(q).map { NoteLists.sorted(it, uz.sakina.notes.data.NoteSort.EDITED, true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Someone with no notes finds the welcome note, once; [texts] are in the screen's language. */
    fun addWelcomeNote(texts: WelcomeTexts) {
        viewModelScope.launch { welcome.addOnce(texts) }
    }

    fun toggle(id: Long) = expanded.update { if (id in it) it - id else it + id }

    suspend fun save(d: FolderDraft): Boolean {
        if (repo.nameTaken(d.name, d.parentId, d.id)) return false
        if (d.id == null) {
            repo.createFolder(d.name, d.parentId, d.iconKey, d.colorKey)
            d.parentId?.let { p -> expanded.update { it + p } }
        } else {
            repo.updateFolder(d.id, d.name, d.iconKey, d.colorKey)
        }
        return true
    }

    fun move(id: Long, parent: Long?) = viewModelScope.launch {
        if (repo.moveFolder(id, parent)) parent?.let { p -> expanded.update { it + p } }
    }

    fun delete(id: Long) = viewModelScope.launch { repo.deleteFolder(id) }
}

@Composable
fun FoldersScreen(
    onBack: () -> Unit,
    onOpenList: (NoteScope, Long?) -> Unit,
    onOpenNote: (Long) -> Unit,
    onNewNote: () -> Unit,
    onOpenSettings: () -> Unit,
    vm: FoldersViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val appDay by vm.day.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<FolderDraft?>(null) }
    var menuFor by remember { mutableStateOf<NotesFolderEntity?>(null) }
    var moving by remember { mutableStateOf<NotesFolderEntity?>(null) }
    var deleting by remember { mutableStateOf<NotesFolderEntity?>(null) }
    var editMode by rememberSaveable { mutableStateOf(false) }
    val resources = LocalContext.current.resources
    LaunchedEffect(Unit) { vm.addWelcomeNote(welcomeTexts(resources)) }
    FoldersContent(
        editMode = editMode,
        onToggleEdit = { editMode = !editMode },
        onEditFolder = { f -> editing = FolderDraft(f.id, f.parentId, f.name, f.iconKey, f.colorKey) },
        onDeleteFolder = { deleting = it },
        onMoveFolder = { moving = it },
        ui = ui,
        query = query,
        results = results,
        zone = appDay.zone,
        today = appDay.today,
        fileFor = vm::file,
        onQuery = { vm.query.value = it },
        onBack = onBack,
        onOpenList = onOpenList,
        onOpenNote = onOpenNote,
        onNewNote = onNewNote,
        onNewFolder = { editing = FolderDraft() },
        onOpenSettings = onOpenSettings,
        onToggle = vm::toggle,
        onFolderMenu = { menuFor = it },
    )
    menuFor?.let { f ->
        ActionSheet(
            f.name,
            listOf(
                SheetAction(stringResource(R.string.notes_edit_folder), Cupertino.Pencil) { editing = FolderDraft(f.id, f.parentId, f.name, f.iconKey, f.colorKey) },
                SheetAction(stringResource(R.string.notes_add_subfolder), Cupertino.FolderBadgePlus) { editing = FolderDraft(parentId = f.id) },
                SheetAction(stringResource(R.string.notes_move_folder), Cupertino.Folder) { moving = f },
                SheetAction(stringResource(R.string.notes_delete_folder), Cupertino.Trash, destructive = true) { deleting = f },
            ),
            onDismiss = { menuFor = null },
        )
    }
    editing?.let { d -> FolderEditorSheet(d, onSave = vm::save, onDismiss = { editing = null }) }
    moving?.let { f ->
        FolderPickerSheet(
            stringResource(R.string.notes_move_folder), ui.folders, stringResource(R.string.notes_top_level), f.parentId,
            onPick = { vm.move(f.id, it) }, onDismiss = { moving = null }, exclude = f.id,
        )
    }
    deleting?.let { f ->
        NotesConfirm(
            stringResource(R.string.notes_delete_folder_q, f.name), stringResource(R.string.notes_delete_folder_desc),
            stringResource(R.string.notes_delete), onConfirm = { vm.delete(f.id) }, onDismiss = { deleting = null },
        )
    }
}

/**
 * The Folders home, laid out like the reference app: "Edit" at the top, All Notes with the folders in the first
 * card, Pinned, Recently Deleted and Settings in the second, new folder and new note at the bottom.
 */
@Composable
fun FoldersContent(
    ui: FoldersUi,
    query: String,
    results: List<NoteRow>?,
    zone: ZoneId,
    today: LocalDate,
    fileFor: (String) -> File?,
    onQuery: (String) -> Unit,
    onBack: () -> Unit,
    onOpenList: (NoteScope, Long?) -> Unit,
    onOpenNote: (Long) -> Unit,
    onNewNote: () -> Unit,
    onNewFolder: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggle: (Long) -> Unit,
    onFolderMenu: (NotesFolderEntity) -> Unit,
    editMode: Boolean = false,
    onToggleEdit: () -> Unit = {},
    onEditFolder: (NotesFolderEntity) -> Unit = {},
    onDeleteFolder: (NotesFolderEntity) -> Unit = {},
    onMoveFolder: (NotesFolderEntity) -> Unit = {},
) {
    Column(Modifier.fillMaxSize().background(NotesColors.Page)) {
        NotesTopBar(stringResource(R.string.more_title), onBack) {
            BarText(stringResource(if (editMode) R.string.notes_done else R.string.notes_edit), onToggleEdit, bold = editMode, enabled = editMode || ui.lines.isNotEmpty())
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            item { LargeTitle(stringResource(R.string.notes_folders)) }
            item { NotesSearchField(query, onQuery, stringResource(R.string.notes_search)); Spacer(Modifier.height(16.dp)) }
            if (results != null) {
                item {
                    if (results.isEmpty()) {
                        Text(stringResource(R.string.notes_no_results), style = NotesType.Subhead, modifier = Modifier.fillMaxWidth().padding(32.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    } else {
                        GroupHeader(pluralStringResource(R.plurals.notes_found, results.size, results.size), Modifier.padding(top = 0.dp))
                        GroupCard {
                            val names = ui.folders.associate { it.id to it.name }
                            results.forEachIndexed { i, r ->
                                if (i > 0) RowSeparator(16.dp)
                                NoteRowItem(r, noteDate(r.editedAt, zone, today), r.folderId?.let(names::get), r.thumb?.let(fileFor), { onOpenNote(r.id) }, null)
                            }
                        }
                    }
                }
            } else {
                item {
                    GroupCard {
                        NotesRow(stringResource(R.string.notes_all), leading = { Icon(Cupertino.Folder, null, tint = NotesColors.Accent) }, trailing = "${ui.all}", enabled = !editMode) { onOpenList(NoteScope.ALL, null) }
                        if (ui.quick > 0) {
                            RowSeparator()
                            NotesRow(stringResource(R.string.notes_quick), leading = { Icon(Cupertino.BoltFill, null, tint = NotesColors.Accent) }, trailing = "${ui.quick}", enabled = !editMode) { onOpenList(NoteScope.QUICK, null) }
                        }
                        ui.lines.forEach { line ->
                            RowSeparator(52.dp + 20.dp * line.depth)
                            FolderLineRow(
                                line, editMode,
                                onClick = { if (editMode) onEditFolder(line.folder) else onOpenList(NoteScope.FOLDER, line.folder.id) },
                                onToggle = { onToggle(line.folder.id) },
                                onLongClick = { onFolderMenu(line.folder) },
                                onMove = { onMoveFolder(line.folder) },
                                onDelete = { onDeleteFolder(line.folder) },
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
                item {
                    GroupCard {
                        NotesRow(stringResource(R.string.notes_pinned), leading = { Icon(Cupertino.Pin, null, tint = NotesColors.Accent) }, trailing = "${ui.pinned}", enabled = !editMode) { onOpenList(NoteScope.PINNED, null) }
                        RowSeparator()
                        NotesRow(stringResource(R.string.notes_trash), leading = { Icon(Cupertino.Trash, null, tint = NotesColors.Accent) }, trailing = "${ui.trash}", enabled = !editMode) { onOpenList(NoteScope.TRASH, null) }
                        RowSeparator()
                        NotesRow(stringResource(R.string.notes_settings_row), leading = { Icon(Cupertino.Settings, null, tint = NotesColors.Accent) }, enabled = !editMode, onClick = onOpenSettings)
                    }
                }
            }
        }
        NotesBottomBar(
            center = null,
            start = { BarIcon(Cupertino.FolderBadgePlus, stringResource(R.string.notes_cd_new_folder), onNewFolder) },
            end = { BarIcon(ComposeIcon, stringResource(R.string.notes_cd_new_note), onNewNote) },
        )
    }
}

@Composable
private fun FolderLineRow(line: FolderLine, editMode: Boolean, onClick: () -> Unit, onToggle: () -> Unit, onLongClick: () -> Unit, onMove: () -> Unit, onDelete: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        NotesRow(
            line.folder.name,
            modifier = Modifier.weight(1f).padding(start = 20.dp * line.depth),
            leading = { FolderGlyph(line.folder.iconKey, line.folder.colorKey, fallback = Cupertino.Folder) },
            trailing = if (editMode) null else "${line.count}",
            chevron = !line.hasChildren && !editMode,
            onLongClick = if (editMode) null else onLongClick,
            onClick = onClick,
        )
        if (editMode) {
            // Edit mode, as in the reference app: each folder gets a ••• button with Edit Folder, Move and Delete.
            var menu by remember { mutableStateOf(false) }
            Box(Modifier.padding(end = 8.dp)) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button) { menu = true },
                    contentAlignment = Alignment.Center,
                ) { Icon(Cupertino.EllipsisCircle, stringResource(R.string.notes_cd_more), tint = NotesColors.Accent, modifier = Modifier.size(26.dp)) }
                IosMenu(
                    menu, { menu = false },
                    groups = listOf(
                        listOf(
                            MenuItem(stringResource(R.string.notes_edit_folder), Cupertino.Pencil, onClick = onClick),
                            MenuItem(stringResource(R.string.notes_move), Cupertino.Folder, onClick = onMove),
                        ),
                        listOf(MenuItem(stringResource(R.string.notes_delete), Cupertino.Trash, danger = true, onClick = onDelete)),
                    ),
                )
            }
        } else if (line.hasChildren) {
            // The arrow shows or hides the folders inside, like the reference app.
            Box(
                Modifier.padding(end = 6.dp).size(36.dp).clip(CircleShape).clickable(onClick = onToggle),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (line.expanded) Cupertino.ChevronDown else Cupertino.ChevronForward,
                    stringResource(R.string.notes_cd_subfolders), tint = NotesColors.Accent, modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
