package so.mindful.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import so.mindful.R
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

/** Round icon button: filled with the accent for the main action, outlined for secondary ones. */
@Composable
fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    filled: Boolean = false,
    enabled: Boolean = true,
    filledColor: Color = Tokens.Selected,
    /** The icon on [filledColor]. */
    contentColor: Color = Tokens.OnSelected,
) {
    val haptics = LocalHapticFeedback.current
    val tint = when {
        !enabled -> Tokens.Label
        filled -> contentColor
        else -> Tokens.Ink
    }
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            // A disabled main button keeps its icon readable: faint icon on a light disc.
            .background(if (filled) (if (enabled) filledColor else Tokens.Inset) else Tokens.Card)
            .then(if (filled && enabled) Modifier else Modifier.border(1.dp, if (enabled) Tokens.PillBorder else Tokens.Border, CircleShape))
            .clickable(enabled = enabled, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                onClick()
            }
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.46f))
    }
}

/** − value + ; the buttons stop at the ends of [range]. [format] shows the value (e.g. "25 min"). */
@Composable
fun Stepper(
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    format: (Int) -> String = { it.toString() },
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        CircleIconButton(
            Icons.Outlined.Remove, stringResource(R.string.cd_decrease), { onChange((value - 1).coerceIn(range)) },
            size = 34.dp, enabled = value > range.first,
        )
        Text(
            format(value),
            style = Type.FiguresStrong,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 72.dp),
        )
        CircleIconButton(
            Icons.Outlined.Add, stringResource(R.string.cd_increase), { onChange((value + 1).coerceIn(range)) },
            size = 34.dp, enabled = value < range.last,
        )
    }
}
