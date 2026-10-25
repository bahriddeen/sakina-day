package uz.sakina.ui.icons

import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.sakina.R
import uz.sakina.planner.Category
import uz.sakina.ui.components.Pill
import uz.sakina.ui.components.SectionLabel
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

/** A habit's or book's icon on a soft tile of its colour (ink when no colour was picked). */
@Composable
fun IconTile(
    iconKey: String?,
    colorKey: String?,
    category: Category?,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    shape: Shape = RoundedCornerShape(size * 0.3f),
) {
    val color = HabitPalette.color(colorKey)
    Box(
        modifier.size(size).clip(shape).background(if (colorKey == null) Tokens.Inset else color.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        // Icons only: an emoji picked before shows its nearest icon.
        val icon = IconCatalog.icon(IconCatalog.iconKey(iconKey)) ?: IconCatalog.default(category)
        Icon(icon, null, tint = if (colorKey == null) Tokens.Ink else color, modifier = Modifier.size(size * 0.55f))
    }
}

/** Grid of palette colours; the selected one gets a ring and a tick. */
@Composable
/** [noneKey] is the colour shown as picked when [selected] is null (null: none); [keys] are the colours offered. */
fun ColorGrid(
    selected: String?,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    noneKey: String? = "ink",
    keys: List<String> = HabitPalette.colors.map { it.first },
) {
    val rows = keys.chunked(7)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (row in rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (key in row) {
                    val color = HabitPalette.color(key)
                    val on = key == (selected ?: noneKey)
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(10.dp))
                            .then(if (on) Modifier.border(2.dp, color, RoundedCornerShape(10.dp)).padding(3.dp) else Modifier)
                            .clip(RoundedCornerShape(8.dp)).background(color)
                            .clickable(role = Role.RadioButton) { onPick(key) }
                            .semantics { contentDescription = key; this.selected = on },
                        contentAlignment = Alignment.Center,
                    ) { if (on) Icon(Cupertino.Checkmark, null, tint = if (key == "ink") Tokens.Card else Color.White, modifier = Modifier.size(18.dp)) }
                }
                repeat(7 - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

/** Swallows what a list didn't use, so a sheet around it doesn't move when the list hits its top or bottom. */
private object KeepScrollInside : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available
    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
}

/**
 * Icons to search or browse; returns the picked key ("material:…"). With [withEmoji] (Notes' folders) there are
 * Icon / Emoji tabs too, and an emoji's key is "emoji:…". Without them, an emoji picked before shows as its icon.
 */
@Composable
fun IconPicker(selected: String?, colorKey: String?, onPick: (String) -> Unit, modifier: Modifier = Modifier, withEmoji: Boolean = false) {
    var emojiTab by remember { mutableStateOf(withEmoji && selected?.startsWith("emoji:") == true) }
    val picked = if (withEmoji) selected else IconCatalog.iconKey(selected)
    var query by remember { mutableStateOf("") }
    val tint = if (colorKey == null) Tokens.Ink else HabitPalette.color(colorKey)
    Column(modifier.fillMaxSize()) {
        if (withEmoji) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(stringResource(R.string.icon_tab_icons), !emojiTab, { emojiTab = false })
                Pill(stringResource(R.string.icon_tab_emoji), emojiTab, { emojiTab = true })
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = if (withEmoji) 0.dp else 8.dp).clip(RoundedCornerShape(10.dp)).background(Tokens.Inset).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Cupertino.Search, null, tint = Tokens.TextSecondary, modifier = Modifier.size(18.dp))
            Box(Modifier.padding(start = 8.dp).weight(1f)) {
                if (query.isEmpty()) Text(stringResource(R.string.icon_search), style = Type.Body.copy(color = Tokens.TextSecondary))
                BasicTextField(query, { query = it }, singleLine = true, textStyle = Type.Body, modifier = Modifier.fillMaxWidth())
            }
        }
        val cell = 52.dp
        val grid = rememberLazyGridState()
        val focusManager = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        // Scrolling the icons puts the keyboard away, so the sheet isn't resizing under the finger.
        LaunchedEffect(grid) {
            snapshotFlow { grid.isScrollInProgress }.collect { scrolling -> if (scrolling) { focusManager.clearFocus(); keyboard?.hide() } }
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(cell),
            state = grid,
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            // At either end of the list, leftover scrolling stops here instead of dragging the sheet around.
            modifier = Modifier.fillMaxSize().nestedScroll(KeepScrollInside),
        ) {
            if (emojiTab) {
                items(IconCatalog.searchEmoji(query), key = { it.first }) { (e, _) ->
                    val key = "emoji:$e"
                    PickCell(picked == key, tint, { onPick(key) }) { Text(e, fontSize = 26.sp) }
                }
            } else {
                val found = IconCatalog.search(query)
                for (group in IconGroup.entries) {
                    val inGroup = found.filter { it.group == group }
                    if (inGroup.isEmpty()) continue
                    if (query.isBlank()) {
                        item(key = "g-$group", span = { GridItemSpan(maxLineSpan) }) {
                            SectionLabel(groupName(group), Modifier.padding(top = 8.dp, bottom = 2.dp))
                        }
                    }
                    items(inGroup, key = { it.key }) { e ->
                        PickCell(picked == e.key, tint, { onPick(e.key) }) { Icon(e.icon, e.key.removePrefix("material:"), tint = tint, modifier = Modifier.size(26.dp)) }
                    }
                }
            }
        }
    }
}

/** A plain grey square; the picked one takes a wash and an outline of the chosen colour. */
@Composable
private fun PickCell(selected: Boolean, tint: Color, onClick: () -> Unit, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.height(52.dp).fillMaxWidth().clip(shape)
            .background(if (selected) tint.copy(alpha = 0.14f) else Tokens.Inset)
            .then(if (selected) Modifier.border(2.dp, tint, shape) else Modifier)
            .clickable(role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun groupName(g: IconGroup): String = stringResource(
    when (g) {
        IconGroup.FAITH -> R.string.icon_group_faith
        IconGroup.HEALTH -> R.string.icon_group_health
        IconGroup.SPORT -> R.string.icon_group_sport
        IconGroup.LEARNING -> R.string.icon_group_learning
        IconGroup.WORK -> R.string.icon_group_work
        IconGroup.HOME -> R.string.icon_group_home
        IconGroup.MONEY -> R.string.icon_group_money
        IconGroup.PEOPLE -> R.string.icon_group_people
        IconGroup.NATURE -> R.string.icon_group_nature
        IconGroup.QUIT -> R.string.icon_group_quit
    },
)

