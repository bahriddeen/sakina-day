package uz.sakina.ui.components

import uz.sakina.ui.icons.Cupertino
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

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
        { Icon(Cupertino.ChevronForward, null, tint = Tokens.Label, modifier = Modifier.size(20.dp)) }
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

/**
 * A setting with a list of choices: [leadingIcon], [title] and an optional one-line [supporting] note on the left,
 * the current [value] and a [trailingIcon] on the right. The whole row is one button; long values wrap, never cut off.
 */
@Composable
fun SettingsValueRow(
    title: String,
    value: String,
    onClick: () -> Unit,
    leadingIcon: ImageVector? = null,
    supporting: String? = null,
    /** › for a row that opens a screen, ⌄ for one that opens a list of choices ([ChoiceRow]). */
    trailingIcon: ImageVector = Cupertino.ChevronForward,
) {
    val colors = MaterialTheme.colorScheme
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface)) },
        supportingContent = supporting?.let {
            { Text(it, style = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurfaceVariant, fontSize = 13.sp)) }
        },
        // ListItem puts 16dp after the icon, SettingsRow 14dp: a 20dp slot keeps the titles of both kinds of row in line.
        leadingContent = leadingIcon?.let {
            { Icon(it, null, tint = colors.onSurface, modifier = Modifier.width(20.dp).wrapContentWidth(Alignment.Start, unbounded = true).size(22.dp)) }
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    value,
                    style = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurfaceVariant, fontSize = 15.sp),
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(max = 150.dp),
                )
                Spacer(Modifier.width(6.dp))
                Icon(trailingIcon, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(if (trailingIcon == Cupertino.ChevronForward) 20.dp else 16.dp))
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button, onClick = onClick),
    )
}

/**
 * A [SettingsValueRow] that opens a [ChoiceSheet] of [options] and saves the pick with [onSelect] when Done is tapped.
 * [display] is the short form for the row (the sheet keeps each option's full title); [sheetSubtitle] and
 * [preview] go to the sheet.
 */
@Composable
fun <T> ChoiceRow(
    title: String,
    selected: T,
    options: List<Option<T>>,
    onSelect: (T) -> Unit,
    leadingIcon: ImageVector? = null,
    supporting: String? = null,
    display: ((T) -> String)? = null,
    sheetSubtitle: String? = supporting,
    preview: (@Composable (T) -> Unit)? = null,
) {
    var open by remember { mutableStateOf(false) }
    SettingsValueRow(
        title = title,
        value = display?.invoke(selected) ?: options.firstOrNull { it.value == selected }?.title.orEmpty(),
        onClick = { open = true },
        leadingIcon = leadingIcon,
        supporting = supporting,
        trailingIcon = Cupertino.ChevronDown,
    )
    if (open) {
        ChoiceSheet(
            title = title,
            subtitle = sheetSubtitle,
            options = options,
            selected = selected,
            onConfirm = { if (it != selected) onSelect(it) },
            onDismiss = { open = false },
            preview = preview,
        )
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
