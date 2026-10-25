package uz.sakina.ui.books

import uz.sakina.ui.icons.Cupertino
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import uz.sakina.R
import uz.sakina.data.BookRepository
import uz.sakina.data.BookStats
import uz.sakina.data.DayNote
import uz.sakina.data.NoteRepository
import uz.sakina.data.db.Book
import uz.sakina.data.db.NoteOwner
import uz.sakina.planner.HabitCell
import uz.sakina.ui.components.DayMark
import uz.sakina.ui.components.MCard
import uz.sakina.ui.components.MonthCalendar
import uz.sakina.ui.components.PrimaryButton
import uz.sakina.ui.components.ScreenHeader
import uz.sakina.ui.components.SectionLabel
import uz.sakina.ui.components.screenPadding
import uz.sakina.ui.habits.NoteDialog
import uz.sakina.ui.habits.NotesCard
import uz.sakina.ui.habits.YearHeatmap
import uz.sakina.ui.icons.ColorGrid
import uz.sakina.ui.icons.HabitPalette
import uz.sakina.ui.icons.IconPicker
import uz.sakina.ui.components.ConfirmDialog
import uz.sakina.ui.components.SettingsRow
import uz.sakina.ui.icons.IconTile
import uz.sakina.ui.state.DayStateSource
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

@Serializable data class BookDetailRoute(val bookId: Long)
@Serializable data class BookEditorRoute(val bookId: Long)

/** A book's colour: its own, or the original purple. */
@Composable @ReadOnlyComposable
fun bookColor(book: Book): Color = if (book.colorKey == null) Tokens.BookPurple else HabitPalette.color(book.colorKey)

data class BookDetailUi(
    val book: Book,
    val today: LocalDate,
    val pagesOn: Map<LocalDate, Int>,
    /** About a year of days, whole weeks, for the heatmap. */
    val year: List<HabitCell>,
) {
    val daysRead: Int get() = pagesOn.size
    val streak: Int get() = BookStats.streak(pagesOn.keys, today)
    val averagePages: Int get() = if (pagesOn.isEmpty()) 0 else pagesOn.values.sum() / pagesOn.size
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BookDetailViewModel @Inject constructor(
    private val books: BookRepository,
    private val noteRepo: NoteRepository,
    private val dayState: DayStateSource,
    private val clock: Clock,
) : ViewModel() {
    private val id = MutableStateFlow<Long?>(null)

    private data class Loaded(val ui: BookDetailUi?)

    private val loaded: StateFlow<Loaded?> = id.filterNotNull().flatMapLatest { bookId ->
        combine(
            dayState.state.map { it.today to it.settings.weekStart.day }.distinctUntilChanged(),
            books.observeBooks(),
            books.observeLog(bookId),
        ) { (today, weekStart), all, log ->
            val book = all.firstOrNull { it.id == bookId } ?: return@combine Loaded(null)
            val pages = log.associate { it.date to it.pages }
            val first = today.minusDays(364).with(TemporalAdjusters.previousOrSame(weekStart))
            val year = generateSequence(first) { it.plusDays(1) }.takeWhile { it <= today }
                .map { HabitCell(it, scheduled = it in pages, done = it in pages) }.toList() // unread days stay faint
            Loaded(BookDetailUi(book, today, pages, year))
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val ui: StateFlow<BookDetailUi?> = loaded.map { it?.ui }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val missing: StateFlow<Boolean> = loaded.map { it != null && it.ui == null }.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val notes: StateFlow<List<DayNote>> = id.filterNotNull().flatMapLatest { noteRepo.observe(NoteOwner.BOOK, it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun load(bookId: Long) { id.value = bookId }

    fun advance(pages: Int) = viewModelScope.launch {
        val bookId = id.value ?: return@launch
        books.advance(bookId, pages, clock.instant(), dayState.state.first().today)
    }

    fun saveNote(date: LocalDate, text: String) = viewModelScope.launch {
        val bookId = id.value ?: return@launch
        noteRepo.save(NoteOwner.BOOK, bookId, date, text, clock.instant())
    }
}

@Composable
fun BookDetailScreen(bookId: Long, onBack: () -> Unit, onEdit: (Long) -> Unit, vm: BookDetailViewModel = hiltViewModel()) {
    LaunchedEffect(bookId) { vm.load(bookId) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val missing by vm.missing.collectAsStateWithLifecycle()
    LaunchedEffect(missing) { if (missing) onBack() }
    BookDetailContent(ui ?: return, notes, onBack, onEdit = { onEdit(bookId) }, onAdvance = { vm.advance(it) }, onSaveNote = { d, t -> vm.saveNote(d, t) })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookDetailContent(
    ui: BookDetailUi,
    notes: List<DayNote>,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onAdvance: (Int) -> Unit,
    onSaveNote: (LocalDate, String) -> Unit,
) {
    val book = ui.book
    val color = bookColor(book)
    var noteDay by remember { mutableStateOf<LocalDate?>(null) }
    val noteDays = notes.associateBy { it.date }
    val progress by animateFloatAsState(book.currentPage.toFloat() / book.totalPages, label = "progress")
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.book_detail_title), stringResource(R.string.book_detail_subtitle)) {
            Icon(Cupertino.Pencil, stringResource(R.string.book_edit_title), tint = Tokens.Ink, modifier = Modifier.clip(CircleShape).clickable(onClick = onEdit).padding(6.dp))
            Icon(Cupertino.ChevronBack, stringResource(R.string.cd_back), tint = Tokens.Ink, modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(6.dp))
        }
        LazyColumn(contentPadding = screenPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                    IconTile(book.iconKey ?: "material:quran", book.colorKey ?: "plum", null, size = 56.dp)
                    Column(Modifier.padding(start = 14.dp).weight(1f)) {
                        Text(book.title, style = Type.ScreenTitle.copy(fontSize = 22.sp))
                        Text(book.description ?: stringResource(R.string.habit_no_description), style = Type.Secondary)
                    }
                }
            }
            item {
                MCard {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("${book.percent}%", style = Type.Number)
                        Text(
                            stringResource(R.string.book_pages_of, book.currentPage, book.totalPages),
                            style = Type.Secondary, modifier = Modifier.padding(start = 10.dp, bottom = 4.dp),
                        )
                    }
                    Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Tokens.BookTrack)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).clip(RoundedCornerShape(4.dp)).background(color))
                    }
                    if (!book.isFinished) {
                        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (n in listOf(1, 5, 10, 20)) {
                                val shape = RoundedCornerShape(6.dp)
                                Text(
                                    "+$n",
                                    style = Type.Body.copy(fontSize = 15.sp),
                                    modifier = Modifier.clip(shape).border(1.dp, Tokens.PillBorder, shape).clickable { onAdvance(n) }.padding(horizontal = 12.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Stat(color, androidx.compose.ui.res.pluralStringResource(R.plurals.book_streak, ui.streak, ui.streak))
                    Stat(color, androidx.compose.ui.res.pluralStringResource(R.plurals.book_days_read, ui.daysRead, ui.daysRead))
                    if (ui.daysRead > 0) Stat(color, stringResource(R.string.book_avg_pages, ui.averagePages))
                    ui.pagesOn[ui.today]?.let { Stat(color, stringResource(R.string.book_today_pages, it)) }
                }
            }
            item {
                MCard {
                    Text(stringResource(R.string.book_reading_days), style = Type.CardTitle.copy(fontWeight = FontWeight.Normal), modifier = Modifier.padding(bottom = 10.dp))
                    YearHeatmap(ui.year, ui.today, onTap = { noteDay = it }, color = color)
                    if (ui.daysRead == 0) Text(stringResource(R.string.book_log_hint), style = Type.Secondary.copy(fontSize = 12.sp), modifier = Modifier.padding(top = 8.dp))
                }
            }
            item {
                MCard {
                    MonthCalendar(
                        today = ui.today,
                        color = color,
                        mark = { if (it in ui.pagesOn) DayMark.DONE else DayMark.NONE },
                        hasNote = { it in noteDays },
                        onTap = { noteDay = it },
                        onLongPress = { noteDay = it },
                        hint = stringResource(R.string.calendar_hint_notes),
                    )
                }
            }
            item { NotesCard(notes, onOpen = { noteDay = it }) }
        }
    }
    noteDay?.let { day -> NoteDialog(day, noteDays[day]?.text.orEmpty(), onDismiss = { noteDay = null }, onSave = { onSaveNote(day, it); noteDay = null }) }
}

@Composable
private fun Stat(color: Color, text: String) {
    Text(
        text,
        style = Type.Secondary.copy(fontSize = 13.sp, color = Tokens.Ink),
        modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(color.copy(alpha = 0.10f)).padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

// --- Editor ----------------------------------------------------------------------------------------------

data class BookDraft(val title: String, val pages: String, val description: String, val iconKey: String?, val colorKey: String?) {
    val canSave: Boolean get() = title.isNotBlank() && (pages.toIntOrNull() ?: 0) in 1..100_000
}

@HiltViewModel
class BookEditorViewModel @Inject constructor(private val books: BookRepository) : ViewModel() {
    private val _draft = MutableStateFlow<BookDraft?>(null)
    val draft: StateFlow<BookDraft?> = _draft
    private var id = 0L

    fun load(bookId: Long) = viewModelScope.launch {
        id = bookId
        val b = books.observeBooks().first().firstOrNull { it.id == bookId } ?: return@launch
        _draft.value = BookDraft(b.title, b.totalPages.toString(), b.description.orEmpty(), b.iconKey, b.colorKey)
    }

    fun update(change: (BookDraft) -> BookDraft) { _draft.value = _draft.value?.let(change) }

    suspend fun save(): Boolean {
        val d = _draft.value ?: return false
        if (!d.canSave) return false
        books.updateBook(id, d.title, d.pages.toInt(), d.description, d.iconKey, d.colorKey)
        return true
    }

    /** Deletes the book with its reading days and notes. */
    suspend fun delete() {
        books.deleteWithSnapshot(id)
    }
}

@Composable
fun BookEditorScreen(bookId: Long, onClose: () -> Unit, onDeleted: () -> Unit, vm: BookEditorViewModel = hiltViewModel()) {
    LaunchedEffect(bookId) { vm.load(bookId) }
    val draft by vm.draft.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    BookEditorContent(
        draft ?: return, vm::update, onSave = { scope.launch { if (vm.save()) onClose() } }, onClose = onClose,
        onDelete = { scope.launch { vm.delete(); onDeleted() } },
    )
}

@Composable
fun BookEditorContent(
    draft: BookDraft,
    onChange: ((BookDraft) -> BookDraft) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
    onDelete: () -> Unit = {},
) {
    var picking by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.book_edit_title), null) {
            Icon(Cupertino.Xmark, stringResource(R.string.cancel), tint = Tokens.Ink, modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(6.dp))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                IconTile(draft.iconKey ?: "material:quran", draft.colorKey ?: "plum", null, size = 88.dp, modifier = Modifier.clip(RoundedCornerShape(26.dp)).clickable { picking = true })
                Text(stringResource(R.string.habit_pick_icon), style = Type.Secondary.copy(fontSize = 13.sp), modifier = Modifier.padding(top = 8.dp))
            }
            EditorField(stringResource(R.string.book_title_label), draft.title, { v -> onChange { it.copy(title = v.take(80)) } })
            EditorField(stringResource(R.string.book_pages_label), draft.pages, { v -> onChange { it.copy(pages = v.filter(Char::isDigit).take(6)) } }, KeyboardType.Number)
            EditorField(stringResource(R.string.book_description_label), draft.description, { v -> onChange { it.copy(description = v.take(140)) } })
            Column {
                SectionLabel(stringResource(R.string.habit_color), Modifier.padding(start = 4.dp, bottom = 8.dp))
                ColorGrid(draft.colorKey ?: "plum", { key -> onChange { it.copy(colorKey = key) } }, keys = HabitPalette.offered(draft.colorKey ?: "plum"))
            }
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Tokens.Card)) {
                SettingsRow(
                    stringResource(R.string.book_delete), icon = Cupertino.Trash, labelColor = Tokens.Danger,
                    onClick = { confirmDelete = true }, trailing = null,
                )
            }
        }
        Column(Modifier.background(Tokens.Card).navigationBarsPadding().imePadding().padding(16.dp)) {
            PrimaryButton(stringResource(R.string.save), onClick = onSave, enabled = draft.canSave, modifier = Modifier.fillMaxWidth())
        }
    }
    if (picking) {
        Dialog(onDismissRequest = { picking = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(Modifier.fillMaxSize().background(Tokens.Page)) {
                ScreenHeader(stringResource(R.string.habit_pick_icon), null) {
                    Icon(Cupertino.ChevronBack, stringResource(R.string.cd_back), tint = Tokens.Ink, modifier = Modifier.clip(CircleShape).clickable { picking = false }.padding(6.dp))
                }
                IconPicker(draft.iconKey, draft.colorKey ?: "plum", { key -> onChange { it.copy(iconKey = key) }; picking = false })
            }
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.book_delete_title),
            body = stringResource(R.string.book_delete_body),
            confirm = stringResource(R.string.delete),
            onConfirm = { confirmDelete = false; onDelete() },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun EditorField(label: String, value: String, onValue: (String) -> Unit, keyboard: KeyboardType = KeyboardType.Text) {
    Column {
        SectionLabel(label, Modifier.padding(start = 4.dp, bottom = 8.dp))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Tokens.Card).padding(horizontal = 14.dp, vertical = 14.dp)) {
            BasicTextField(value, onValue, textStyle = Type.Body, keyboardOptions = KeyboardOptions(keyboardType = keyboard), modifier = Modifier.fillMaxWidth())
        }
    }
}
