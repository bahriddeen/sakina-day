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
import androidx.compose.foundation.layout.size
import uz.sakina.ui.entry.IconColourSheet
import uz.sakina.ui.components.ModalHeader
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.heightIn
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
    /** The day it was finished, in the app's timezone (null while reading). */
    val finishedOn: LocalDate? = null,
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
            dayState.state.map { Triple(it.today, it.settings.weekStart.day, it.zone) }.distinctUntilChanged(),
            books.observeBooks(),
            books.observeLog(bookId),
        ) { (today, weekStart, zone), all, log ->
            val book = all.firstOrNull { it.id == bookId } ?: return@combine Loaded(null)
            val pages = log.associate { it.date to it.pages }
            val first = today.minusDays(364).with(TemporalAdjusters.previousOrSame(weekStart))
            val year = generateSequence(first) { it.plusDays(1) }.takeWhile { it <= today }
                .map { HabitCell(it, scheduled = it in pages, done = it in pages) }.toList() // unread days stay faint
            Loaded(BookDetailUi(book, today, pages, year, book.finishedAt?.atZone(zone)?.toLocalDate()))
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

    /** Deletes the book with its reading days and notes; the page then closes (see [missing]). */
    fun delete() = viewModelScope.launch {
        books.deleteWithSnapshot(id.value ?: return@launch)
    }

    fun readAgain() = viewModelScope.launch {
        books.readAgain(id.value ?: return@launch)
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
    BookDetailContent(ui ?: return, notes, onBack, onEdit = { onEdit(bookId) }, onAdvance = { vm.advance(it) }, onSaveNote = { d, t -> vm.saveNote(d, t) }, onReadAgain = { vm.readAgain() }, onDelete = { vm.delete() })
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
    onReadAgain: () -> Unit = {},
    onDelete: () -> Unit = {},
) {
    val book = ui.book
    val color = bookColor(book)
    var noteDay by remember { mutableStateOf<LocalDate?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val noteDays = notes.associateBy { it.date }
    val progress by animateFloatAsState(book.currentPage.toFloat() / book.totalPages, label = "progress")
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.book_detail_title), onBack = onBack) {
            Icon(Cupertino.Pencil, stringResource(R.string.book_edit_title), tint = Tokens.Ink, modifier = Modifier.clip(CircleShape).clickable(onClick = onEdit).padding(6.dp))
        }
        LazyColumn(contentPadding = screenPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                    IconTile(book.iconKey ?: "material:quran", book.colorKey ?: "plum", null, size = 56.dp)
                    Column(Modifier.padding(start = 14.dp).weight(1f)) {
                        Text(book.title, style = Type.ScreenTitle.copy(fontSize = 22.sp))
                        book.description?.let { Text(it, style = Type.Secondary) } // the author
                    }
                }
            }
            item {
                MCard {
                    val finishedOn = ui.finishedOn
                    if (book.isFinished && finishedOn != null) {
                        // Finished: 100%, the day, and Read again to start over (its reading days stay).
                        val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
                        val day = remember(finishedOn, locale) { finishedOn.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", locale)) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${book.percent}%", style = Type.Number)
                            Text(
                                stringResource(R.string.book_finished_on, day), style = Type.Secondary,
                                modifier = Modifier.padding(start = 10.dp).weight(1f),
                            )
                            Box(
                                Modifier.padding(start = 8.dp).heightIn(min = 44.dp).clip(CircleShape).border(1.5.dp, Tokens.PillBorder, CircleShape)
                                    .clickable(role = Role.Button, onClick = onReadAgain).padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center,
                            ) { Text(stringResource(R.string.book_read_again), style = Type.Body.copy(fontWeight = FontWeight.SemiBold)) }
                        }
                    } else Row(verticalAlignment = Alignment.Bottom) {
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
            item { NotesCard(notes, ui.today, stringResource(R.string.notes_other_day_tap), onOpen = { noteDay = it }) }
            // Delete in plain sight at the end of the page, as Stop habit is on a habit's (the list's swipe is a shortcut).
            item {
                Box(
                    Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp))
                        .border(1.dp, Tokens.Border, RoundedCornerShape(14.dp)).background(Tokens.Card)
                        .clickable(role = Role.Button) { confirmDelete = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Cupertino.Trash, null, tint = Tokens.Danger, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.book_delete), style = Type.Body.copy(color = Tokens.Danger, fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }
    noteDay?.let { day -> NoteDialog(day, noteDays[day]?.text.orEmpty(), onDismiss = { noteDay = null }, onSave = { onSaveNote(day, it); noteDay = null }) }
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
private fun Stat(color: Color, text: String) {
    Text(
        text,
        style = Type.Secondary.copy(fontSize = 13.sp, color = Tokens.Ink),
        modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(color.copy(alpha = 0.10f)).padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

// --- Editor ----------------------------------------------------------------------------------------------

/** [author] is stored as the book's description, which has always held "author or description". */
data class BookDraft(
    val title: String,
    val pages: String,
    val author: String,
    val iconKey: String?,
    val colorKey: String?,
    val page: String = "0",
) {
    private val total: Int get() = pages.toIntOrNull() ?: 0
    val canSave: Boolean get() = title.isNotBlank() && total in 1..100_000 && (page.toIntOrNull() ?: -1) in 0..total
    val finished: Boolean get() = total > 0 && page.toIntOrNull() == total
}

@HiltViewModel
class BookEditorViewModel @Inject constructor(
    private val books: BookRepository,
    private val dayState: DayStateSource,
    private val clock: Clock,
) : ViewModel() {
    private val _draft = MutableStateFlow<BookDraft?>(null)
    val draft: StateFlow<BookDraft?> = _draft
    private var id = 0L
    private var savedPage = 0

    fun load(bookId: Long) = viewModelScope.launch {
        id = bookId
        val b = books.observeBooks().first().firstOrNull { it.id == bookId } ?: return@launch
        savedPage = b.currentPage
        _draft.value = BookDraft(b.title, b.totalPages.toString(), b.description.orEmpty(), b.iconKey, b.colorKey, b.currentPage.toString())
    }

    fun update(change: (BookDraft) -> BookDraft) { _draft.value = _draft.value?.let(change) }

    /** Saves the details, then moves the bookmark like reading does (the pages count toward today; the last page finishes). */
    suspend fun save(): Boolean {
        val d = _draft.value ?: return false
        if (!d.canSave) return false
        books.updateBook(id, d.title, d.pages.toInt(), d.author, d.iconKey, d.colorKey)
        val page = d.page.toInt()
        if (page != savedPage.coerceAtMost(d.pages.toInt())) books.setPage(id, page, clock.instant(), dayState.state.first().today)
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

/**
 * × / Edit book / Save; then Title, Author, Pages beside the page you're on, Icon and colour, and Mark as finished
 * beside Delete. Mark as finished moves the bookmark to the last page and saves.
 */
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
    val colour = draft.colorKey ?: BOOK_COLOR
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ModalHeader(stringResource(R.string.book_edit_title), stringResource(R.string.cancel), stringResource(R.string.save), onClose, onSave, actionEnabled = draft.canSave)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            EditorField(stringResource(R.string.book_title_label), draft.title, { v -> onChange { it.copy(title = v.take(80)) } })
            EditorField(
                stringResource(R.string.book_author_label), draft.author, { v -> onChange { it.copy(author = v.take(140)) } },
                placeholder = stringResource(R.string.book_author_hint),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                EditorField(
                    stringResource(R.string.book_pages_label), draft.pages, { v -> onChange { it.copy(pages = v.filter(Char::isDigit).take(6)) } },
                    KeyboardType.Number, modifier = Modifier.weight(1f),
                )
                EditorField(
                    stringResource(R.string.book_page_on_label), draft.page, { v -> onChange { it.copy(page = v.filter(Char::isDigit).take(6)) } },
                    KeyboardType.Number, modifier = Modifier.weight(1f),
                )
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(14.dp)).background(Tokens.Card)
                    .border(1.dp, Tokens.Border, RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button) { picking = true }.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.entry_icon_colour), style = Type.Body, modifier = Modifier.weight(1f))
                IconTile(draft.iconKey ?: BOOK_ICON, colour, null, size = 36.dp)
                Box(Modifier.padding(start = 10.dp).size(14.dp).clip(CircleShape).background(HabitPalette.color(colour)))
                Icon(Cupertino.ChevronForward, null, tint = Tokens.TextSecondary, modifier = Modifier.padding(start = 8.dp).size(16.dp))
            }
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!draft.finished) {
                    EditorButton(stringResource(R.string.book_mark_finished), Tokens.Ink, Tokens.PillBorder, Modifier.weight(1f)) {
                        onChange { it.copy(page = it.pages) }
                        onSave()
                    }
                }
                EditorButton(stringResource(R.string.delete), Tokens.Danger, Tokens.Danger, Modifier.weight(1f)) { confirmDelete = true }
            }
        }
    }
    if (picking) {
        IconColourSheet(
            draft.title, draft.iconKey ?: BOOK_ICON, colour, null,
            // The sheet's "ink" comes back as no colour, and a book with no colour is drawn in the book purple.
            onDone = { icon, c -> onChange { it.copy(iconKey = icon, colorKey = c ?: "ink") }; picking = false },
            onDismiss = { picking = false },
        )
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

/** An outlined pill the width it's given. */
@Composable
private fun EditorButton(text: String, color: androidx.compose.ui.graphics.Color, border: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 52.dp).clip(CircleShape).border(1.5.dp, border, CircleShape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = Type.Body.copy(fontWeight = FontWeight.SemiBold, color = color), maxLines = 1) }
}

@Composable
private fun EditorField(
    label: String,
    value: String,
    onValue: (String) -> Unit,
    keyboard: KeyboardType = KeyboardType.Text,
    placeholder: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(label, style = Type.Secondary.copy(fontWeight = FontWeight.SemiBold, color = Tokens.Ink), modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))
        val shape = RoundedCornerShape(14.dp)
        Box(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(shape).background(Tokens.Card).border(1.dp, Tokens.PillBorder, shape).padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty() && placeholder != null) Text(placeholder, style = Type.Body.copy(color = Tokens.Label))
            BasicTextField(
                value, onValue, textStyle = Type.Body, singleLine = true, cursorBrush = androidx.compose.ui.graphics.SolidColor(Tokens.Ink),
                keyboardOptions = KeyboardOptions(keyboardType = keyboard, capitalization = if (keyboard == KeyboardType.Text) KeyboardCapitalization.Words else KeyboardCapitalization.None),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
