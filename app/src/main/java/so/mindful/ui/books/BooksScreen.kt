package so.mindful.ui.books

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import so.mindful.R
import so.mindful.data.db.Book
import so.mindful.ui.components.MCard
import so.mindful.ui.components.OutlineButton
import so.mindful.ui.components.PrimaryButton
import so.mindful.ui.components.ScreenHeader
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

data class BookActions(
    val onAdd: (String, String) -> Boolean = { _, _ -> true },
    val onAdvance: (Book, Int) -> Unit = { _, _ -> },
    val onSetPage: (Book, Int) -> Unit = { _, _ -> },
    val onDelete: (Book) -> Unit = {},
    val onUndoDelete: () -> Unit = {},
    val onOpen: (Book) -> Unit = {},
)

@Composable
fun BooksScreen(onOpenBook: (Long) -> Unit = {}, vm: BooksViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    BooksContent(ui, BookActions(vm::add, vm::advance, vm::setPage, vm::delete, vm::undoDelete, onOpen = { onOpenBook(it.id) }))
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
            ScreenHeader(stringResource(R.string.books_title), stringResource(R.string.books_subtitle))
            LazyColumn(contentPadding = PaddingValues(16.dp)) {
                item {
                    MCard {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.books_reading), style = Type.CardTitle.copy(fontWeight = FontWeight.Normal))
                                val n = ui.reading.size
                                Text(if (n == 1) stringResource(R.string.books_count_one) else stringResource(R.string.books_count, n), style = Type.Secondary)
                            }
                            Icon(Icons.Outlined.Add, stringResource(R.string.books_submit), tint = Tokens.Ink, modifier = Modifier.clickable { adding = !adding }.padding(4.dp))
                        }
                        if (adding) AddBookForm(onSubmit = { t, p -> actions.onAdd(t, p).also { if (it) adding = false } }, onCancel = { adding = false })
                        if (ui.reading.isEmpty() && !adding) {
                            Text(stringResource(R.string.books_empty), style = Type.Secondary, modifier = Modifier.padding(top = 16.dp))
                        }
                        ui.reading.forEach { book ->
                            SwipeToDelete(onDelete = { delete(book) }) {
                                BookRow(book, onAdvance = { n ->
                                    if (book.currentPage + n >= book.totalPages) setPage(book, book.totalPages) else {
                                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        actions.onAdvance(book, n)
                                    }
                                }, onEditPage = { editing = book }, onOpen = { actions.onOpen(book) })
                            }
                            HorizontalDivider(color = Tokens.Border)
                        }
                        if (ui.finished.isNotEmpty()) {
                            Text(
                                stringResource(if (showFinished) R.string.books_hide_finished else R.string.books_show_finished, ui.finished.size),
                                style = Type.Secondary,
                                modifier = Modifier.padding(top = 14.dp).clickable { showFinished = !showFinished },
                            )
                            if (showFinished) ui.finished.forEach { book ->
                                SwipeToDelete(onDelete = { delete(book) }) {
                                    BookRow(book, onAdvance = null, onEditPage = { editing = book }, onOpen = { actions.onOpen(book) })
                                }
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
    }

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

@Composable
private fun BookRow(book: Book, onAdvance: ((Int) -> Unit)?, onEditPage: () -> Unit, onOpen: () -> Unit = {}) {
    val progress by animateFloatAsState(book.currentPage.toFloat() / book.totalPages, label = "progress")
    val color = if (book.isFinished) Tokens.Label else bookColor(book)
    Row(Modifier.fillMaxWidth().background(Tokens.Card).padding(vertical = 14.dp)) {
        so.mindful.ui.icons.IconTile(
            book.iconKey ?: "material:quran", book.colorKey ?: "plum", null, size = 40.dp,
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onOpen),
        )
        Column(Modifier.padding(start = 14.dp).weight(1f)) {
            Text(
                book.title,
                style = Type.CardTitle.copy(fontWeight = FontWeight.Normal, color = if (book.isFinished) Tokens.TextSecondary else Tokens.Ink),
                modifier = Modifier.clickable(onClick = onOpen),
            )
            Text(
                stringResource(R.string.books_progress, book.currentPage, book.totalPages, book.percent),
                style = Type.Secondary,
                modifier = Modifier.padding(top = 4.dp).clickable(onClick = onEditPage),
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
                Icon(Icons.Outlined.DeleteOutline, null, tint = Tokens.OnDanger)
            }
        },
        onDismiss = {
            onDelete()
            scope.launch { state.snapTo(SwipeToDismissBoxValue.Settled) }
        },
    ) { content() }
}

@Composable
private fun AddBookForm(onSubmit: (String, String) -> Boolean, onCancel: () -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var pages by rememberSaveable { mutableStateOf("") }
    Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Field(title, { title = it }, stringResource(R.string.books_title_placeholder), KeyboardType.Text)
        Field(pages, { pages = it.filter(Char::isDigit).take(6) }, stringResource(R.string.books_pages_placeholder), KeyboardType.Number)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(stringResource(R.string.books_submit), enabled = title.isNotBlank() && (pages.toIntOrNull() ?: 0) > 0, onClick = { if (onSubmit(title, pages)) { title = ""; pages = "" } })
            OutlineButton(stringResource(R.string.cancel), onClick = onCancel)
        }
    }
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
