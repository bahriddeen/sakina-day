package uz.sakina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.sakina.ui.icons.Cupertino
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

/**
 * The top of a screen that is a task to finish (the editor, reordering): × on the left to leave without keeping
 * anything ([closeLabel] for TalkBack), the [title], and [action] as a filled pill on the right.
 */
@Composable
fun ModalHeader(title: String, closeLabel: String, action: String, onClose: () -> Unit, onAction: () -> Unit, actionEnabled: Boolean = true) {
    Column(Modifier.fillMaxWidth().background(Tokens.Card).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { Icon(Cupertino.Xmark, closeLabel, tint = Tokens.Ink, modifier = Modifier.size(20.dp)) }
            Text(title, style = Type.ScreenTitle.copy(fontSize = 22.sp), modifier = Modifier.weight(1f).semantics { heading() })
            Box(
                Modifier.heightIn(min = 44.dp).clip(CircleShape).background(if (actionEnabled) Tokens.Selected else Tokens.Disabled)
                    .clickable(enabled = actionEnabled, role = Role.Button, onClick = onAction).padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(action, style = Type.Body.copy(fontWeight = FontWeight.SemiBold, color = if (actionEnabled) Tokens.OnSelected else Tokens.Card))
            }
        }
        HorizontalDivider(color = Tokens.Hairline)
    }
}
