package so.mindful.notes.ui.editor

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.outlined.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatColorReset
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.KeyboardHide
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import so.mindful.R
import so.mindful.notes.data.NoteTitle
import so.mindful.notes.doc.BlockType
import so.mindful.notes.doc.MathMode
import so.mindful.notes.doc.NoteOverview
import so.mindful.notes.doc.SpanKind
import so.mindful.notes.ui.BarIcon
import so.mindful.notes.ui.GroupCard
import so.mindful.notes.ui.GroupHeader
import so.mindful.notes.ui.NoteImages
import so.mindful.notes.ui.NotesColors
import so.mindful.notes.ui.NotesType
import so.mindful.notes.ui.RowSeparator
import so.mindful.ui.icons.HabitPalette

// ---- Toolbar above the keyboard ----

@Composable
fun EditorToolbar(
    editing: Boolean,
    onChecklist: () -> Unit,
    onFormat: () -> Unit,
    onList: (BlockType) -> Unit,
    onDivider: () -> Unit,
    onTakePhoto: () -> Unit,
    onChoosePhoto: () -> Unit,
    onRecord: () -> Unit,
    onLink: () -> Unit,
    onHideKeyboard: () -> Unit,
    onNewNote: () -> Unit,
) {
    var lists by remember { mutableStateOf(false) }
    var attach by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(color = NotesColors.Separator, thickness = 0.7.dp)
        Row(Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            BarIcon(Icons.Outlined.Checklist, stringResource(R.string.notes_list_check), onChecklist)
            BarIcon(Icons.Outlined.TextFields, stringResource(R.string.notes_cd_format), onFormat)
            Box {
                BarIcon(Icons.AutoMirrored.Outlined.FormatListBulleted, stringResource(R.string.notes_cd_list), { lists = true })
                DropdownMenu(lists, { lists = false }, containerColor = NotesColors.Card, shape = RoundedCornerShape(14.dp)) {
                    MenuLine(R.string.notes_list_bullet, Icons.AutoMirrored.Outlined.FormatListBulleted) { lists = false; onList(BlockType.BULLET) }
                    MenuLine(R.string.notes_list_dashed, Icons.Outlined.HorizontalRule) { lists = false; onList(BlockType.DASHED) }
                    MenuLine(R.string.notes_list_numbered, Icons.Outlined.FormatListNumbered) { lists = false; onList(BlockType.NUMBERED) }
                    MenuLine(R.string.notes_quote, Icons.Outlined.FormatQuote) { lists = false; onList(BlockType.QUOTE) }
                    MenuLine(R.string.notes_style_mono, Icons.Outlined.Code) { lists = false; onList(BlockType.MONO) }
                    MenuLine(R.string.notes_divider, Icons.Outlined.HorizontalRule) { lists = false; onDivider() }
                }
            }
            Box {
                BarIcon(Icons.Outlined.AttachFile, stringResource(R.string.notes_cd_attach), { attach = true })
                DropdownMenu(attach, { attach = false }, containerColor = NotesColors.Card, shape = RoundedCornerShape(14.dp)) {
                    MenuLine(R.string.notes_take_photo, Icons.Outlined.PhotoCamera) { attach = false; onTakePhoto() }
                    MenuLine(R.string.notes_choose_photo, Icons.Outlined.PhotoLibrary) { attach = false; onChoosePhoto() }
                    MenuLine(R.string.notes_record_audio, Icons.Outlined.Mic) { attach = false; onRecord() }
                }
            }
            BarIcon(Icons.Outlined.Link, stringResource(R.string.notes_add_link), onLink)
            Spacer(Modifier.weight(1f))
            if (editing) BarIcon(Icons.Outlined.KeyboardHide, stringResource(R.string.notes_cd_hide_keyboard), onHideKeyboard)
            else BarIcon(Icons.Outlined.EditNote, stringResource(R.string.notes_cd_new_note), onNewNote)
        }
    }
}

@Composable
fun MenuLine(label: Int, icon: ImageVector?, enabled: Boolean = true, danger: Boolean = false, checked: Boolean = false, onClick: () -> Unit) {
    val color = when { !enabled -> NotesColors.Tertiary; danger -> NotesColors.Danger; else -> NotesColors.Ink }
    DropdownMenuItem(
        text = { Text(stringResource(label), style = NotesType.Body.copy(color = color)) },
        trailingIcon = when {
            checked -> ({ Icon(Icons.Outlined.Check, null, tint = NotesColors.Accent, modifier = Modifier.size(20.dp)) })
            icon != null -> ({ Icon(icon, null, tint = color, modifier = Modifier.size(20.dp)) })
            else -> null
        },
        enabled = enabled,
        onClick = onClick,
    )
}

// ---- Format panel ("Aa") ----

private val panelColors = listOf("red", "orange", "amber", "green", "teal", "blue", "violet", "pink", "brown", "slate")

/** In place of the keyboard, like the reference app: line style, inline styles, colour, lists and nesting. */
@Composable
fun FormatPanel(
    lineType: BlockType?,
    active: Set<SpanKind>,
    onClose: () -> Unit,
    onStyle: (BlockType) -> Unit,
    onToggle: (SpanKind) -> Unit,
    onColor: (String?) -> Unit,
    onList: (BlockType) -> Unit,
    onIndent: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)).background(NotesColors.Card).padding(bottom = 10.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.notes_format), style = NotesType.Headline, modifier = Modifier.weight(1f))
            Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(NotesColors.Fill), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Close, stringResource(R.string.notes_done), tint = NotesColors.Secondary, modifier = Modifier.size(18.dp))
                }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StyleChip(stringResource(R.string.notes_style_title), lineType == BlockType.TITLE, NotesType.Body.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold)) { onStyle(BlockType.TITLE) }
            StyleChip(stringResource(R.string.notes_style_heading), lineType == BlockType.HEADING, NotesType.Body.copy(fontWeight = FontWeight.Bold)) { onStyle(BlockType.HEADING) }
            StyleChip(stringResource(R.string.notes_style_subheading), lineType == BlockType.SUBHEADING, NotesType.Body.copy(fontWeight = FontWeight.SemiBold)) { onStyle(BlockType.SUBHEADING) }
            StyleChip(stringResource(R.string.notes_style_body), lineType == BlockType.BODY, NotesType.Body) { onStyle(BlockType.BODY) }
            StyleChip(stringResource(R.string.notes_style_mono), lineType == BlockType.MONO, NotesType.Body.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 15.sp)) { onStyle(BlockType.MONO) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ToggleKey(Icons.Outlined.FormatBold, R.string.notes_bold, SpanKind.BOLD in active, Modifier.weight(1f)) { onToggle(SpanKind.BOLD) }
            ToggleKey(Icons.Outlined.FormatItalic, R.string.notes_italic, SpanKind.ITALIC in active, Modifier.weight(1f)) { onToggle(SpanKind.ITALIC) }
            ToggleKey(Icons.Outlined.FormatUnderlined, R.string.notes_underline, SpanKind.UNDERLINE in active, Modifier.weight(1f)) { onToggle(SpanKind.UNDERLINE) }
            ToggleKey(Icons.Outlined.FormatStrikethrough, R.string.notes_strike, SpanKind.STRIKE in active, Modifier.weight(1f)) { onToggle(SpanKind.STRIKE) }
            ToggleKey(Icons.Outlined.BorderColor, R.string.notes_highlight, SpanKind.HIGHLIGHT in active, Modifier.weight(1f)) { onToggle(SpanKind.HIGHLIGHT) }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(30.dp).clip(CircleShape).border(1.dp, NotesColors.Tertiary, CircleShape).clickable(role = Role.Button) { onColor(null) }, contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.FormatColorReset, stringResource(R.string.notes_default), tint = NotesColors.Secondary, modifier = Modifier.size(18.dp))
            }
            for (key in panelColors) {
                Box(Modifier.size(30.dp).clip(CircleShape).background(HabitPalette.of(key)).clickable(role = Role.Button) { onColor(key) })
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ToggleKey(Icons.AutoMirrored.Outlined.FormatListBulleted, R.string.notes_list_bullet, lineType == BlockType.BULLET, Modifier.weight(1f)) { onList(BlockType.BULLET) }
            ToggleKey(Icons.Outlined.HorizontalRule, R.string.notes_list_dashed, lineType == BlockType.DASHED, Modifier.weight(1f)) { onList(BlockType.DASHED) }
            ToggleKey(Icons.Outlined.FormatListNumbered, R.string.notes_list_numbered, lineType == BlockType.NUMBERED, Modifier.weight(1f)) { onList(BlockType.NUMBERED) }
            ToggleKey(Icons.Outlined.FormatQuote, R.string.notes_quote, lineType == BlockType.QUOTE, Modifier.weight(1f)) { onList(BlockType.QUOTE) }
            ToggleKey(Icons.AutoMirrored.Outlined.FormatIndentDecrease, R.string.notes_outdent, false, Modifier.weight(1f)) { onIndent(-1) }
            ToggleKey(Icons.AutoMirrored.Outlined.FormatIndentIncrease, R.string.notes_indent, false, Modifier.weight(1f)) { onIndent(+1) }
        }
    }
}

@Composable
private fun StyleChip(label: String, selected: Boolean, style: androidx.compose.ui.text.TextStyle, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(10.dp)).background(if (selected) NotesColors.AccentSoft else NotesColors.Page)
            .then(if (selected) Modifier.border(1.5.dp, NotesColors.Accent, RoundedCornerShape(10.dp)) else Modifier)
            .clickable(role = Role.RadioButton, onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    ) { Text(label, style = style, maxLines = 1) }
}

@Composable
private fun ToggleKey(icon: ImageVector, label: Int, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(42.dp).clip(RoundedCornerShape(10.dp)).background(if (on) NotesColors.Accent else NotesColors.Page)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, stringResource(label), tint = if (on) Color.White else NotesColors.Ink, modifier = Modifier.size(22.dp)) }
}

// ---- Link chip ----

/** Above the toolbar when the caret is on a link: open it, or take the link off. */
@Composable
fun LinkChip(label: String, onOpen: () -> Unit, onRemove: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f, fill = false).clip(RoundedCornerShape(18.dp)).background(NotesColors.AccentSoft).clickable(onClick = onOpen).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, tint = NotesColors.Accent, modifier = Modifier.size(18.dp))
            Text(label, style = NotesType.Body.copy(fontSize = 15.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp))
        }
        if (onRemove != null) BarIcon(Icons.Outlined.LinkOff, stringResource(R.string.notes_remove_link), onRemove)
    }
}

// ---- Find & Replace ----

@Composable
fun FindBar(state: FindState, count: Int, onChange: (FindState) -> Unit, onStep: (Int) -> Unit, onReplace: () -> Unit, onReplaceAll: () -> Unit, onClose: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(Modifier.fillMaxWidth().background(NotesColors.Page).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FieldBox(state.query, { onChange(state.copy(query = it)) }, stringResource(R.string.notes_find), Modifier.weight(1f).focusRequester(focus))
            Text(
                if (state.query.isEmpty()) "" else if (count == 0) "0" else stringResource(R.string.notes_match_of, state.index + 1, count),
                style = NotesType.Footnote, modifier = Modifier.padding(horizontal = 6.dp),
            )
            BarIcon(Icons.Outlined.KeyboardArrowUp, stringResource(R.string.notes_previous), { onStep(-1) }, enabled = count > 0)
            BarIcon(Icons.Outlined.KeyboardArrowDown, stringResource(R.string.notes_next), { onStep(1) }, enabled = count > 0)
            BarIcon(Icons.Outlined.Close, stringResource(R.string.notes_done), onClose)
        }
        if (state.replacing) {
            Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                FieldBox(state.replacement, { onChange(state.copy(replacement = it)) }, stringResource(R.string.notes_replace_with), Modifier.weight(1f))
                so.mindful.notes.ui.BarText(stringResource(R.string.notes_replace), onReplace, enabled = count > 0)
                so.mindful.notes.ui.BarText(stringResource(R.string.notes_replace_all), onReplaceAll, enabled = count > 0)
            }
        }
        Row(Modifier.padding(top = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OptionChip(stringResource(R.string.notes_match_case), state.matchCase) { onChange(state.copy(matchCase = !state.matchCase)) }
            OptionChip(stringResource(R.string.notes_whole_words), state.wholeWords) { onChange(state.copy(wholeWords = !state.wholeWords)) }
            OptionChip(stringResource(R.string.notes_replace), state.replacing) { onChange(state.copy(replacing = !state.replacing)) }
        }
    }
}

@Composable
fun FieldBox(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, capitalize: Boolean = false) {
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(NotesColors.Fill).padding(horizontal = 12.dp, vertical = 9.dp)) {
        if (value.isEmpty()) Text(placeholder, style = NotesType.Body.copy(color = NotesColors.Secondary), maxLines = 1)
        BasicTextField(
            value, onChange, singleLine = true, textStyle = NotesType.Body, cursorBrush = SolidColor(NotesColors.Accent),
            keyboardOptions = KeyboardOptions(capitalization = if (capitalize) KeyboardCapitalization.Sentences else KeyboardCapitalization.None, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun OptionChip(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(16.dp)).background(if (on) NotesColors.Accent else NotesColors.Card).clickable(role = Role.Switch, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) { Text(label, style = NotesType.Body.copy(fontSize = 14.sp, color = if (on) Color.White else NotesColors.Ink)) }
}

// ---- Links ----

/**
 * "Link To" after ">>" (or the link button): find a note by title, or create one; with the link button, a web
 * address can be typed instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkSheet(
    titles: List<NoteTitle>,
    currentId: Long?,
    allowUrl: Boolean,
    initialName: String,
    onNote: (Long, String) -> Unit,
    onCreate: (String) -> Unit,
    onUrl: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var name by remember { mutableStateOf(initialName) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val looksLikeUrl = allowUrl && query.isNotBlank() && ' ' !in query.trim() && ('.' in query || "://" in query)
    val found = remember(titles, query) {
        titles.filter { it.id != currentId && it.title.isNotBlank() && (query.isBlank() || it.title.contains(query.trim(), ignoreCase = true)) }.take(50)
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = NotesColors.Page) {
        Column(Modifier.fillMaxHeight(0.85f).imePadding()) {
            Text(stringResource(R.string.notes_link_to), style = NotesType.Headline, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), textAlign = TextAlign.Center)
            FieldBox(query, { query = it }, stringResource(if (allowUrl) R.string.notes_link_url_or_title else R.string.notes_select_note), Modifier.padding(horizontal = 16.dp).fillMaxWidth().focusRequester(focus))
            if (allowUrl) FieldBox(name, { name = it }, stringResource(R.string.notes_link_name), Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth(), capitalize = true)
            LazyColumn(Modifier.weight(1f).padding(top = 8.dp)) {
                item {
                    GroupCard {
                        if (looksLikeUrl) {
                            LinkLine(stringResource(R.string.notes_add_link_to, query.trim()), Icons.Outlined.Link) { onUrl(query.trim(), name) }
                            RowSeparator(16.dp)
                        }
                        if (query.isNotBlank() && !looksLikeUrl && found.none { it.title.equals(query.trim(), true) }) {
                            LinkLine(stringResource(R.string.notes_link_create, query.trim()), Icons.Outlined.Add) { onCreate(query.trim()) }
                            if (found.isNotEmpty()) RowSeparator(16.dp)
                        }
                        found.forEachIndexed { i, t ->
                            if (i > 0) RowSeparator(16.dp)
                            LinkLine(t.title, Icons.Outlined.StickyNote2) { onNote(t.id, name.ifBlank { t.title }) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LinkLine(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = NotesColors.Accent, modifier = Modifier.size(20.dp))
        Text(label, style = NotesType.Body, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 12.dp))
    }
}

// ---- Overview ----

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewSheet(o: NoteOverview, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = NotesColors.Page) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            Text(stringResource(R.string.notes_overview), style = NotesType.Headline, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            if (o.isEmpty) {
                Text(stringResource(R.string.notes_overview_empty), style = NotesType.Subhead, modifier = Modifier.fillMaxWidth().padding(32.dp), textAlign = TextAlign.Center)
                return@Column
            }
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile(pluralStringResource(R.plurals.notes_words, o.words, o.words), Modifier.weight(1f))
                StatTile(pluralStringResource(R.plurals.notes_characters, o.characters, o.characters), Modifier.weight(1f))
                StatTile(stringResource(R.string.notes_read_time, o.readMinutes), Modifier.weight(1f))
            }
            if (o.openTasks.isNotEmpty() || o.doneTasks > 0) {
                GroupHeader(stringResource(R.string.notes_overview_tasks))
                GroupCard {
                    Text(
                        pluralStringResource(R.plurals.notes_open_tasks, o.openTasks.size, o.openTasks.size) + " · " + pluralStringResource(R.plurals.notes_done_tasks, o.doneTasks, o.doneTasks),
                        style = NotesType.Footnote, modifier = Modifier.padding(start = 16.dp, top = 10.dp),
                    )
                    o.openTasks.forEach { BulletText("○  $it") }
                }
            }
            if (o.keyPoints.isNotEmpty()) {
                GroupHeader(stringResource(R.string.notes_overview_key_points))
                GroupCard { o.keyPoints.forEach { BulletText("•  $it") } }
            }
            if (o.links.isNotEmpty()) {
                GroupHeader(stringResource(R.string.notes_overview_links))
                GroupCard { o.links.forEach { BulletText(it) } }
            }
            if (o.images + o.recordings > 0) {
                GroupHeader(stringResource(R.string.notes_overview_attachments))
                GroupCard {
                    if (o.images > 0) BulletText(pluralStringResource(R.plurals.notes_images, o.images, o.images))
                    if (o.recordings > 0) BulletText(pluralStringResource(R.plurals.notes_recordings, o.recordings, o.recordings))
                }
            }
            Text(stringResource(R.string.notes_overview_offline), style = NotesType.Footnote, modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp))
        }
    }
}

@Composable
private fun StatTile(text: String, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(NotesColors.Card).padding(vertical = 14.dp, horizontal = 8.dp), contentAlignment = Alignment.Center) {
        Text(text, style = NotesType.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium), textAlign = TextAlign.Center)
    }
}

@Composable
private fun BulletText(text: String) = Text(text, style = NotesType.Body.copy(fontSize = 16.sp), modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))

// ---- Note Options ----

private val pageColors = listOf("amber", "orange", "rose", "plum", "sky", "teal", "green", "stone", "slate")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteOptionsSheet(
    background: String?,
    readOnly: Boolean,
    math: MathMode?,
    onBackground: (String?) -> Unit,
    onReadOnly: (Boolean) -> Unit,
    onMath: (MathMode?) -> Unit,
    onMathGuide: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = NotesColors.Page) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
            Text(stringResource(R.string.notes_note_options), style = NotesType.Headline, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            GroupHeader(stringResource(R.string.notes_background))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Swatch(NotesColors.Card, background == null) { onBackground(null) }
                for (k in pageColors) Swatch(NotesColors.page(k), background == k) { onBackground(k) }
            }
            Spacer(Modifier.height(16.dp))
            GroupCard {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.notes_read_only), style = NotesType.Body)
                        Text(stringResource(R.string.notes_read_only_desc), style = NotesType.Footnote)
                    }
                    Switch(readOnly, onReadOnly, colors = SwitchDefaults.colors(checkedTrackColor = NotesColors.Recover, checkedThumbColor = Color.White))
                }
            }
            GroupHeader(stringResource(R.string.notes_math_results))
            GroupCard {
                val choices = listOf(null to R.string.notes_math_default, MathMode.OFF to R.string.notes_math_off, MathMode.SUGGEST to R.string.notes_math_suggest, MathMode.INSERT to R.string.notes_math_insert)
                choices.forEachIndexed { i, (mode, label) ->
                    if (i > 0) RowSeparator(16.dp)
                    Row(Modifier.fillMaxWidth().clickable { onMath(mode) }.padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(label), style = NotesType.Body, modifier = Modifier.weight(1f))
                        if (math == mode) Icon(Icons.Outlined.Check, null, tint = NotesColors.Accent, modifier = Modifier.size(20.dp))
                    }
                }
                RowSeparator(16.dp)
                Text(stringResource(R.string.notes_math_examples), style = NotesType.Accent, modifier = Modifier.fillMaxWidth().clickable(onClick = onMathGuide).padding(horizontal = 16.dp, vertical = 13.dp))
            }
        }
    }
}

@Composable
private fun Swatch(color: Color, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(color)
            .border(if (selected) 2.5.dp else 1.dp, if (selected) NotesColors.Accent else NotesColors.Tertiary, CircleShape)
            .clickable(role = Role.RadioButton, onClick = onClick),
    )
}

// ---- Recording ----

/** Recording a voice note: time, level bars, pause and resume, Done. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordingSheet(recorder: so.mindful.notes.platform.NoteRecorder, defaultName: String, onDone: (so.mindful.notes.doc.Attachment?) -> Unit, onFailed: () -> Unit) {
    var elapsed by remember { mutableLongStateOf(0L) }
    var paused by remember { mutableStateOf(false) }
    val levels = remember { mutableStateListOf<Float>() }
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        started = recorder.start()
        if (!started) { onFailed(); return@LaunchedEffect }
        while (true) {
            delay(80)
            elapsed = recorder.elapsedMs()
            if (!recorder.paused) { levels += recorder.level(); if (levels.size > 48) levels.removeAt(0) }
        }
    }
    ModalBottomSheet(
        onDismissRequest = { recorder.cancel(); onDone(null) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { it != androidx.compose.material3.SheetValue.Hidden }),
        containerColor = NotesColors.Card,
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                so.mindful.notes.ui.BarText(stringResource(R.string.notes_cancel), { recorder.cancel(); onDone(null) })
                Text(stringResource(R.string.notes_new_recording), style = NotesType.Headline, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                so.mindful.notes.ui.BarText(stringResource(R.string.notes_done), { onDone(recorder.finish(defaultName)) }, bold = true, enabled = started)
            }
            Text(durationText(elapsed), style = NotesType.LargeTitle.copy(fontSize = 44.sp, fontWeight = FontWeight.Light, fontFeatureSettings = "tnum"), modifier = Modifier.padding(top = 18.dp))
            Row(Modifier.padding(vertical = 18.dp).height(56.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                for (i in 0 until 48) {
                    val l = levels.getOrNull(i - (48 - levels.size)) ?: 0f
                    Box(Modifier.width(3.dp).height((4 + 52 * l).dp).clip(RoundedCornerShape(2.dp)).background(if (paused) NotesColors.Tertiary else NotesColors.Danger))
                }
            }
            Box(
                Modifier.size(68.dp).clip(CircleShape).border(3.dp, NotesColors.Tertiary, CircleShape).clickable(role = Role.Button) {
                    if (recorder.paused) recorder.resume() else recorder.pause()
                    paused = recorder.paused
                },
                contentAlignment = Alignment.Center,
            ) {
                if (paused) Icon(Icons.Outlined.FiberManualRecord, stringResource(R.string.notes_resume), tint = NotesColors.Danger, modifier = Modifier.size(40.dp))
                else Icon(Icons.Outlined.Pause, stringResource(R.string.notes_pause), tint = NotesColors.Danger, modifier = Modifier.size(36.dp))
            }
            Text(stringResource(if (paused) R.string.notes_resume else R.string.notes_pause), style = NotesType.Footnote, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

// ---- Picture viewer ----

/** A picture full screen; pinch to zoom, drag to look around. */
@Composable
fun ImageViewer(file: File, onDismiss: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var dx by remember { mutableFloatStateOf(0f) }
    var dy by remember { mutableFloatStateOf(0f) }
    val image by produceState<ImageBitmap?>(null, file) { value = withContext(Dispatchers.IO) { NoteImages.load(file, 2048) } }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            image?.let {
                Image(
                    it, null, contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 6f)
                            dx = if (scale == 1f) 0f else dx + pan.x
                            dy = if (scale == 1f) 0f else dy + pan.y
                        }
                    }.graphicsLayer { scaleX = scale; scaleY = scale; translationX = dx; translationY = dy },
                )
            }
            Box(Modifier.statusBarsPadding().padding(8.dp).size(44.dp).clip(CircleShape).background(Color(0x66000000)).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Close, stringResource(R.string.notes_done), tint = Color.White)
            }
        }
    }
}

// ---- Locked ----

@Composable
fun LockedGate(onView: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Outlined.Lock, null, tint = NotesColors.Secondary, modifier = Modifier.size(56.dp))
        Text(stringResource(R.string.notes_note_locked), style = NotesType.Headline, modifier = Modifier.padding(top = 16.dp))
        Text(stringResource(R.string.notes_note_locked_desc), style = NotesType.Subhead, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        so.mindful.notes.ui.BarText(stringResource(R.string.notes_view_note), onView, bold = true, modifier = Modifier.padding(top = 12.dp))
    }
}

