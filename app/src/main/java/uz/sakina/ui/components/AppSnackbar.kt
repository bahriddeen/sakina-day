package uz.sakina.ui.components

import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.SnackbarDuration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import uz.sakina.ui.theme.LocalMindfulColors
import uz.sakina.ui.theme.Type

/** How long a message stays: long enough to tap Undo, short enough not to linger (the owner asked for 3 s). */
const val SNACKBAR_MS = 3_000L

/**
 * The app's snackbar host: every "Task deleted · Undo" style message uses [AppSnackbar] and goes away after
 * [SNACKBAR_MS], whatever duration the screen asked for (Material's are 4 and 10 seconds).
 */
@Composable
fun AppSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    val current = state.currentSnackbarData
    LaunchedEffect(current) {
        if (current != null && current.visuals.duration != SnackbarDuration.Indefinite) {
            delay(SNACKBAR_MS)
            current.dismiss()
        }
    }
    SnackbarHost(state, modifier) { AppSnackbar(it) }
}

/**
 * A floating message in the theme's colour (Ink near-black, Raspberry raspberry, and so on), with the theme's
 * matching text colour, which every theme keeps at 4.5:1 or better. The action sits on a soft pill so it reads as
 * a button. The body style's own ink colour is never used here: on a dark bar it would vanish.
 */
@Composable
fun AppSnackbar(data: SnackbarData) {
    val c = LocalMindfulColors.current
    val shape = RoundedCornerShape(16.dp)
    val bg = c.primary
    val fg = c.onPrimary
    Row(
        Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth()
            .shadow(12.dp, shape).clip(shape).background(bg)
            .heightIn(min = 52.dp).padding(start = 18.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            data.visuals.message, style = Type.Body.copy(color = fg), maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(vertical = 14.dp),
        )
        data.visuals.actionLabel?.let { label ->
            Box(
                Modifier.padding(start = 8.dp).clip(RoundedCornerShape(10.dp)).background(fg.copy(alpha = 0.16f))
                    .clickable(role = Role.Button) { data.performAction() }.padding(horizontal = 14.dp, vertical = 8.dp),
            ) { Text(label, style = Type.Body.copy(color = fg, fontWeight = FontWeight.SemiBold)) }
        }
    }
}
