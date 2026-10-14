package so.mindful.notes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import so.mindful.R
import so.mindful.notes.data.NotesRepository

/** Why a password dialog is open. */
enum class PasswordAsk { UNLOCK, LOCK, CREATE, CHANGE, REMOVE }

/**
 * The notes password dialogs. [onSubmit] gets the typed password(s) (current and new for [PasswordAsk.CHANGE]) and
 * returns an error message to show, or null when done.
 */
@Composable
fun PasswordDialog(ask: PasswordAsk, onSubmit: suspend (current: String, new: String) -> String?, onDismiss: () -> Unit) {
    val needsCurrent = ask != PasswordAsk.CREATE
    val needsNew = ask == PasswordAsk.CREATE || ask == PasswordAsk.CHANGE
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var verify by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val tooShort = stringResource(R.string.notes_password_rule)
    val mismatch = stringResource(R.string.notes_password_mismatch)
    val title = stringResource(
        when (ask) {
            PasswordAsk.UNLOCK, PasswordAsk.LOCK -> R.string.notes_enter_password
            PasswordAsk.CREATE -> R.string.notes_set_password
            PasswordAsk.CHANGE -> R.string.notes_change_password
            PasswordAsk.REMOVE -> R.string.notes_remove_password
        },
    )
    val message = when (ask) {
        PasswordAsk.CREATE -> stringResource(R.string.notes_create_password_desc)
        PasswordAsk.REMOVE -> stringResource(R.string.notes_remove_password_desc)
        else -> null
    }
    val ready = !busy && (!needsCurrent || current.isNotEmpty()) && (!needsNew || (new.isNotEmpty() && verify.isNotEmpty()))
    val submit = {
        if (ready) when {
            needsNew && new.length < NotesRepository.MIN_PASSWORD -> error = tooShort
            needsNew && new != verify -> error = mismatch
            else -> scope.launch {
                busy = true
                val e = onSubmit(current, new)
                busy = false
                if (e == null) onDismiss() else error = e
            }
        }
        Unit
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NotesColors.Card,
        title = { Text(title, style = NotesType.Headline) },
        text = {
            Column {
                if (message != null) Text(message, style = NotesType.Body.copy(fontSize = 15.sp), modifier = Modifier.padding(bottom = 12.dp))
                if (needsCurrent) PasswordField(current, { current = it; error = null }, stringResource(if (ask == PasswordAsk.CHANGE) R.string.notes_current_password else R.string.notes_password), focus = true, onDone = if (needsNew) null else submit)
                if (needsNew) {
                    PasswordField(new, { new = it; error = null }, stringResource(if (ask == PasswordAsk.CHANGE) R.string.notes_new_password else R.string.notes_password), focus = !needsCurrent)
                    PasswordField(verify, { verify = it; error = null }, stringResource(R.string.notes_verify), onDone = submit)
                }
                if (error != null) Text(error!!, style = NotesType.Footnote.copy(color = NotesColors.Danger), modifier = Modifier.padding(top = 4.dp))
            }
        },
        confirmButton = {
            TextButton(enabled = ready, onClick = submit) {
                Text(
                    stringResource(if (ask == PasswordAsk.REMOVE) R.string.notes_remove else R.string.notes_ok),
                    style = NotesType.Body.copy(color = if (ready) (if (ask == PasswordAsk.REMOVE) NotesColors.Danger else NotesColors.Accent) else NotesColors.Tertiary, fontWeight = FontWeight.SemiBold),
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.notes_cancel), style = NotesType.Accent) } },
    )
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, placeholder: String, focus: Boolean = false, onDone: (() -> Unit)? = null) {
    val requester = remember { FocusRequester() }
    if (focus) LaunchedEffect(Unit) { runCatching { requester.requestFocus() } }
    Box(Modifier.padding(vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(NotesColors.Fill).padding(horizontal = 12.dp, vertical = 10.dp)) {
        if (value.isEmpty()) Text(placeholder, style = NotesType.Body.copy(color = NotesColors.Secondary))
        BasicTextField(
            value, onChange, singleLine = true, textStyle = NotesType.Body, cursorBrush = SolidColor(NotesColors.Accent),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = if (onDone != null) androidx.compose.ui.text.input.ImeAction.Done else androidx.compose.ui.text.input.ImeAction.Next),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone?.invoke() }),
            modifier = Modifier.fillMaxWidth().focusRequester(requester),
        )
    }
}
