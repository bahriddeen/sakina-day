package so.mindful.notes.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBackIos
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import so.mindful.R
import so.mindful.ui.icons.HabitPalette
import so.mindful.ui.icons.IconCatalog

/** The reference app's look: Apple Notes' grouped grey page, white rounded cards and a yellow accent. */
object NotesColors {
    val Page = Color(0xFFF2F2F7)
    val Card = Color.White
    val Accent = Color(0xFFDD9F00)
    val AccentSoft = Color(0xFFFFF3CC)
    val Ink = Color(0xFF1C1C1E)
    val Secondary = Color(0xFF8A8A8E)
    val Tertiary = Color(0xFFC4C4C9)
    val Separator = Color(0xFFE2E2E7)
    val Fill = Color(0xFFE6E6EB)
    val Danger = Color(0xFFE5483D)
    val Pin = Color(0xFFF2A60D)
    val Move = Color(0xFF8E6CD8)
    val Share = Color(0xFF2F80ED)
    val Recover = Color(0xFF34A853)
    val Highlight = Color(0x80FFD60A)
    val FindHit = Color(0x66FFD60A)
    val FindCurrent = Color(0xFFFFB340)

    /** Soft page colours for Note Options › Background, by palette key. */
    fun page(key: String?): Color = if (key == null) Card else lerp(HabitPalette.of(key), 0.12f)

    private fun lerp(c: Color, a: Float) = Color(
        red = 1f - (1f - c.red) * a, green = 1f - (1f - c.green) * a, blue = 1f - (1f - c.blue) * a,
    )
}

object NotesType {
    val LargeTitle = TextStyle(fontSize = 32.sp, fontWeight = FontWeight.Bold, color = NotesColors.Ink, letterSpacing = 0.sp)
    val Headline = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = NotesColors.Ink)
    val Body = TextStyle(fontSize = 17.sp, color = NotesColors.Ink)
    val Subhead = TextStyle(fontSize = 15.sp, color = NotesColors.Secondary)
    val Footnote = TextStyle(fontSize = 13.sp, color = NotesColors.Secondary)
    val SectionHeader = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = NotesColors.Ink)
    val Accent = TextStyle(fontSize = 17.sp, color = NotesColors.Accent)
}

/** Back chevron with the previous screen's name, and accent-coloured actions on the right. */
@Composable
fun NotesTopBar(
    backLabel: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().statusBarsPadding().height(52.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onBack).padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBackIos, stringResource(R.string.notes_cd_back), tint = NotesColors.Accent, modifier = Modifier.size(20.dp))
            if (backLabel != null) Text(backLabel, style = NotesType.Accent, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 2.dp).widthIn(max = 140.dp))
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            if (title != null) Text(title, style = NotesType.Headline, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp), content = actions)
    }
}

/** An accent icon button in a top or bottom bar. */
@Composable
fun BarIcon(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, tint: Color = NotesColors.Accent) {
    Box(
        modifier.size(44.dp).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription, tint = if (enabled) tint else NotesColors.Tertiary, modifier = Modifier.size(24.dp)) }
}

/** An accent text button ("Done", "Edit"). */
@Composable
fun BarText(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, bold: Boolean = false, enabled: Boolean = true, color: Color = NotesColors.Accent) {
    Text(
        text,
        style = NotesType.Body.copy(color = if (enabled) color else NotesColors.Tertiary, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal),
        modifier = modifier.clip(RoundedCornerShape(10.dp)).clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 10.dp, vertical = 10.dp),
    )
}

@Composable
fun LargeTitle(text: String, modifier: Modifier = Modifier, leading: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (leading != null) { leading(); Spacer(Modifier.width(10.dp)) }
        Text(text, style = NotesType.LargeTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** The grey rounded search field under the large title. */
@Composable
fun NotesSearchField(query: String, onQuery: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(10.dp)).background(NotesColors.Fill).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, null, tint = NotesColors.Secondary, modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f).padding(horizontal = 6.dp)) {
            if (query.isEmpty()) Text(placeholder, style = NotesType.Body.copy(color = NotesColors.Secondary))
            BasicTextField(
                query, onQuery, singleLine = true, textStyle = NotesType.Body, cursorBrush = SolidColor(NotesColors.Accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                Icons.Outlined.Cancel, stringResource(R.string.notes_cancel), tint = NotesColors.Secondary,
                modifier = Modifier.size(20.dp).clip(CircleShape).clickable { onQuery("") },
            )
        }
    }
}

/** White rounded group of rows. */
@Composable
fun GroupCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(12.dp)).background(NotesColors.Card), content = content)
}

@Composable
fun GroupHeader(text: String, modifier: Modifier = Modifier) {
    Text(text, style = NotesType.SectionHeader, modifier = modifier.padding(start = 20.dp, end = 16.dp, top = 18.dp, bottom = 8.dp))
}

@Composable
fun GroupFooter(text: String, modifier: Modifier = Modifier) {
    Text(text, style = NotesType.Footnote, modifier = modifier.padding(start = 32.dp, end = 32.dp, top = 6.dp, bottom = 4.dp))
}

@Composable
fun RowSeparator(start: Dp = 52.dp) = HorizontalDivider(Modifier.padding(start = start), color = NotesColors.Separator, thickness = 0.7.dp)

/** One tappable row: leading icon, title, trailing text and chevron. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NotesRow(
    title: String,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: String? = null,
    chevron: Boolean = true,
    titleColor: Color = NotesColors.Ink,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).combinedClickable(onClick = onClick, onLongClick = onLongClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) { leading() }; Spacer(Modifier.width(12.dp)) }
        Text(title, style = NotesType.Body.copy(color = titleColor), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = NotesType.Body.copy(color = NotesColors.Secondary), modifier = Modifier.padding(start = 8.dp))
        if (chevron) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = NotesColors.Tertiary, modifier = Modifier.padding(start = 4.dp).size(22.dp))
    }
}

/** A folder's icon: its own icon or emoji in its colour, or the yellow folder. */
@Composable
fun FolderGlyph(iconKey: String?, colorKey: String?, size: Dp = 24.dp, fallback: ImageVector = Icons.Outlined.Folder) {
    val emoji = IconCatalog.emojiOf(iconKey)
    val tint = if (colorKey == null) NotesColors.Accent else HabitPalette.of(colorKey)
    if (emoji != null) Text(emoji, fontSize = (size.value * 0.85f).sp)
    else Icon(IconCatalog.icon(iconKey) ?: fallback, null, tint = tint, modifier = Modifier.size(size))
}

/** Bottom bar: a count in the middle, actions on the sides. */
@Composable
fun NotesBottomBar(
    center: String?,
    modifier: Modifier = Modifier,
    start: @Composable RowScope.() -> Unit = {},
    end: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier.fillMaxWidth().background(NotesColors.Page.copy(alpha = 0.97f))) {
        HorizontalDivider(color = NotesColors.Separator, thickness = 0.7.dp)
        Box(Modifier.fillMaxWidth().navigationBarsPadding().height(50.dp).padding(horizontal = 8.dp)) {
            Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically, content = start)
            if (center != null) Text(center, style = NotesType.Footnote.copy(fontSize = 12.sp, color = NotesColors.Ink), modifier = Modifier.align(Alignment.Center))
            Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically, content = end)
        }
    }
}

/** A confirm dialog with an optionally destructive button. */
@Composable
fun NotesConfirm(
    title: String,
    text: String?,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = true,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NotesColors.Card,
        title = { Text(title, style = NotesType.Headline) },
        text = text?.let { { Text(it, style = NotesType.Body.copy(fontSize = 15.sp, color = NotesColors.Ink)) } },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onConfirm() }) {
                Text(confirm, style = NotesType.Body.copy(color = if (destructive) NotesColors.Danger else NotesColors.Accent, fontWeight = FontWeight.SemiBold))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.notes_cancel), style = NotesType.Accent) } },
    )
}

/** One entry of an action sheet. */
data class SheetAction(val label: String, val icon: ImageVector?, val destructive: Boolean = false, val onClick: () -> Unit)

/** The long-press menu: a bottom sheet of actions, like the reference app's context menus. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionSheet(title: String?, actions: List<SheetAction>, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = NotesColors.Page) {
        Column(Modifier.padding(bottom = 24.dp)) {
            if (title != null) {
                Text(title, style = NotesType.Footnote, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 10.dp))
            }
            GroupCard {
                actions.forEachIndexed { i, a ->
                    if (i > 0) RowSeparator(16.dp)
                    Row(
                        Modifier.fillMaxWidth().clickable { onDismiss(); a.onClick() }.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val color = if (a.destructive) NotesColors.Danger else NotesColors.Ink
                        Text(a.label, style = NotesType.Body.copy(color = color), modifier = Modifier.weight(1f))
                        if (a.icon != null) Icon(a.icon, null, tint = color, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
}
