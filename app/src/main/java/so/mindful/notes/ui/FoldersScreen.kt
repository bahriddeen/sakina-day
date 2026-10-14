package so.mindful.notes.ui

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
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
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
import so.mindful.R
import so.mindful.notes.FolderLine
import so.mindful.notes.NoteLists
import so.mindful.notes.NoteScope
import so.mindful.notes.data.NoteRow
import so.mindful.notes.data.NotesFolderEntity
import so.mindful.notes.data.NotesRepository

data class FoldersUi(
    val all: Int = 0,
    val pinned: Int = 0,
    val quick: Int = 0,
    val trash: Int = 0,
    val lines: List<FolderLine> = emptyList(),
    val folders: List<NotesFolderEntity> = emptyList(),
)

@HiltViewModel
class FoldersViewModel @Inject constructor(private val repo: NotesRepository, private val clock: Clock) : ViewModel() {
    val query = MutableStateFlow("")
    private val expanded = MutableStateFlow<Set<Long>>(emptySet())
    val zone: ZoneId get() = clock.zone
    fun today(): LocalDate = LocalDate.now(clock)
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
        if (q.isBlank()) flowOf(null) else repo.search(q).map { NoteLists.sorted(it, so.mindful.notes.data.NoteSort.EDITED, true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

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
    val query by vm.query.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<FolderDraft?>(null) }
    var menuFor by remember { mutableStateOf<NotesFolderEntity?>(null) }
    var moving by remember { mutableStateOf<NotesFolderEntity?>(null) }
    var deleting by remember { mutableStateOf<NotesFolderEntity?>(null) }
    FoldersContent(
        ui = ui,
        query = query,
        results = results,
        zone = vm.zone,
        today = vm.today(),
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
                SheetAction(stringResource(R.string.notes_edit_folder), Icons.Outlined.Edit) { editing = FolderDraft(f.id, f.parentId, f.name, f.iconKey, f.colorKey) },
                SheetAction(stringResource(R.string.notes_add_subfolder), Icons.Outlined.CreateNewFolder) { editing = FolderDraft(parentId = f.id) },
                SheetAction(stringResource(R.string.notes_move_folder), Icons.AutoMirrored.Outlined.DriveFileMove) { moving = f },
                SheetAction(stringResource(R.string.notes_delete_folder), Icons.Outlined.Delete, destructive = true) { deleting = f },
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
) {
    Column(Modifier.fillMaxSize().background(NotesColors.Page)) {
        NotesTopBar(stringResource(R.string.more_title), onBack) {
            BarIcon(Icons.Outlined.Settings, stringResource(R.string.notes_cd_settings), onOpenSettings)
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
                        NotesRow(stringResource(R.string.notes_all), leading = { Icon(Icons.Outlined.StickyNote2, null, tint = NotesColors.Accent) }, trailing = "${ui.all}") { onOpenList(NoteScope.ALL, null) }
                        if (ui.pinned > 0) {
                            RowSeparator()
                            NotesRow(stringResource(R.string.notes_pinned), leading = { Icon(Icons.Outlined.PushPin, null, tint = NotesColors.Accent) }, trailing = "${ui.pinned}") { onOpenList(NoteScope.PINNED, null) }
                        }
                        RowSeparator()
                        NotesRow(stringResource(R.string.notes_quick), leading = { Icon(Icons.Outlined.Bolt, null, tint = NotesColors.Accent) }, trailing = "${ui.quick}") { onOpenList(NoteScope.QUICK, null) }
                    }
                }
                item { GroupHeader(stringResource(R.string.notes_my_folders)) }
                item {
                    GroupCard {
                        if (ui.lines.isEmpty()) {
                            NotesRow(stringResource(R.string.notes_new_folder), leading = { Icon(Icons.Outlined.CreateNewFolder, null, tint = NotesColors.Accent) }, chevron = false, titleColor = NotesColors.Accent, onClick = onNewFolder)
                        }
                        ui.lines.forEachIndexed { i, line ->
                            if (i > 0) RowSeparator(52.dp + 20.dp * line.depth)
                            FolderLineRow(line, onClick = { onOpenList(NoteScope.FOLDER, line.folder.id) }, onToggle = { onToggle(line.folder.id) }, onLongClick = { onFolderMenu(line.folder) })
                        }
                    }
                }
                if (ui.trash > 0) {
                    item { Spacer(Modifier.height(20.dp)) }
                    item {
                        GroupCard {
                            NotesRow(stringResource(R.string.notes_trash), leading = { Icon(Icons.Outlined.Delete, null, tint = NotesColors.Accent) }, trailing = "${ui.trash}") { onOpenList(NoteScope.TRASH, null) }
                        }
                    }
                }
                item { GroupFooter(stringResource(R.string.notes_folder_hint), Modifier.padding(top = 6.dp)) }
            }
        }
        NotesBottomBar(
            center = pluralStringResource(R.plurals.notes_count, ui.all, ui.all),
            start = { BarIcon(Icons.Outlined.CreateNewFolder, stringResource(R.string.notes_cd_new_folder), onNewFolder) },
            end = { BarIcon(Icons.Outlined.EditNote, stringResource(R.string.notes_cd_new_note), onNewNote) },
        )
    }
}

@Composable
private fun FolderLineRow(line: FolderLine, onClick: () -> Unit, onToggle: () -> Unit, onLongClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        NotesRow(
            line.folder.name,
            modifier = Modifier.weight(1f).padding(start = 20.dp * line.depth),
            leading = { FolderGlyph(line.folder.iconKey, line.folder.colorKey, fallback = Icons.Outlined.Folder) },
            trailing = "${line.count}",
            chevron = !line.hasChildren,
            onLongClick = onLongClick,
            onClick = onClick,
        )
        if (line.hasChildren) {
            // The arrow shows or hides the folders inside, like the reference app.
            Box(
                Modifier.padding(end = 6.dp).size(36.dp).clip(CircleShape).clickable(onClick = onToggle),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (line.expanded) Icons.Outlined.KeyboardArrowDown else Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    stringResource(R.string.notes_cd_subfolders), tint = NotesColors.Accent, modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}
