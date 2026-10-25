package uz.sakina.ui.entry

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import uz.sakina.R
import uz.sakina.planner.Category
import uz.sakina.ui.icons.Cupertino
import uz.sakina.ui.icons.HabitPalette
import uz.sakina.ui.icons.IconPicker
import uz.sakina.ui.icons.IconTile
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

/**
 * A habit's icon and colour in a bottom sheet: the colours as circles, then the icons to search or browse by group.
 * Picks stay in the sheet until Done; Cancel or a swipe down leaves the habit as it was.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IconColourSheet(
    title: String,
    iconKey: String?,
    colorKey: String?,
    category: Category?,
    onDone: (iconKey: String?, colorKey: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var icon by remember { mutableStateOf(iconKey) }
    var colour by remember { mutableStateOf(colorKey) }
    fun close(then: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { then() }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = Tokens.Card) {
        IconColourContent(title, icon, colour, category, onIcon = { icon = it }, onColour = { colour = it }, onCancel = { close(onDismiss) }, onDone = { close { onDone(icon, colour) } })
    }
}

@Composable
fun IconColourContent(
    title: String,
    iconKey: String?,
    colorKey: String?,
    category: Category?,
    onIcon: (String) -> Unit,
    onColour: (String?) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().fillMaxHeight(0.92f)) {
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTile(iconKey, colorKey, category, size = 52.dp)
            Column(Modifier.padding(start = 14.dp)) {
                Text(stringResource(R.string.entry_icon_colour), style = Type.CardTitle.copy(fontWeight = FontWeight.SemiBold))
                if (title.isNotBlank()) Text(title, style = Type.Secondary, maxLines = 1)
            }
        }
        Text(
            stringResource(R.string.habit_color),
            style = Type.Secondary.copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 10.dp),
        )
        ColourDots(colorKey, onColour, Modifier.padding(horizontal = 20.dp))
        IconPicker(iconKey, colorKey, onIcon, Modifier.padding(top = 10.dp).weight(1f))
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
            Box(
                Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onCancel).padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.cancel), style = Type.Body.copy(fontWeight = FontWeight.SemiBold)) }
            Box(
                Modifier.heightIn(min = 48.dp).clip(CircleShape).background(Tokens.Selected).clickable(role = Role.Button, onClick = onDone).padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.done), style = Type.Body.copy(fontWeight = FontWeight.SemiBold, color = Tokens.OnSelected)) }
        }
    }
}

/** The palette as circles, seven a row; the picked one gets a ring and a tick. "Ink" (no colour) is the first. */
@Composable
private fun ColourDots(selected: String?, onPick: (String?) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val keys = HabitPalette.offered(selected)
        val perRow = if (keys.size > 12) 7 else 6
        for (row in keys.chunked(perRow)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (key in row) {
                    val c = HabitPalette.color(key)
                    val on = key == (selected ?: "ink")
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(CircleShape)
                            .then(if (on) Modifier.border(2.dp, c, CircleShape).padding(4.dp).clip(CircleShape) else Modifier)
                            .background(c)
                            .clickable(role = Role.RadioButton) { onPick(key.takeIf { it != "ink" }) }
                            .semantics { contentDescription = key },
                        contentAlignment = Alignment.Center,
                        // White reads on every colour but "ink", which turns light in dark themes.
                    ) { if (on) Icon(Cupertino.Checkmark, null, tint = if (key == "ink") Tokens.Page else Color.White, modifier = Modifier.size(16.dp)) }
                }
                repeat(perRow - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}
