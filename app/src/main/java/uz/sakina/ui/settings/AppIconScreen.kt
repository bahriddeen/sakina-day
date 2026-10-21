package uz.sakina.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.serialization.Serializable
import uz.sakina.R
import uz.sakina.appicon.AppIcon
import uz.sakina.appicon.AppIcons
import uz.sakina.ui.components.ScreenHeader
import uz.sakina.ui.components.SectionLabel
import uz.sakina.ui.components.screenPadding
import uz.sakina.ui.icons.Cupertino
import uz.sakina.ui.theme.ThemeCatalog
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

@Serializable data object AppIconRoute

/** Settings › App icon. Separate from the theme; [uz.sakina.appicon.AppIconSwitcher] puts the pick on the launcher. */
@Composable
fun AppIconScreen(onBack: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val s = ui?.settings ?: return
    AppIconContent(
        iconKey = s.appIcon,
        onIcon = { key -> vm.launchUpdate { it.copy(appIcon = key) } },
        onBack = onBack,
    )
}

@Composable
fun AppIconContent(iconKey: String, onIcon: (String) -> Unit, onBack: (() -> Unit)? = null) {
    val selected = AppIcons.byKey(iconKey)
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.app_icon_title), stringResource(R.string.app_icon_subtitle)) {
            if (onBack != null) {
                Icon(
                    Cupertino.ChevronBack, stringResource(R.string.cd_back), tint = Tokens.Ink,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(6.dp),
                )
            }
        }
        LazyColumn(contentPadding = screenPadding(), verticalArrangement = Arrangement.spacedBy(22.dp)) {
            listOf(R.string.theme_appearance_dark to AppIcons.dark, R.string.theme_appearance_light to AppIcons.light).forEach { (label, icons) ->
                item {
                    SectionLabel(stringResource(label), Modifier.padding(start = 4.dp, bottom = 8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        icons.chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                row.forEach { icon -> IconChoice(icon, icon == selected, { onIcon(icon.key) }, Modifier.weight(1f)) }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    stringResource(R.string.app_icon_hint),
                    style = Type.Secondary.copy(fontSize = 13.sp),
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

/** One icon as the launcher shows it, with its name; the chosen one gets a ring and a tick in the theme's accent. */
@Composable
private fun IconChoice(icon: AppIcon, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val name = stringResource(ThemeCatalog.byKey(icon.theme).name)
    val spoken = if (icon.light) "$name, ${stringResource(R.string.theme_appearance_light)}" else name
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .selectable(selected = selected, role = Role.RadioButton) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }
            .semantics { contentDescription = spoken }
            .padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth(0.8f).aspectRatio(1f)) {
            AppIconImage(
                icon,
                Modifier.fillMaxSize()
                    .border(2.dp, if (selected) Tokens.Selected else Tokens.Page, CircleShape)
                    .padding(5.dp),
            )
            if (selected) {
                Box(
                    Modifier.align(Alignment.BottomEnd).size(22.dp).clip(CircleShape).background(Tokens.Selected)
                        .border(2.dp, Tokens.Page, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Icon(Cupertino.Checkmark, null, tint = Tokens.OnSelected, modifier = Modifier.size(13.dp)) }
            }
        }
        Text(
            name,
            style = Type.Body.copy(fontSize = 14.sp, fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal),
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
        )
    }
}

/** An app icon from its two adaptive layers, cropped by [shape] the way a launcher masks it. Decorative. */
@Composable
fun AppIconImage(icon: AppIcon, modifier: Modifier = Modifier, shape: Shape = CircleShape) {
    BoxWithConstraints(modifier.clip(shape), contentAlignment = Alignment.Center) {
        // An adaptive icon is 108 units with the middle 72 visible.
        val layer = Modifier.requiredSize(maxWidth * 1.5f)
        Image(painterResource(icon.background), null, layer)
        Image(painterResource(icon.foreground), null, layer)
    }
}
