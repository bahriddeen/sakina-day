package uz.sakina.ui.books

import uz.sakina.ui.components.AppSnackbarHost
import uz.sakina.ui.icons.Cupertino
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.heightIn
import uz.sakina.R
import uz.sakina.data.db.Book
import uz.sakina.ui.components.MCard
import uz.sakina.ui.components.ScreenHeader
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

data class BookActions(
    val onAdd: (NewBook) -> Boolean = { true },
    val onAdvance: (Book, Int) -> Unit = { _, _ -> },
    val onSetPage: (Book, Int) -> Unit = { _, _ -> },
    val onDelete: (Book) -> Unit = {},
    val onUndoDelete: () -> Unit = {},
    val onOpen: (Book) -> Unit = {},
)

@Composable
fun BooksScreen(onOpenBook: (Long) -> Unit = {}, vm: BooksViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    BooksContent(ui, BookActions({ vm.add(it) }, vm::advance, vm::setPage, vm::delete, vm::undoDelete, onOpen = { onOpenBook(it.id) }))
}

@Composable
fun BooksContent(ui: BooksUi, actions: BookActions, initiallyAdding: Boolean = false) {
    var adding by rememberSaveable { mutableStateOf(initiallyAdding) }
    var showFinished by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Book?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val deletedText = stringResource(R.string.books_deleted)
    val finishedText = stringResource(R.string.books_finished_snack)
    val undoText = stringResource(R.string.undo)

    fun delete(book: Book) {
        actions.onDelete(book)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            if (snackbar.showSnackbar(deletedText, undoText) == SnackbarResult.ActionPerformed) actions.onUndoDelete()
        }
    }

    fun setPage(book: Book, page: Int) {
        if (page >= book.totalPages && !book.isFinished) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            scope.launch { snackbar.showSnackbar(finishedText) }
        } else {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
        actions.onSetPage(book, page)
    }

    Box(Modifier.fillMaxSize().background(Tokens.Page)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(stringResource(R.string.books_title)) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Tokens.Selected)
                        .clickable(role = Role.Button) { adding = true },
                    contentAlignment = Alignment.Center,
                ) { Icon(Cupertino.Plus, stringResource(R.string.books_submit), tint = Tokens.OnSelected) }
            }
            LazyColumn(contentPadding = PaddingValues(16.dp)) {
                if (ui.reading.isEmpty() && ui.finished.isEmpty()) item { EmptyBooksCard(onAdd = { adding = true }) }
                else {
                    // Reading: a label with the count, then one card of books.
                    item(key = "reading-label") {
                        val count = ui.reading.size
                        SectionTitle(
                            stringResource(R.string.books_reading),
                            if (count == 1) stringResource(R.string.books_count_one) else stringResource(R.string.books_count, count),
                        )
                    }
                    item(key = "reading") {
                        BooksCard {
                            if (ui.reading.isEmpty()) {
                                Text(stringResource(R.string.books_empty), style = Type.Secondary, modifier = Modifier.padding(16.dp))
                            }
                            ui.reading.forEachIndexed { i, book ->
                                if (i > 0) HorizontalDivider(color = Tokens.Border)
                                SwipeToDelete(onDelete = { delete(book) }) {
                                    BookRow(book, onAdvance = { n ->
                                        if (book.currentPage + n >= book.totalPages) setPage(book, book.totalPages) else {
                                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                            actions.onAdvance(book, n)
                                        }
                                    }, onEditPage = { editing = book }, onOpen = { actions.onOpen(book) })
                                }
                            }
                        }
                    }
                    // Finished: one row with the count and ⌄ while folded; opened, a label with Hide and the books.
                    if (ui.finished.isNotEmpty()) {
                        val count = ui.finished.size
                        if (!showFinished) item(key = "finished-folded") {
                            val countText = if (count == 1) stringResource(R.string.books_count_one) else stringResource(R.string.books_count, count)
                            BooksCard(Modifier.padding(top = 16.dp)) {
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button) { showFinished = true }.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(stringResource(R.string.books_finished), style = Type.BodyStrong, modifier = Modifier.weight(1f))
                                    Text(countText, style = Type.Secondary)
                                    Icon(Cupertino.ChevronDown, null, tint = Tokens.TextSecondary, modifier = Modifier.padding(start = 8.dp).size(16.dp))
                                }
                            }
                        } else {
                            item(key = "finished-label") {
                                SectionTitle(stringResource(R.string.books_finished), stringResource(R.string.books_hide), Modifier.padding(top = 24.dp)) { showFinished = false }
                            }
                            item(key = "finished") {
                                BooksCard {
                                    ui.finished.forEachIndexed { i, book ->
                                        if (i > 0) HorizontalDivider(color = Tokens.Border)
                                        SwipeToDelete(onDelete = { delete(book) }) {
                                            BookRow(book, onAdvance = null, onEditPage = { editing = book }, onOpen = { actions.onOpen(book) })
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        AppSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
    }

    if (adding) AddBookSheet(onDismiss = { adding = false }, onAdd = actions.onAdd)

    editing?.let { book ->
        var value by remember(book.id) { mutableStateOf(book.currentPage.toString()) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(stringResource(R.string.books_set_page)) },
            text = { Field(value, { value = it.filter(Char::isDigit).take(6) }, "", KeyboardType.Number) },
            confirmButton = {
                TextButton(onClick = { value.toIntOrNull()?.let { setPage(book, it) }; editing = null }) { Text(stringResource(R.string.save), color = Tokens.Ink) }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text(stringResource(R.string.cancel), color = Tokens.Ink) } },
            containerColor = Tokens.Card,
        )
    }
}

/** "Reading" on the left, "3 books" (or a Hide button, [onAction]) on the right, above a card. */
@Composable
private fun SectionTitle(title: String, trailing: String, modifier: Modifier = Modifier, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = Type.BodyStrong, modifier = Modifier.weight(1f))
        if (onAction != null) {
            Text(
                trailing, style = Type.Secondary.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onAction).padding(horizontal = 6.dp, vertical = 4.dp),
            )
        } else {
            Text(trailing, style = Type.Secondary)
        }
    }
}

@Composable
private fun BooksCard(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(modifier.fillMaxWidth().clip(shape).background(Tokens.Card).border(1.dp, Tokens.Border, shape), content = content)
}

/**
 * A book: its icon, title, "Page 268 of 420 · 64%" (tap to type a page) and the bar in its colour, then the
 * +1 / +5 / +10 buttons. A finished one says "320 pages · finished 4 Oct 2026" over a full bar.
 */
@Composable
private fun BookRow(book: Book, onAdvance: ((Int) -> Unit)?, onEditPage: () -> Unit, onOpen: () -> Unit = {}) {
    val progress by animateFloatAsState(book.currentPage.toFloat() / book.totalPages, label = "progress")
    val color = bookColor(book)
    Row(Modifier.fillMaxWidth().background(Tokens.Card).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.Top) {
        uz.sakina.ui.icons.IconTile(
            book.iconKey ?: "material:quran", book.colorKey ?: "plum", null, size = 48.dp,
            modifier = Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onOpen),
        )
        Column(Modifier.padding(start = 14.dp).weight(1f)) {
            Text(
                book.title,
                style = Type.CardTitle.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.clickable(onClick = onOpen),
            )
            val finishedAt = book.finishedAt
            Text(
                if (finishedAt != null) {
                    // The phone's zone: a finished date only ever shifts by a day for someone travelling.
                    val date = finishedAt.atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                    stringResource(R.string.books_finished_line, book.totalPages, date.format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)))
                } else {
                    stringResource(R.string.books_progress, book.currentPage, book.totalPages, book.percent)
                },
                style = Type.Secondary,
                modifier = Modifier.padding(top = 2.dp).clickable(onClick = onEditPage),
            )
            Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Tokens.BookTrack)) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).clip(RoundedCornerShape(3.dp)).background(color))
            }
            if (onAdvance != null) {
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (n in listOf(1, 5, 10)) {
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
}

@Composable
private fun SwipeToDelete(onDelete: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(Modifier.fillMaxSize().background(Tokens.Danger).padding(horizontal = 18.dp), contentAlignment = Alignment.CenterEnd) {
                Icon(Cupertino.Trash, null, tint = Tokens.OnDanger)
            }
        },
        onDismiss = {
            onDelete()
            scope.launch { state.snapTo(SwipeToDismissBoxValue.Settled) }
        },
    ) { content() }
}

@Composable
private fun Field(value: String, onValue: (String) -> Unit, placeholder: String, type: KeyboardType) {
    val shape = RoundedCornerShape(8.dp)
    BasicTextField(
        value = value,
        onValueChange = onValue,
        singleLine = true,
        textStyle = Type.Body,
        cursorBrush = SolidColor(Tokens.Ink),
        keyboardOptions = KeyboardOptions(keyboardType = type),
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().clip(shape).border(1.dp, Tokens.PillBorder, shape).padding(14.dp)) {
                if (value.isEmpty()) Text(placeholder, style = Type.Body.copy(color = Tokens.Label))
                inner()
            }
        },
    )
}
