package uz.sakina.ui.books

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import uz.sakina.R
import uz.sakina.ui.components.DialogPillButton
import uz.sakina.ui.components.DialogTextButton
import uz.sakina.ui.components.ScreenHeader
import uz.sakina.ui.icons.Cupertino
import uz.sakina.ui.icons.HabitPalette
import uz.sakina.ui.icons.IconPicker
import uz.sakina.ui.icons.IconTile
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

/** What the Add a book sheet collects. Null icon and colour mean the book defaults (see [BOOK_ICON], [BOOK_COLOR]). */
data class NewBook(
    val title: String = "",
    val author: String = "",
    val pages: String = "",
    val iconKey: String? = null,
    val colorKey: String? = null,
) {
    val canAdd: Boolean get() = title.isNotBlank() && (pages.toIntOrNull() ?: 0) in 1..100_000
}

const val BOOK_ICON = "material:quran"
const val BOOK_COLOR = "plum"

/** Icons offered straight away; the last tile opens the full picker. */
private val QUICK_ICONS = listOf(BOOK_ICON, "material:stories", "material:idea", "material:write", "material:science")

/** The first card on an empty Books tab. */
@Composable
fun EmptyBooksCard(onAdd: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Tokens.Card).border(1.dp, Tokens.Border, shape).padding(20.dp)) {
        Text(stringResource(R.string.books_empty_title), style = Type.CardTitle.copy(fontWeight = FontWeight.SemiBold))
        Text(stringResource(R.string.books_empty_body), style = Type.Secondary.copy(fontSize = 16.sp, lineHeight = 23.sp), modifier = Modifier.padding(top = 6.dp))
        Row(
            Modifier.padding(top = 20.dp).fillMaxWidth().heightIn(min = 54.dp).clip(CircleShape).background(Tokens.Selected)
                .clickable(role = Role.Button, onClick = onAdd),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Cupertino.Plus, null, tint = Tokens.OnSelected, modifier = Modifier.size(20.dp))
            Text(
                stringResource(R.string.books_submit),
                style = Type.Body.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Tokens.OnSelected),
                modifier = Modifier.padding(start = 10.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBookSheet(onDismiss: () -> Unit, onAdd: (NewBook) -> Boolean) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = Tokens.Card) {
        AddBookContent(onCancel = ::close, onAdd = { book -> if (onAdd(book)) close() })
    }
}

@Composable
fun AddBookContent(onCancel: () -> Unit, onAdd: (NewBook) -> Unit, initial: NewBook = NewBook()) {
    var book by rememberSaveable(stateSaver = NewBookSaver) { mutableStateOf(initial) }
    var picking by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState())
            .padding(start = 22.dp, end = 22.dp, bottom = 16.dp),
    ) {
        Text(stringResource(R.string.books_submit), style = Type.CardTitle.copy(fontWeight = FontWeight.SemiBold))
        BookField(
            stringResource(R.string.book_title_label), book.title, { v -> book = book.copy(title = v.take(80)) },
            stringResource(R.string.books_title_placeholder), Modifier.padding(top = 18.dp), capitalize = true,
        )
        BookField(
            stringResource(R.string.books_author_label), book.author, { v -> book = book.copy(author = v.take(140)) },
            stringResource(R.string.books_author_placeholder), Modifier.padding(top = 16.dp), capitalize = true,
        )
        BookField(
            stringResource(R.string.book_pages_label), book.pages, { v -> book = book.copy(pages = v.filter(Char::isDigit).take(6)) },
            stringResource(R.string.books_pages_placeholder), Modifier.padding(top = 16.dp), keyboard = KeyboardType.Number,
        )
        Text(stringResource(R.string.books_look_label), style = labelStyle(false), modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
        IconRow(book.iconKey ?: BOOK_ICON, book.colorKey ?: BOOK_COLOR, onPick = { book = book.copy(iconKey = it) }, onMore = { picking = true })
        ColorRow(book.colorKey ?: BOOK_COLOR, onPick = { book = book.copy(colorKey = it) }, Modifier.padding(top = 12.dp))
        if (!book.canAdd) {
            Text(stringResource(R.string.books_pages_hint), style = Type.Secondary.copy(fontSize = 13.sp), modifier = Modifier.padding(top = 14.dp))
        }
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
            DialogTextButton(stringResource(R.string.cancel), onCancel)
            DialogPillButton(stringResource(R.string.add), onClick = { onAdd(book) }, enabled = book.canAdd)
        }
    }
    if (picking) {
        Dialog(onDismissRequest = { picking = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(Modifier.fillMaxSize().background(Tokens.Page)) {
                ScreenHeader(stringResource(R.string.habit_pick_icon), null) {
                    Icon(Cupertino.ChevronBack, stringResource(R.string.cd_back), tint = Tokens.Ink, modifier = Modifier.clip(CircleShape).clickable { picking = false }.padding(6.dp))
                }
                IconPicker(book.iconKey ?: BOOK_ICON, book.colorKey ?: BOOK_COLOR, { key -> book = book.copy(iconKey = key); picking = false })
            }
        }
    }
}

private val NewBookSaver = androidx.compose.runtime.saveable.listSaver<NewBook, String?>(
    save = { listOf(it.title, it.author, it.pages, it.iconKey, it.colorKey) },
    restore = { NewBook(it[0].orEmpty(), it[1].orEmpty(), it[2].orEmpty(), it[3], it[4]) },
)

@Composable
private fun labelStyle(focused: Boolean) =
    Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (focused) Tokens.Ink else Tokens.TextSecondary)

/** A labelled, outlined field; the outline and label turn ink while it has focus. */
@Composable
private fun BookField(
    label: String,
    value: String,
    onValue: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text,
    capitalize: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(14.dp)
    Column(modifier) {
        Text(label, style = labelStyle(focused), modifier = Modifier.padding(bottom = 8.dp))
        BasicTextField(
            value = value,
            onValueChange = onValue,
            singleLine = true,
            textStyle = Type.Body,
            cursorBrush = SolidColor(Tokens.Ink),
            interactionSource = interaction,
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboard,
                capitalization = if (capitalize) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
            ),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().clip(shape)
                        .border(if (focused) 2.dp else 1.dp, if (focused) Tokens.Ink else Tokens.PillBorder, shape)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                ) {
                    if (value.isEmpty()) Text(placeholder, style = Type.Body.copy(color = Tokens.Label))
                    inner()
                }
            },
        )
    }
}

/** A few book icons in the chosen colour, then a tile for the full picker. A key picked there joins the front. */
@Composable
private fun IconRow(selected: String, colorKey: String, onPick: (String) -> Unit, onMore: () -> Unit) {
    val keys = if (selected in QUICK_ICONS) QUICK_ICONS else listOf(selected) + QUICK_ICONS.dropLast(1)
    val ring = HabitPalette.color(colorKey)
    val shape = RoundedCornerShape(15.dp)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        keys.forEach { key ->
            val on = key == selected
            BoxWithConstraints(
                Modifier.weight(1f).aspectRatio(1f).clip(shape).then(if (on) Modifier.border(2.dp, ring, shape) else Modifier)
                    .clickable(role = Role.RadioButton) { onPick(key) }
                    .semantics { this.selected = on },
                contentAlignment = Alignment.Center,
            ) { IconTile(key, colorKey, null, size = maxWidth - 10.dp) }
        }
        val more = stringResource(R.string.books_more_icons)
        Box(
            Modifier.weight(1f).aspectRatio(1f).clip(shape).border(1.dp, Tokens.PillBorder, shape).clickable(role = Role.Button, onClick = onMore)
                .semantics { contentDescription = more },
            contentAlignment = Alignment.Center,
        ) { Icon(Cupertino.SquareGrid2x2, null, tint = Tokens.Ink, modifier = Modifier.size(20.dp)) }
    }
}

/** The palette as rows of dots, all in view; the chosen one gets a ring. */
@Composable
private fun ColorRow(selected: String, onPick: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val keys = HabitPalette.offered(selected)
        val perRow = if (keys.size > 12) 7 else 6
        for (row in keys.chunked(perRow)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { key ->
                    val color = HabitPalette.color(key)
                    val on = key == selected
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).then(if (on) Modifier.border(2.dp, color, CircleShape) else Modifier)
                                .clickable(role = Role.RadioButton) { onPick(key) }
                                .semantics { contentDescription = key; this.selected = on },
                            contentAlignment = Alignment.Center,
                        ) { Box(Modifier.size(if (on) 26.dp else 30.dp).clip(CircleShape).background(color)) }
                    }
                }
                repeat(perRow - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

