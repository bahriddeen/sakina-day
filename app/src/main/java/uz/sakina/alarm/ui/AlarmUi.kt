package uz.sakina.alarm.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import uz.sakina.R
import uz.sakina.ui.icons.Cupertino

/** Back on the left (or [left]), the title in the middle, actions on the right. */
@Composable
fun AlarmTopBar(title: String?, left: @Composable RowScope.() -> Unit, right: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, content = left)
        if (title != null) {
            Text(
                title, style = AlarmType.Headline, color = AlarmColors.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                modifier = Modifier.weight(2f).semantics { heading() },
            )
        }
        Row(if (title == null) Modifier else Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End, content = right)
    }
}

@Composable
fun AlarmBarIcon(icon: ImageVector, label: String, tint: Color = AlarmColors.Accent, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(24.dp))
    }
}

/** × and ✓ of the editor: round, the ✓ filled with the accent. */
@Composable
fun AlarmRoundIcon(icon: ImageVector, label: String, filled: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.padding(4.dp).size(44.dp).clip(CircleShape).background(if (filled && enabled) AlarmColors.AccentFill else AlarmColors.Fill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = if (filled && enabled) AlarmColors.OnAccent else AlarmColors.Ink, modifier = Modifier.size(20.dp)) }
}

@Composable
fun AlarmBarText(text: String, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
        Text(text, style = AlarmType.Body, color = AlarmColors.Accent, maxLines = 1)
    }
}

/** A rounded group of rows. */
@Composable
fun AlarmGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(14.dp)).background(AlarmColors.Card), content = content)
}

@Composable
fun AlarmSeparator(start: Int = 16) = HorizontalDivider(Modifier.padding(start = start.dp), color = AlarmColors.Separator, thickness = 0.7.dp)

@Composable
fun AlarmFooter(text: String) {
    Text(text, style = AlarmType.Footnote, color = AlarmColors.Secondary, modifier = Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 6.dp))
}

@Composable
fun AlarmHeader(text: String) {
    Text(
        text, style = AlarmType.Subhead.copy(fontWeight = FontWeight.SemiBold), color = AlarmColors.Secondary,
        modifier = Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 18.dp, bottom = 6.dp).semantics { heading() },
    )
}

/** A row's name, with its value and a chevron when it opens something. */
@Composable
fun AlarmRowItem(label: String, value: String? = null, color: Color = AlarmColors.Ink, supporting: String? = null, onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // The value keeps to the right edge; without one the name has the whole row.
        Column(Modifier.weight(1f, fill = false)) {
            Text(label, style = AlarmType.Body, color = color)
            if (supporting != null) Text(supporting, style = AlarmType.Footnote, color = AlarmColors.Secondary, modifier = Modifier.padding(top = 2.dp))
        }
        Row(if (value.isNullOrEmpty()) Modifier else Modifier.weight(1.2f, fill = false), verticalAlignment = Alignment.CenterVertically) {
            if (!value.isNullOrEmpty()) {
                Text(
                    value, style = AlarmType.Body, color = AlarmColors.Secondary, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f, fill = false).padding(start = 12.dp),
                )
            }
            if (trailing != null) trailing()
            else if (onClick != null && value != null) Icon(Cupertino.ChevronForward, null, tint = AlarmColors.Tertiary, modifier = Modifier.padding(start = 6.dp).size(17.dp))
        }
    }
}

@Composable
fun AlarmSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, supporting: String? = null) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, style = AlarmType.Body, color = AlarmColors.Ink)
            if (supporting != null) Text(supporting, style = AlarmType.Footnote, color = AlarmColors.Secondary, modifier = Modifier.padding(top = 2.dp))
        }
        AlarmSwitch(checked, null)
    }
}

@Composable
fun AlarmSwitch(checked: Boolean, onChange: ((Boolean) -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) = Switch(
    checked, onChange, modifier, enabled = enabled,
    colors = SwitchDefaults.colors(
        checkedTrackColor = AlarmColors.On, checkedThumbColor = Color.White, checkedBorderColor = Color.Transparent,
        uncheckedTrackColor = AlarmColors.Fill, uncheckedThumbColor = if (AlarmColors.Page == Color.Black) AlarmColors.Secondary else Color.White,
        uncheckedBorderColor = AlarmColors.Separator,
        disabledCheckedTrackColor = AlarmColors.On.copy(alpha = 0.4f), disabledCheckedThumbColor = Color.White, disabledCheckedBorderColor = Color.Transparent,
    ),
)

/** − value +, stopping at the ends of [values]. */
@Composable
fun <T> AlarmStepper(label: String, value: T, values: List<T>, format: (T) -> String, supporting: String? = null, onChange: (T) -> Unit) {
    val i = values.indexOf(value).coerceAtLeast(0)
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = AlarmType.Body, color = AlarmColors.Ink, modifier = Modifier.weight(1f).padding(end = 8.dp))
            StepButton(Cupertino.Minus, stringResource(R.string.cd_decrease), i > 0) { onChange(values[i - 1]) }
            Text(format(value), style = AlarmType.Body, color = AlarmColors.Ink, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 2.dp).widthIn(min = 64.dp))
            StepButton(Cupertino.Plus, stringResource(R.string.cd_increase), i < values.lastIndex) { onChange(values[i + 1]) }
        }
        if (supporting != null) Text(supporting, style = AlarmType.Footnote, color = AlarmColors.Secondary, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
    }
}

@Composable
private fun StepButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(AlarmColors.Fill), contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = if (enabled) AlarmColors.Ink else AlarmColors.Tertiary, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
fun AlarmCheckRow(label: String, checked: Boolean, onClick: () -> Unit, trailing: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Checkbox) { onClick() }.heightIn(min = 52.dp).padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = AlarmType.Body, color = AlarmColors.Ink, modifier = Modifier.weight(1f).padding(vertical = 8.dp))
        if (checked) Icon(Cupertino.Checkmark, null, tint = AlarmColors.Accent, modifier = Modifier.padding(horizontal = 8.dp).size(20.dp))
        trailing?.invoke()
    }
}

/** Two or three choices side by side. */
@Composable
fun <T> AlarmSegments(options: List<Pair<T, String>>, selected: T, modifier: Modifier = Modifier, enabled: (T) -> Boolean = { true }, onSelect: (T) -> Unit) {
    // Three words share the width of a phone: past this size they would break in the middle.
    val density = LocalDensity.current
    val capped = Density(density.density, density.fontScale.coerceAtMost(1.3f))
    CompositionLocalProvider(LocalDensity provides capped) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AlarmColors.Fill).padding(3.dp).selectableGroup()) {
        for ((value, label) in options) {
            val on = value == selected
            val bg by animateColorAsState(if (on) AlarmColors.Card else Color.Transparent, label = "segment")
            Box(
                Modifier.weight(1f).heightIn(min = 42.dp).clip(RoundedCornerShape(10.dp)).background(bg)
                    .selectable(on, enabled = enabled(value), role = Role.RadioButton) { onSelect(value) }.padding(horizontal = 6.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, style = AlarmType.Subhead.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal), textAlign = TextAlign.Center,
                    color = if (enabled(value)) AlarmColors.Ink else AlarmColors.Tertiary,
                )
            }
        }
    }
    }
}

/** A wide button at the foot of a page or a card. */
@Composable
fun AlarmWideButton(text: String, modifier: Modifier = Modifier, filled: Boolean = true, color: Color = AlarmColors.AccentFill, onClick: () -> Unit) {
    Box(
        modifier.fillMaxWidth().heightIn(min = 52.dp).clip(CircleShape).background(if (filled) color else AlarmColors.Fill)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = AlarmType.Headline, color = if (filled) AlarmColors.OnAccent else AlarmColors.Ink, textAlign = TextAlign.Center) }
}

@Composable
internal fun Gap(dp: Int) = Spacer(Modifier.heightIn(min = dp.dp))
