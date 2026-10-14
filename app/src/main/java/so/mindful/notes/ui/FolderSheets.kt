package so.mindful.notes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import so.mindful.R
import so.mindful.notes.data.NotesFolderEntity
import so.mindful.ui.icons.ColorGrid
import so.mindful.ui.icons.IconPicker

/** What the folder editor edits; [id] null for a new folder. */
data class FolderDraft(val id: Long? = null, val parentId: Long? = null, val name: String = "", val iconKey: String? = null, val colorKey: String? = null)

/** Name, colour and icon or emoji of a folder. [onSave] returns false when the name is taken. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderEditorSheet(draft: FolderDraft, onSave: suspend (FolderDraft) -> Boolean, onDismiss: () -> Unit) {
    var d by remember { mutableStateOf(draft) }
    var taken by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    // The name is ready to type in, new or edited, with the caret after the current name.
    var nameField by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(draft.name, androidx.compose.ui.text.TextRange(draft.name.length))) }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = NotesColors.Page, dragHandle = null) {
        Column(Modifier.fillMaxHeight(0.94f).imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                BarText(stringResource(R.string.notes_cancel), onDismiss)
                Text(
                    stringResource(if (draft.id == null) R.string.notes_new_folder else R.string.notes_edit_folder),
                    style = NotesType.Headline, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                BarText(stringResource(R.string.notes_done), bold = true, enabled = d.name.isNotBlank(), onClick = {
                    scope.launch { if (onSave(d)) onDismiss() else taken = true }
                })
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(12.dp)).background(NotesColors.Card).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FolderGlyph(d.iconKey, d.colorKey, size = 30.dp)
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f)) {
                    if (d.name.isEmpty()) Text(stringResource(R.string.notes_name), style = NotesType.Body.copy(color = NotesColors.Secondary))
                    BasicTextField(
                        nameField, { v -> nameField = v.copy(text = v.text.take(80)); d = d.copy(name = nameField.text); taken = false }, singleLine = true, textStyle = NotesType.Body,
                        cursorBrush = SolidColor(NotesColors.Accent),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
            }
            if (taken) Text(stringResource(R.string.notes_name_taken), style = NotesType.Footnote.copy(color = NotesColors.Danger), modifier = Modifier.padding(horizontal = 32.dp))
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.notes_customize), style = NotesType.Headline, modifier = Modifier.weight(1f))
                if (d.iconKey != null || d.colorKey != null) BarText(stringResource(R.string.notes_default), { d = d.copy(iconKey = null, colorKey = null) })
            }
            ColorGrid(d.colorKey, { d = d.copy(colorKey = it) }, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), noneKey = null)
            Box(Modifier.weight(1f)) { IconPicker(d.iconKey, d.colorKey, { d = d.copy(iconKey = it) }) }
        }
    }
}

/**
 * Pick a folder to move notes (or a folder) into. [topLabel] is the first choice, "no folder" / "top level";
 * [exclude] hides a folder being moved and its subfolders.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderPickerSheet(
    title: String,
    folders: List<NotesFolderEntity>,
    topLabel: String,
    current: Long?,
    onPick: (Long?) -> Unit,
    onDismiss: () -> Unit,
    exclude: Long? = null,
) {
    val lines = remember(folders, exclude) { so.mindful.notes.NoteLists.pickerLines(folders, exclude) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = NotesColors.Page) {
        Column(Modifier.fillMaxHeight(0.8f)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                BarText(stringResource(R.string.notes_cancel), onDismiss)
                Text(title, style = NotesType.Headline, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(80.dp))
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn {
                item {
                    GroupCard {
                        PickLine(topLabel, 0, current == null, { Icon(Icons.Outlined.FolderOpen, null, tint = NotesColors.Accent, modifier = Modifier.size(24.dp)) }) { onDismiss(); onPick(null) }
                        lines.forEach { (f, depth) ->
                            RowSeparator()
                            PickLine(f.name, depth, current == f.id, { FolderGlyph(f.iconKey, f.colorKey, fallback = Icons.Outlined.Folder) }) { onDismiss(); onPick(f.id) }
                        }
                    }
                }
                item { Spacer(Modifier.height(32.dp)) }
            }
        }
    }
}

@Composable
private fun PickLine(name: String, depth: Int, selected: Boolean, glyph: @Composable () -> Unit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 14.dp + 20.dp * depth, end = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) { glyph() }
        Text(name, style = NotesType.Body, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 12.dp).weight(1f))
        if (selected) Icon(Icons.Outlined.Check, null, tint = NotesColors.Accent, modifier = Modifier.size(20.dp))
    }
}

/** A text prompt (rename a recording, a password …). */
@Composable
fun TextPromptDialog(
    title: String,
    initial: String,
    confirm: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    placeholder: String = "",
    password: Boolean = false,
    message: String? = null,
    error: String? = null,
    validate: (String) -> Boolean = { it.isNotBlank() },
) {
    var text by remember { mutableStateOf(initial) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NotesColors.Card,
        title = { Text(title, style = NotesType.Headline) },
        text = {
            Column {
                if (message != null) Text(message, style = NotesType.Body.copy(fontSize = 15.sp), modifier = Modifier.padding(bottom = 12.dp))
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(NotesColors.Fill).padding(horizontal = 12.dp, vertical = 10.dp)) {
                    if (text.isEmpty()) Text(placeholder, style = NotesType.Body.copy(color = NotesColors.Secondary))
                    BasicTextField(
                        text, { text = it }, singleLine = true, textStyle = NotesType.Body, cursorBrush = SolidColor(NotesColors.Accent),
                        visualTransformation = if (password) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
                        keyboardOptions = KeyboardOptions(keyboardType = if (password) androidx.compose.ui.text.input.KeyboardType.Password else androidx.compose.ui.text.input.KeyboardType.Text),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
                if (error != null) Text(error, style = NotesType.Footnote.copy(color = NotesColors.Danger), modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { onConfirm(text) }, enabled = validate(text)) {
                Text(confirm, style = NotesType.Body.copy(color = if (validate(text)) NotesColors.Accent else NotesColors.Tertiary, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold))
            }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text(stringResource(R.string.notes_cancel), style = NotesType.Accent) } },
    )
}
