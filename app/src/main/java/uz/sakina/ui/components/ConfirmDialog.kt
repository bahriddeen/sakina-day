package uz.sakina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import uz.sakina.R
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

/**
 * "Are you sure?" before something that can't be undone: a bold title, one line of [body], then Cancel and a
 * filled [confirm] pill on the right (red when [danger]).
 */
@Composable
fun ConfirmDialog(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, danger: Boolean = true) {
    Dialog(onDismissRequest = onDismiss) {
        ConfirmCard(title, body, confirm, onConfirm, onDismiss, danger)
    }
}

/** What [ConfirmDialog] draws, without the window (the screenshot tests render this). */
@Composable
fun ConfirmCard(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit, danger: Boolean = true) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Tokens.Card).padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 20.dp)) {
        Text(title, style = Type.Body.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold))
        Text(body, style = Type.Secondary.copy(fontSize = 16.sp, lineHeight = 23.sp), modifier = Modifier.padding(top = 12.dp))
        Row(
            Modifier.fillMaxWidth().padding(top = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DialogTextButton(stringResource(R.string.cancel), onDismiss)
            DialogPillButton(confirm, onConfirm, danger = danger)
        }
    }
}

/** The quiet choice at the foot of a dialog or sheet: bold ink text, no fill. */
@Composable
fun DialogTextButton(text: String, onClick: () -> Unit) {
    Text(
        text,
        style = Type.Body.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
        modifier = Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onClick).heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 13.dp),
    )
}

/** The main choice at the foot of a dialog or sheet: a filled pill, ink or (when [danger]) red. */
@Composable
fun DialogPillButton(text: String, onClick: () -> Unit, danger: Boolean = false, enabled: Boolean = true) {
    val fill = when {
        !enabled -> Tokens.Disabled
        danger -> Tokens.Danger
        else -> Tokens.Selected
    }
    val content = when {
        !enabled -> Tokens.Card
        danger -> Tokens.OnDanger
        else -> Tokens.OnSelected
    }
    Text(
        text,
        style = Type.Body.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = content),
        modifier = Modifier.clip(CircleShape).background(fill).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp).padding(horizontal = 26.dp, vertical = 13.dp),
    )
}
