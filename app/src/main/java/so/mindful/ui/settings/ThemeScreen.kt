package so.mindful.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.serialization.Serializable
import so.mindful.R
import so.mindful.data.settings.Appearance
import so.mindful.ui.components.MCard
import so.mindful.ui.components.OutlineButton
import so.mindful.ui.components.Pill
import so.mindful.ui.components.PrimaryButton
import so.mindful.ui.components.ProgressRing
import so.mindful.ui.components.ScreenHeader
import so.mindful.ui.components.SectionLabel
import so.mindful.ui.components.SettingsSection
import so.mindful.ui.components.mindfulSwitchColors
import so.mindful.ui.components.screenPadding
import so.mindful.ui.theme.LocalMindfulColors
import so.mindful.ui.theme.MindfulColors
import so.mindful.ui.theme.ThemeCatalog
import so.mindful.ui.theme.ThemeSpec
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

@Serializable data object ThemeRoute

/** Settings › Theme. Picks apply at once, app-wide; they are saved in settings (and so in backups). */
@Composable
fun ThemeScreen(onBack: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val s = ui?.settings ?: return
    ThemeContent(
        themeKey = s.theme,
        appearance = s.appearance,
        onTheme = { key -> vm.launchUpdate { it.copy(theme = key) } },
        onAppearance = { a -> vm.launchUpdate { it.copy(appearance = a) } },
        onBack = onBack,
    )
}

@Composable
fun ThemeContent(
    themeKey: String,
    appearance: Appearance,
    onTheme: (String) -> Unit,
    onAppearance: (Appearance) -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val selected = ThemeCatalog.byKey(themeKey)
    val dark = LocalMindfulColors.current.isDark
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.theme_title), stringResource(R.string.theme_subtitle)) {
            if (onBack != null) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), tint = Tokens.Ink,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(6.dp),
                )
            }
        }
        LazyColumn(contentPadding = screenPadding(), verticalArrangement = Arrangement.spacedBy(22.dp)) {
            item {
                SectionLabel(stringResource(R.string.theme_preview), Modifier.padding(start = 4.dp, bottom = 8.dp))
                ThemePreview()
            }
            item {
                SettingsSection(stringResource(R.string.theme_appearance)) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            Appearance.SYSTEM to R.string.theme_appearance_system,
                            Appearance.LIGHT to R.string.theme_appearance_light,
                            Appearance.DARK to R.string.theme_appearance_dark,
                        ).forEach { (a, label) ->
                            Pill(stringResource(label), appearance == a, { onAppearance(a) }, Modifier.weight(1f))
                        }
                    }
                    Text(
                        stringResource(R.string.theme_appearance_hint),
                        style = Type.Secondary.copy(fontSize = 13.sp),
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 14.dp),
                    )
                }
            }
            item {
                SectionLabel(stringResource(R.string.theme_colors), Modifier.padding(start = 4.dp, bottom = 8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ThemeCatalog.all.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { spec ->
                                ThemeSwatch(spec, ThemeCatalog.colors(spec, dark), spec == selected, { onTheme(spec.key) }, Modifier.weight(1f))
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

/**
 * One theme as a tiny screen in its own colours: page, top bar, a ticked task, a chip and the add button.
 * The selected one gets a ring and a tick in its accent.
 */
@Composable
private fun ThemeSwatch(spec: ThemeSpec, c: MindfulColors, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val name = stringResource(spec.name)
    val outer = RoundedCornerShape(16.dp)
    Column(
        modifier
            .clip(outer)
            .selectable(selected = selected, role = Role.RadioButton) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }
            .semantics { contentDescription = name },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.9f)
                .border(if (selected) 2.dp else 1.dp, if (selected) c.primary else Tokens.Border, outer)
                .padding(if (selected) 4.dp else 3.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(c.background),
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().background(c.surface).padding(horizontal = 8.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.height(5.dp).width(26.dp).clip(CircleShape).background(c.onSurface))
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(13.dp).clip(RoundedCornerShape(3.dp)).background(c.primary), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Add, null, tint = c.onPrimary, modifier = Modifier.size(10.dp))
                    }
                }
                Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SwatchTask(c, done = true, width = 0.7f)
                    SwatchTask(c, done = false, width = 0.5f)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(c.stripDone, c.stripDone, c.stripMid, c.stripDone, c.stripFaint).forEach {
                            Box(Modifier.size(9.dp).clip(RoundedCornerShape(2.dp)).background(it))
                        }
                    }
                }
            }
            if (selected) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(6.dp).size(20.dp).clip(CircleShape).background(c.primary),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.Check, null, tint = c.onPrimary, modifier = Modifier.size(14.dp)) }
            }
        }
        Text(
            name,
            style = Type.Body.copy(fontSize = 14.sp, fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal),
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
        )
    }
}

@Composable
private fun SwatchTask(c: MindfulColors, done: Boolean, width: Float) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(c.surface).padding(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(9.dp).clip(CircleShape)
                .background(if (done) c.checkboxChecked else c.surface)
                .border(1.dp, c.checkboxChecked, CircleShape),
        )
        Box(Modifier.padding(start = 5.dp).height(4.dp).fillMaxWidth(width).clip(CircleShape).background(if (done) c.label else c.onSurfaceVariant))
    }
}

/**
 * A slice of the app drawn with the real components in the active theme, so a pick shows at once what it changes:
 * bar, tasks and ticks, chips, switch, progress, buttons and the tab bar. Decorative: screen readers skip it.
 */
@Composable
private fun ThemePreview() {
    MCard(Modifier.clearAndSetSemantics { }, padding = 0.dp) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.nav_today), style = Type.CardTitle, modifier = Modifier.weight(1f))
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)).background(Tokens.Selected), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Add, null, tint = Tokens.OnSelected, modifier = Modifier.size(20.dp))
            }
        }
        PreviewTask(stringResource(R.string.theme_preview_task_done), stringResource(R.string.theme_preview_after), done = true)
        PreviewTask(stringResource(R.string.theme_preview_task), stringResource(R.string.theme_preview_after), done = false)
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Pill(stringResource(R.string.prayer_fajr), selected = true, onClick = {})
            Pill(stringResource(R.string.prayer_dhuhr), selected = false, onClick = {})
            Spacer(Modifier.weight(1f))
            ProgressRing(0.6f, size = 34.dp, stroke = 4.dp)
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.theme_preview_reminder), style = Type.Body, modifier = Modifier.weight(1f))
            Switch(checked = true, onCheckedChange = null, colors = mindfulSwitchColors())
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton(stringResource(R.string.theme_preview_button), onClick = {}, modifier = Modifier.weight(1f))
            OutlineButton(stringResource(R.string.cancel), onClick = {}, modifier = Modifier.weight(1f))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Tokens.Hairline))
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceAround) {
            listOf(
                Icons.Outlined.CalendarMonth to R.string.nav_today,
                Icons.AutoMirrored.Outlined.ShowChart to R.string.nav_habits,
                Icons.Outlined.BarChart to R.string.nav_stats,
            ).forEachIndexed { i, (icon, label) ->
                val color = if (i == 0) Tokens.NavSelected else Tokens.TextSecondary
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
                    Text(stringResource(label), color = color, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun PreviewTask(title: String, meta: String, done: Boolean) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(24.dp).clip(CircleShape)
                .background(if (done) Tokens.CheckboxChecked else Tokens.Card)
                .border(1.5.dp, Tokens.CheckboxChecked, CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (done) Icon(Icons.Outlined.Check, null, tint = Tokens.OnSelected, modifier = Modifier.size(16.dp)) }
        Column(Modifier.padding(start = 12.dp)) {
            Text(
                title,
                style = Type.TaskTitle.copy(
                    color = if (done) Tokens.TextSecondary else Tokens.Ink,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                ),
            )
            Text(meta, style = Type.Secondary.copy(fontSize = 13.sp))
        }
    }
}
