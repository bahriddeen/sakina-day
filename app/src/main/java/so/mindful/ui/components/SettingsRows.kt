package so.mindful.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

/** A titled group of rows on one card, like a system settings screen. */
@Composable
fun SettingsSection(title: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        if (title != null) SectionLabel(title, Modifier.padding(start = 4.dp, bottom = 8.dp))
        val shape = RoundedCornerShape(12.dp)
        Column(
            Modifier.fillMaxWidth().clip(shape).background(Tokens.Card).border(1.dp, Tokens.Border, shape),
            content = content,
        )
    }
}

@Composable
fun RowDivider() = HorizontalDivider(Modifier.padding(start = 16.dp), color = Tokens.Border)

/**
 * One settings row: optional icon, label (+ supporting text) on the left, current value and a trailing
 * affordance on the right. Pass [onClick] to make it tappable.
 */
@Composable
fun SettingsRow(
    label: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    supporting: String? = null,
    icon: ImageVector? = null,
    labelColor: Color = Tokens.Ink,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = if (onClick != null) {
        { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = Tokens.Label, modifier = Modifier.size(20.dp)) }
    } else null,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = labelColor, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(label, style = Type.Body.copy(color = labelColor))
            if (supporting != null) Text(supporting, style = Type.Secondary.copy(fontSize = 13.sp))
        }
        if (value != null) {
            Text(
                value,
                style = Type.Body.copy(color = Tokens.TextSecondary, fontSize = 15.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier.padding(start = 12.dp).widthIn(max = 140.dp),
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(6.dp))
            trailing()
        }
    }
}

/** A row whose value opens a dropdown of [options]; the selected one is ticked. */
@Composable
fun <T> DropdownRow(
    label: String,
    selected: T,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
    supporting: String? = null,
    icon: ImageVector? = null,
    /** Short form shown on the row (the menu keeps the full option text). */
    display: ((T) -> String)? = null,
) {
    var open by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    Box {
        SettingsRow(
            label = label,
            value = display?.invoke(selected) ?: options.firstOrNull { it.first == selected }?.second,
            supporting = supporting,
            icon = icon,
            onClick = { open = true },
            trailing = { Icon(Icons.Outlined.UnfoldMore, null, tint = Tokens.Label, modifier = Modifier.size(18.dp)) },
        )
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            shape = RoundedCornerShape(12.dp),
            containerColor = Tokens.Card,
            modifier = Modifier.align(Alignment.TopEnd),
        ) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text, style = Type.Body) },
                    trailingIcon = {
                        if (value == selected) Icon(Icons.Outlined.Check, null, tint = Tokens.Ink, modifier = Modifier.size(18.dp))
                    },
                    onClick = {
                        open = false
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSelect(value)
                    },
                )
            }
        }
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, supporting: String? = null, icon: ImageVector? = null) {
    SettingsRow(
        label = label,
        supporting = supporting,
        icon = icon,
        onClick = { onChange(!checked) },
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = onChange,
                colors = mindfulSwitchColors(),
            )
        },
    )
}

/** The accent when on; neutral grey when off (Material's default off state is lilac, which clashes with the palette). */
@Composable
fun mindfulSwitchColors() = SwitchDefaults.colors(
    checkedTrackColor = Tokens.Selected,
    checkedThumbColor = Tokens.OnSelected,
    uncheckedTrackColor = Tokens.Inset,
    uncheckedThumbColor = Tokens.Label,
    uncheckedBorderColor = Tokens.PillBorder,
)
