package uz.sakina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import uz.sakina.R

/** One choice in a [ChoiceSheet]: [supporting] goes under the title, [trailing] (a time, a date) on the right. */
data class Option<T>(val value: T, val title: String, val supporting: String? = null, val trailing: String? = null)

/**
 * A bottom sheet of radio choices. Tapping an option only moves the selection inside the sheet; Done saves it
 * through [onConfirm], Cancel (or a swipe down) leaves the setting as it was. [preview] is drawn under the list
 * and follows the option being considered, e.g. "Today: Fajr 05:06 · Isha 18:46".
 * Colours and type come from MaterialTheme, which [uz.sakina.ui.theme.MindfulTheme] builds from the active theme.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> ChoiceSheet(
    title: String,
    options: List<Option<T>>,
    selected: T,
    onConfirm: (T) -> Unit,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    preview: (@Composable (T) -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    var choice by remember(selected) { mutableStateOf(selected) }
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography

    // Slide the sheet away first, then act: a language change recreates the activity, which shouldn't cut the animation.
    fun close(then: () -> Unit = {}) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { then(); onDismiss() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.surface,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            Text(title, style = type.titleLarge, color = colors.onSurface, modifier = Modifier.semantics { heading() })
            if (subtitle != null) {
                Text(subtitle, style = type.bodyMedium.copy(color = colors.onSurfaceVariant), modifier = Modifier.padding(top = 4.dp))
            }
            Column(
                Modifier.padding(top = 16.dp).weight(1f, fill = false).verticalScroll(rememberScrollState()).selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                options.forEach { option ->
                    ChoiceOption(option, isSelected = option.value == choice) {
                        if (choice != option.value) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        choice = option.value
                    }
                }
            }
            if (preview != null) {
                Box(Modifier.padding(top = 12.dp, start = 12.dp, end = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                    preview(choice)
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Colours set on the labels: the ambient text style is the theme's bodyLarge, which carries Ink,
                // and Material buttons merge their label style over it, so Ink would win over onPrimary.
                TextButton(onClick = { close() }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.cancel), color = colors.primary)
                }
                Button(onClick = { val chosen = choice; close { onConfirm(chosen) } }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.done), color = colors.onPrimary)
                }
            }
        }
    }
}

@Composable
private fun <T> ChoiceOption(option: Option<T>, isSelected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) colors.surfaceVariant else Color.Transparent)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = isSelected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(option.title, style = type.bodyLarge.copy(color = colors.onSurface, fontWeight = FontWeight.SemiBold))
            if (option.supporting != null) {
                Text(option.supporting, style = type.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
            }
        }
        if (option.trailing != null) {
            Spacer(Modifier.width(12.dp))
            Text(option.trailing, style = type.bodyMedium.copy(color = colors.onSurfaceVariant, fontFeatureSettings = "tnum"))
        }
    }
}
