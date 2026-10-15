package uz.sakina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import uz.sakina.ui.theme.LocalMindfulColors
import uz.sakina.ui.theme.Type

/** The app's snackbar host: every "Task deleted · Undo" style message uses [AppSnackbar]. */
@Composable
fun AppSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier) { AppSnackbar(it) }
}

/**
 * A floating message: a dark rounded bar on light pages, a raised grey one on dark pages, with its own text
 * colour (the body style's ink colour would vanish on it) and the action in the accent colour.
 */
@Composable
fun AppSnackbar(data: SnackbarData) {
    val c = LocalMindfulColors.current
    val shape = RoundedCornerShape(16.dp)
    val bg = if (c.isDark) c.surfaceVariant else c.onSurface
    val fg = if (c.isDark) c.onSurface else c.surface
    Row(
        Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth()
            .shadow(12.dp, shape).clip(shape).background(bg)
            .then(if (c.isDark) Modifier.border(1.dp, c.outlineVariant, shape) else Modifier)
            .heightIn(min = 52.dp).padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            data.visuals.message, style = Type.Body.copy(color = fg), maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(vertical = 14.dp),
        )
        data.visuals.actionLabel?.let { label ->
            Box(
                Modifier.padding(start = 8.dp).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button) { data.performAction() }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) { Text(label, style = Type.Body.copy(color = actionColor(c.secondary, bg, fg), fontWeight = FontWeight.SemiBold)) }
        }
    }
}

/** The accent when it stands out on the bar (WCAG 3:1), otherwise the bar's text colour (Ink's accent is near black). */
private fun actionColor(accent: Color, bg: Color, fg: Color): Color {
    val a = accent.luminance() + 0.05f
    val b = bg.luminance() + 0.05f
    return if (maxOf(a, b) / minOf(a, b) >= 3f) accent else fg
}
