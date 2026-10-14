package so.mindful.notes.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.produceState
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import so.mindful.R
import so.mindful.notes.DateGroup
import so.mindful.notes.NoteLists
import so.mindful.notes.NoteScope
import so.mindful.notes.NoteSection
import so.mindful.notes.data.NoteRow
import so.mindful.notes.data.NoteSort
import so.mindful.notes.data.NotesFolderEntity
import so.mindful.notes.data.NotesRepository
import so.mindful.notes.doc.Markdown
import so.mindful.notes.doc.NoteText

data class NoteListUi(
    val scope: NoteScope,
    val folder: NotesFolderEntity? = null,
    val parentName: String? = null,
    val sections: List<NoteSection> = emptyList(),
    val subfolders: List<NotesFolderEntity> = emptyList(),
    /** Recently Deleted: folders deleted with what was in them, and how many notes each holds. */
    val deletedFolders: List<Pair<NotesFolderEntity, Int>> = emptyList(),
    val count: Int = 0,
    val sort: NoteSort = NoteSort.EDITED,
    val descending: Boolean = true,
    /** The folder has its own sort rather than the one in Settings. */
    val ownSort: Boolean = false,
    val folders: List<NotesFolderEntity> = emptyList(),
    val folderNames: Map<Long, String> = emptyMap(),
    val selection: Set<Long>? = null,
    val loaded: Boolean = false,
)

@HiltViewModel
class NoteListViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val repo: NotesRepository,
    private val clock: Clock,
) : ViewModel() {
    private val route = saved.toRoute<NoteListRoute>()
    val scope = NoteScope.valueOf(route.scope)
    private val folderId = route.folderId
    val query = MutableStateFlow("")
    private val selection = MutableStateFlow<Set<Long>?>(null)
    val zone: ZoneId get() = clock.zone
    fun today(): LocalDate = LocalDate.now(clock)
    fun now(): Instant = clock.instant()
    fun file(id: String): File = repo.files.file(id)

    private val source = if (scope == NoteScope.TRASH) repo.deletedRows else repo.rows

    val ui: StateFlow<NoteListUi> = combine(
        combine(source, repo.folders, if (scope == NoteScope.TRASH) repo.deletedFolders else flowOf(emptyList()), ::Triple),
        repo.settings, query, selection,
    ) { (rows, folders, deletedFolders), settings, q, sel ->
        val folder = folders.firstOrNull { it.id == folderId }
        val sort = folder?.sortBy ?: settings.sortBy
        val desc = folder?.sortDescending ?: settings.sortDescending
        // A note deleted with its folder is listed under that folder, not on its own.
        val deletedIds = deletedFolders.map { it.id }.toSet()
        val listed = NoteLists.inScope(rows, scope, folderId).filter { scope != NoteScope.TRASH || it.deletedWithFolder !in deletedIds }
        val shown = if (q.isBlank()) listed else listed.filter { it.title.contains(q.trim(), true) || it.preview.contains(q.trim(), true) }
        NoteListUi(
            scope = scope,
            folder = folder,
            parentName = folder?.parentId?.let { p -> folders.firstOrNull { it.id == p }?.name },
            sections = NoteLists.sections(shown, if (scope == NoteScope.TRASH) NoteSort.EDITED else sort, desc, clock.zone, LocalDate.now(clock), pinnedFirst = scope != NoteScope.TRASH && scope != NoteScope.PINNED),
            subfolders = if (scope == NoteScope.FOLDER) folders.filter { it.parentId == folderId }.sortedBy { it.name.lowercase() } else emptyList(),
            deletedFolders = deletedFolders.filter { f -> f.parentId !in deletedIds }.map { f -> f to rows.count { it.deletedWithFolder == f.id } },
            count = listed.size,
            sort = sort,
            descending = desc,
            ownSort = folder?.sortBy != null,
            folders = folders,
            folderNames = folders.associate { it.id to it.name },
            selection = sel,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NoteListUi(scope))

    val folderId_: Long? get() = folderId

    fun startSelecting() = selection.update { emptySet() }
    fun stopSelecting() = selection.update { null }
    fun toggleSelected(id: Long) = selection.update { s -> s?.let { if (id in it) it - id else it + id } }

    private fun run(block: suspend () -> Unit) = viewModelScope.launch { block() }

    fun pin(ids: Collection<Long>, pinned: Boolean) = run { repo.setPinned(ids, pinned) }
    fun trash(ids: Collection<Long>) = run { repo.trash(ids); stopSelecting() }
    fun recover(ids: Collection<Long>) = run { repo.recover(ids); stopSelecting() }
    fun deleteForever(ids: Collection<Long>) = run { repo.deleteForever(ids); stopSelecting() }
    fun move(ids: Collection<Long>, folder: Long?) = run { repo.moveNotes(ids, folder); stopSelecting() }
    fun duplicate(id: Long) = run { repo.duplicate(id) }
    fun emptyTrash() = run { repo.emptyTrash() }
    fun recoverAll() = run {
        val u = ui.value
        u.deletedFolders.forEach { repo.recoverFolder(it.first.id) }
        repo.recover(u.sections.flatMap { s -> s.notes.map { it.id } })
    }
    fun recoverFolder(id: Long) = run { repo.recoverFolder(id) }
    fun deleteFolderForever(id: Long) = run { repo.deleteFolderForever(id) }
    fun deleteThisFolder() = run { folderId?.let { repo.deleteFolder(it) } }

    /** Sort: a folder keeps its own; the other lists change the one in Settings. */
    fun setSort(sort: NoteSort, descending: Boolean) = run {
        if (folderId != null) repo.setFolderSort(folderId, sort, descending)
        else repo.updateSettings { it.copy(sortBy = sort, sortDescending = descending) }
    }

    fun useDefaultSort() = run { folderId?.let { repo.setFolderSort(it, null, null) } }

    suspend fun saveFolder(d: FolderDraft): Boolean {
        if (repo.nameTaken(d.name, d.parentId, d.id)) return false
        if (d.id == null) repo.createFolder(d.name, d.parentId, d.iconKey, d.colorKey) else repo.updateFolder(d.id, d.name, d.iconKey, d.colorKey)
        return true
    }

    /** The note's content, for the touch-and-hold preview. */
    suspend fun preview(id: Long): so.mindful.notes.doc.NoteDoc? = repo.note(id)?.let(repo::docOf)

    /** The note as text to share. */
    suspend fun shareText(id: Long, markdown: Boolean = false): String? {
        val n = repo.note(id) ?: return null
        val doc = repo.docOf(n) ?: return null
        return if (markdown) Markdown.export(doc) else NoteText.plain(doc)
    }
}

fun shareText(context: Context, text: String, subject: String? = null) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    if (subject != null) send.putExtra(Intent.EXTRA_SUBJECT, subject)
    context.startActivity(Intent.createChooser(send, null))
}

@Composable
fun NoteListScreen(
    onBack: () -> Unit,
    onOpenNote: (Long) -> Unit,
    onNewNote: (Long?, Boolean) -> Unit,
    onOpenFolder: (Long) -> Unit,
    @Suppress("UNUSED_PARAMETER") key: NoteListRoute,
    onOpenSettings: () -> Unit = {},
    vm: NoteListViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var menuFor by remember { mutableStateOf<NoteRow?>(null) }
    var folderMenuFor by remember { mutableStateOf<NotesFolderEntity?>(null) }
    var moving by remember { mutableStateOf<Collection<Long>?>(null) }
    var deleting by remember { mutableStateOf<Collection<Long>?>(null) }
    var editing by remember { mutableStateOf<FolderDraft?>(null) }
    var confirmFolderDelete by remember { mutableStateOf(false) }
    var confirmEmpty by remember { mutableStateOf(false) }
    val trash = ui.scope == NoteScope.TRASH
    val share: (Long) -> Unit = { id -> scope.launch { vm.shareText(id)?.let { shareText(context, it) } } }

    NoteListContent(
        ui = ui,
        query = query,
        zone = vm.zone,
        today = vm.today(),
        now = vm.now(),
        fileFor = vm::file,
        onQuery = { vm.query.value = it },
        onBack = onBack,
        onOpen = { r -> if (ui.selection != null) vm.toggleSelected(r.id) else onOpenNote(r.id) },
        onLongPress = { menuFor = it },
        onPin = { r -> vm.pin(listOf(r.id), !r.pinned) },
        onDelete = { r -> if (trash) deleting = listOf(r.id) else vm.trash(listOf(r.id)) },
        onMove = { r -> moving = listOf(r.id) },
        onShare = { r -> share(r.id) },
        onRecover = { r -> vm.recover(listOf(r.id)) },
        onOpenFolder = onOpenFolder,
        onDeletedFolder = { folderMenuFor = it },
        onNewNote = { onNewNote(vm.folderId_, ui.scope == NoteScope.QUICK) },
        onSelect = vm::startSelecting,
        onDoneSelecting = vm::stopSelecting,
        onSort = vm::setSort,
        onDefaultSort = vm::useDefaultSort,
        onAddFolder = { editing = FolderDraft(parentId = ui.folder?.id) },
        onEditFolder = { ui.folder?.let { f -> editing = FolderDraft(f.id, f.parentId, f.name, f.iconKey, f.colorKey) } },
        onDeleteFolder = { confirmFolderDelete = true },
        onEmptyTrash = { confirmEmpty = true },
        onRecoverAll = vm::recoverAll,
        onMoveSelected = { ui.selection?.takeIf { it.isNotEmpty() }?.let { moving = it } },
        onDeleteSelected = { ui.selection?.takeIf { it.isNotEmpty() }?.let { if (trash) deleting = it else vm.trash(it) } },
        onRecoverSelected = { ui.selection?.takeIf { it.isNotEmpty() }?.let { vm.recover(it) } ?: vm.recoverAll() },
        onDeleteAll = { confirmEmpty = true },
        onOpenSettings = onOpenSettings,
    )

    menuFor?.let { r ->
        if (trash) {
            ActionSheet(
                r.title.ifBlank { null },
                listOf(
                    SheetAction(stringResource(R.string.notes_recover), Icons.Outlined.RestoreFromTrash) { vm.recover(listOf(r.id)) },
                    SheetAction(stringResource(R.string.notes_delete_forever), Icons.Outlined.DeleteForever, destructive = true) { deleting = listOf(r.id) },
                ),
                onDismiss = { menuFor = null },
            )
        } else {
            // Touch and hold, as in the reference app: the note itself above Share · Move · Delete and more.
            val doc by produceState<so.mindful.notes.doc.NoteDoc?>(null, r.id) { value = vm.preview(r.id) }
            NotePreviewMenu(
                row = r, doc = doc, fileFor = vm::file,
                tiles = listOf(
                    MenuTile(stringResource(R.string.notes_share), Icons.Outlined.IosShare) { share(r.id) },
                    MenuTile(stringResource(R.string.notes_move), Icons.Outlined.Folder) { moving = listOf(r.id) },
                    MenuTile(stringResource(R.string.notes_delete), Icons.Outlined.Delete, danger = true) { vm.trash(listOf(r.id)) },
                ),
                items = listOf(
                    MenuItem(stringResource(if (r.pinned) R.string.notes_unpin_note else R.string.notes_pin_note), if (r.pinned) Icons.Outlined.PushPin else Icons.Outlined.PushPin) { vm.pin(listOf(r.id), !r.pinned) },
                    MenuItem(stringResource(R.string.notes_duplicate), Icons.Outlined.ContentCopy) { vm.duplicate(r.id) },
                ),
                onDismiss = { menuFor = null },
            )
        }
    }
    folderMenuFor?.let { f ->
        ActionSheet(
            f.name,
            listOf(
                SheetAction(stringResource(R.string.notes_recover), Icons.Outlined.RestoreFromTrash) { vm.recoverFolder(f.id) },
                SheetAction(stringResource(R.string.notes_delete_forever), Icons.Outlined.DeleteForever, destructive = true) { vm.deleteFolderForever(f.id) },
            ),
            onDismiss = { folderMenuFor = null },
        )
    }
    moving?.let { ids ->
        FolderPickerSheet(
            stringResource(R.string.notes_move_note), ui.folders, stringResource(R.string.notes_no_folder), null,
            onPick = { vm.move(ids, it) }, onDismiss = { moving = null },
        )
    }
    deleting?.let { ids ->
        NotesConfirm(
            pluralStringResource(R.plurals.notes_delete_notes, ids.size, ids.size),
            pluralStringResource(R.plurals.notes_delete_notes_desc, ids.size, ids.size),
            stringResource(R.string.notes_delete), onConfirm = { vm.deleteForever(ids) }, onDismiss = { deleting = null },
        )
    }
    editing?.let { d -> FolderEditorSheet(d, onSave = vm::saveFolder, onDismiss = { editing = null }) }
    if (confirmFolderDelete) {
        val f = ui.folder
        NotesConfirm(
            stringResource(R.string.notes_delete_folder_q, f?.name.orEmpty()), stringResource(R.string.notes_delete_folder_desc),
            stringResource(R.string.notes_delete), onConfirm = { vm.deleteThisFolder(); onBack() }, onDismiss = { confirmFolderDelete = false },
        )
    }
    if (confirmEmpty) {
        NotesConfirm(
            stringResource(R.string.notes_empty_trash), stringResource(R.string.notes_empty_trash_desc),
            stringResource(R.string.notes_delete_all), onConfirm = vm::emptyTrash, onDismiss = { confirmEmpty = false },
        )
    }
}

@Composable
fun NoteListContent(
    ui: NoteListUi,
    query: String,
    zone: ZoneId,
    today: LocalDate,
    now: Instant,
    fileFor: (String) -> File?,
    onQuery: (String) -> Unit,
    onBack: () -> Unit,
    onOpen: (NoteRow) -> Unit,
    onLongPress: (NoteRow) -> Unit,
    onPin: (NoteRow) -> Unit,
    onDelete: (NoteRow) -> Unit,
    onMove: (NoteRow) -> Unit,
    onShare: (NoteRow) -> Unit,
    onRecover: (NoteRow) -> Unit,
    onOpenFolder: (Long) -> Unit,
    onDeletedFolder: (NotesFolderEntity) -> Unit,
    onNewNote: () -> Unit,
    onSelect: () -> Unit,
    onDoneSelecting: () -> Unit,
    onSort: (NoteSort, Boolean) -> Unit,
    onDefaultSort: () -> Unit,
    onAddFolder: () -> Unit,
    onEditFolder: () -> Unit,
    onDeleteFolder: () -> Unit,
    onEmptyTrash: () -> Unit,
    onRecoverAll: () -> Unit,
    onMoveSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onRecoverSelected: () -> Unit,
    onDeleteAll: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val trash = ui.scope == NoteScope.TRASH
    val selecting = ui.selection != null
    val title = when (ui.scope) {
        NoteScope.ALL -> stringResource(R.string.notes_all)
        NoteScope.PINNED -> stringResource(R.string.notes_pinned)
        NoteScope.QUICK -> stringResource(R.string.notes_quick)
        NoteScope.TRASH -> stringResource(R.string.notes_trash)
        NoteScope.FOLDER -> ui.folder?.name.orEmpty()
    }
    var menu by remember { mutableStateOf(false) }
    var pinnedOpen by rememberSaveable { mutableStateOf(true) }
    Column(Modifier.fillMaxSize().background(NotesColors.Page)) {
        NotesTopBar(ui.parentName ?: stringResource(R.string.notes_folders), onBack, title = if (selecting) pluralStringResource(R.plurals.notes_selected, ui.selection!!.size, ui.selection.size) else null) {
            when {
                selecting -> BarText(stringResource(R.string.notes_done), onDoneSelecting, bold = true)
                // Recently Deleted has "Edit" (select, recover, delete) instead of a menu, like the reference app.
                trash -> BarText(stringResource(R.string.notes_edit), onSelect, enabled = ui.count > 0)
                else -> Box {
                    CircleBarIcon(Icons.Outlined.MoreHoriz, stringResource(R.string.notes_cd_more), { menu = true })
                    IosMenu(menu, { menu = false }, groups = listMenu(ui, onSelect, onSort, onDefaultSort, onAddFolder, onEditFolder, onDeleteFolder, onOpenSettings))
                }
            }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                LargeTitle(title, leading = if (ui.scope == NoteScope.FOLDER && ui.folder != null) ({ FolderGlyph(ui.folder.iconKey, ui.folder.colorKey, size = 30.dp) }) else null)
            }
            item { NotesSearchField(query, onQuery, stringResource(R.string.notes_search)); Spacer(Modifier.height(12.dp)) }
            if (trash) item { GroupFooter(stringResource(R.string.notes_trash_info), Modifier.padding(bottom = 8.dp)) }
            if (ui.subfolders.isNotEmpty() && query.isBlank()) {
                item {
                    GroupCard(Modifier.padding(bottom = 8.dp)) {
                        ui.subfolders.forEachIndexed { i, f ->
                            if (i > 0) RowSeparator()
                            NotesRow(f.name, leading = { FolderGlyph(f.iconKey, f.colorKey, fallback = Icons.Outlined.Folder) }) { onOpenFolder(f.id) }
                        }
                    }
                }
            }
            if (ui.deletedFolders.isNotEmpty() && query.isBlank()) {
                item {
                    GroupCard(Modifier.padding(bottom = 8.dp)) {
                        ui.deletedFolders.forEachIndexed { i, (f, n) ->
                            if (i > 0) RowSeparator()
                            NotesRow(
                                f.name, leading = { FolderGlyph(f.iconKey, f.colorKey, fallback = Icons.Outlined.Folder) },
                                trailing = pluralStringResource(R.plurals.notes_count, n, n), chevron = false,
                            ) { onDeletedFolder(f) }
                        }
                    }
                }
            }
            if (ui.loaded && ui.sections.isEmpty() && ui.deletedFolders.isEmpty()) {
                item {
                    Text(
                        stringResource(if (query.isBlank()) R.string.notes_empty_list else R.string.notes_no_results), style = NotesType.Subhead,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 80.dp),
                    )
                }
            }
            for (section in ui.sections) {
                item(key = "h-${section.key}") {
                    if (section.pinned) {
                        // The pinned group folds away with the arrow, as in the reference app.
                        Row(Modifier.fillMaxWidth().clickable { pinnedOpen = !pinnedOpen }, verticalAlignment = Alignment.CenterVertically) {
                            GroupHeader(sectionTitle(section), Modifier.weight(1f))
                            Icon(
                                if (pinnedOpen) Icons.Outlined.KeyboardArrowDown else Icons.AutoMirrored.Outlined.KeyboardArrowRight, null,
                                tint = NotesColors.Accent, modifier = Modifier.padding(end = 26.dp, top = 10.dp).size(22.dp),
                            )
                        }
                    } else {
                        GroupHeader(sectionTitle(section))
                    }
                }
                if (section.pinned && !pinnedOpen) continue
                item(key = "c-${section.key}") {
                    GroupCard {
                        section.notes.forEachIndexed { i, r ->
                            if (i > 0) RowSeparator(16.dp)
                            val swipeStart = if (trash) listOf(SwipeButton(Icons.Outlined.RestoreFromTrash, stringResource(R.string.notes_recover), NotesColors.Recover) { onRecover(r) })
                            else listOf(SwipeButton(Icons.Outlined.PushPin, stringResource(if (r.pinned) R.string.notes_unpin else R.string.notes_pin), NotesColors.Pin) { onPin(r) })
                            val swipeEnd = if (trash) listOf(SwipeButton(Icons.Outlined.DeleteForever, stringResource(R.string.notes_delete), NotesColors.Danger) { onDelete(r) })
                            else listOfNotNull(
                                SwipeButton(Icons.Outlined.Delete, stringResource(R.string.notes_delete), NotesColors.Danger) { onDelete(r) },
                                SwipeButton(Icons.AutoMirrored.Outlined.DriveFileMove, stringResource(R.string.notes_move), NotesColors.Move) { onMove(r) },
                                SwipeButton(Icons.Outlined.Share, stringResource(R.string.notes_share), NotesColors.Share) { onShare(r) },
                            )
                            SwipeRow(swipeStart, swipeEnd, enabled = !selecting) {
                                NoteRowItem(
                                    r,
                                    date = noteDate(if (trash) r.deletedAt ?: r.editedAt else r.editedAt, zone, today),
                                    folder = if (ui.scope == NoteScope.ALL || ui.scope == NoteScope.PINNED) r.folderId?.let { ui.folderNames[it] } else null,
                                    thumb = r.thumb?.let(fileFor),
                                    onClick = { onOpen(r) },
                                    onLongClick = if (selecting) null else ({ onLongPress(r) }),
                                    selected = ui.selection?.let { r.id in it },
                                    note = if (trash) r.deletedAt?.let { d ->
                                        val n = NoteLists.daysLeft(d, now, so.mindful.notes.data.NotesRepository.TRASH_DAYS)
                                        pluralStringResource(R.plurals.notes_days, n, n)
                                    } else null,
                                )
                            }
                        }
                    }
                }
            }
        }
        if (selecting) {
            val none = ui.selection.isNullOrEmpty()
            NotesBottomBar(
                center = null,
                start = {
                    if (trash) BarText(stringResource(if (none) R.string.notes_recover_all else R.string.notes_recover), onRecoverSelected)
                    else BarText(stringResource(R.string.notes_move), onMoveSelected, enabled = !none)
                },
                end = {
                    if (trash && none) BarText(stringResource(R.string.notes_delete_all), onDeleteAll, color = NotesColors.Danger)
                    else BarText(stringResource(R.string.notes_delete), onDeleteSelected, color = NotesColors.Danger, enabled = !none)
                },
            )
        } else {
            NotesBottomBar(
                center = if (ui.count == 0) stringResource(R.string.notes_no_notes) else pluralStringResource(R.plurals.notes_count, ui.count, ui.count),
                end = { BarIcon(ComposeIcon, stringResource(R.string.notes_cd_new_note), onNewNote) },
            )
        }
    }
}

@Composable
private fun sectionTitle(s: NoteSection): String {
    if (s.pinned) return stringResource(R.string.notes_pinned)
    val months = stringArrayResource(R.array.months)
    return when (val g = s.group) {
        null -> stringResource(R.string.notes_notes)
        DateGroup.Today -> stringResource(R.string.notes_today)
        DateGroup.Yesterday -> stringResource(R.string.notes_yesterday)
        DateGroup.Previous7 -> stringResource(R.string.notes_prev7)
        DateGroup.Previous30 -> stringResource(R.string.notes_prev30)
        is DateGroup.Month -> months[g.month.monthValue - 1]
        is DateGroup.Year -> g.year.toString()
    }
}

/** The note list's ••• menu: Select Notes, Sort By ›, Settings, and the folder's own actions. */
@Composable
private fun listMenu(
    ui: NoteListUi,
    onSelect: () -> Unit,
    onSort: (NoteSort, Boolean) -> Unit,
    onDefaultSort: () -> Unit,
    onAddFolder: () -> Unit,
    onEditFolder: () -> Unit,
    onDeleteFolder: () -> Unit,
    onOpenSettings: () -> Unit,
): List<List<MenuItem>> {
    val sortName = stringResource(
        when (ui.sort) { NoteSort.EDITED -> R.string.notes_sort_edited; NoteSort.CREATED -> R.string.notes_sort_created; NoteSort.TITLE -> R.string.notes_sort_title },
    )
    val sortChildren = buildList {
        add(MenuItem(stringResource(R.string.notes_sort_edited), checked = ui.sort == NoteSort.EDITED) { onSort(NoteSort.EDITED, ui.descending) })
        add(MenuItem(stringResource(R.string.notes_sort_created), checked = ui.sort == NoteSort.CREATED) { onSort(NoteSort.CREATED, ui.descending) })
        add(MenuItem(stringResource(R.string.notes_sort_title), checked = ui.sort == NoteSort.TITLE) { onSort(NoteSort.TITLE, false) })
        if (ui.sort == NoteSort.TITLE) {
            add(MenuItem(stringResource(R.string.notes_ascending), checked = !ui.descending) { onSort(ui.sort, false) })
            add(MenuItem(stringResource(R.string.notes_descending), checked = ui.descending) { onSort(ui.sort, true) })
        } else {
            add(MenuItem(stringResource(R.string.notes_newest), checked = ui.descending) { onSort(ui.sort, true) })
            add(MenuItem(stringResource(R.string.notes_oldest), checked = !ui.descending) { onSort(ui.sort, false) })
        }
        if (ui.ownSort) add(MenuItem(stringResource(R.string.notes_sort_default)) { onDefaultSort() })
    }
    val main = listOf(
        MenuItem(stringResource(R.string.notes_select), Icons.Outlined.CheckCircle, enabled = ui.count > 0) { onSelect() },
        MenuItem(stringResource(R.string.notes_sort_by), Icons.Outlined.SwapVert, subtitle = sortName, children = sortChildren),
        MenuItem(stringResource(R.string.notes_settings_row), Icons.Outlined.Settings) { onOpenSettings() },
    )
    if (ui.scope != NoteScope.FOLDER) return listOf(main)
    return listOf(
        main,
        listOf(
            MenuItem(stringResource(R.string.notes_add_subfolder), Icons.Outlined.CreateNewFolder) { onAddFolder() },
            MenuItem(stringResource(R.string.notes_edit_folder), Icons.Outlined.Edit) { onEditFolder() },
            MenuItem(stringResource(R.string.notes_delete_folder), Icons.Outlined.Delete, danger = true) { onDeleteFolder() },
        ),
    )
}
