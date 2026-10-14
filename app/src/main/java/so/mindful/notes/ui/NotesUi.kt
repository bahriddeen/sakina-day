package so.mindful.notes.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.ui.draw.shadow
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Check
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.border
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import so.mindful.R
import so.mindful.ui.icons.HabitPalette
import so.mindful.ui.icons.IconCatalog
import so.mindful.ui.theme.LocalMindfulColors
import so.mindful.ui.theme.MindfulColors
import so.mindful.ui.theme.ThemeCatalog

/**
 * The reference app's look: Apple Notes' grouped grey page, rounded cards and a yellow accent, in light and dark.
 * The yellow stays with the Ink theme; any colour theme lends Notes its accent instead.
 */
@Immutable
data class NotesPalette(
    val page: Color,
    val card: Color,
    val accent: Color,
    /** Text and icons on [accent] fills (ticked boxes, the play button, selected toggles). */
    val onAccent: Color,
    val accentSoft: Color,
    val ink: Color,
    val secondary: Color,
    val tertiary: Color,
    val separator: Color,
    val fill: Color,
    val danger: Color,
    val pin: Color,
    val move: Color,
    val share: Color,
    val recover: Color,
    val highlight: Color,
    val findHit: Color,
    val findCurrent: Color,
    val isDark: Boolean,
)

private val NotesLight = NotesPalette(
    page = Color(0xFFF2F2F7), card = Color.White,
    accent = Color(0xFFDD9F00), onAccent = Color.White, accentSoft = Color(0xFFFFF3CC),
    ink = Color(0xFF1C1C1E), secondary = Color(0xFF8A8A8E), tertiary = Color(0xFFC4C4C9),
    separator = Color(0xFFE2E2E7), fill = Color(0xFFE6E6EB), danger = Color(0xFFE5483D),
    pin = Color(0xFFF2A60D), move = Color(0xFF8E6CD8), share = Color(0xFF2F80ED), recover = Color(0xFF34A853),
    highlight = Color(0x80FFD60A), findHit = Color(0x66FFD60A), findCurrent = Color(0xFFFFB340),
    isDark = false,
)

/** Apple Notes' dark grouped style: black page, raised grey cards, a warmer yellow. */
private val NotesDark = NotesPalette(
    page = Color(0xFF000000), card = Color(0xFF1C1C1E),
    accent = Color(0xFFE8B21A), onAccent = Color(0xFF1C1500), accentSoft = Color(0xFF3A3117),
    ink = Color(0xFFF2F2F7), secondary = Color(0xFF98989F), tertiary = Color(0xFF5A5A5F),
    separator = Color(0xFF38383A), fill = Color(0xFF2C2C2E), danger = Color(0xFFFF6259),
    pin = Color(0xFFF5B83D), move = Color(0xFF9C7FE0), share = Color(0xFF3D8BF0), recover = Color(0xFF34A853),
    highlight = Color(0x66FFD60A), findHit = Color(0x55FFD60A), findCurrent = Color(0xFFC98A1F),
    isDark = true,
)

/** Notes' colours for the app theme: its own neutrals, and the theme's accent unless the theme is Ink. */
fun notesPalette(app: MindfulColors): NotesPalette {
    val base = if (app.isDark) NotesDark else NotesLight
    if (app.themeKey == ThemeCatalog.Ink.key) return base
    return base.copy(accent = app.secondary, onAccent = app.onPrimary, accentSoft = app.primaryContainer)
}

/** Every theme × appearance, built once (18 entries), so reading a colour doesn't allocate. */
private val NotesPalettes: Map<Pair<String, Boolean>, NotesPalette> =
    ThemeCatalog.all.flatMap { spec -> listOf(false, true).map { dark -> (spec.key to dark) to notesPalette(ThemeCatalog.colors(spec, dark)) } }.toMap()

/** Reads [LocalMindfulColors], so Notes recolours with the rest of the app. Inside a Canvas or remember, read into a local first. */
object NotesColors {
    /** The whole palette, for code that runs outside composition (text transformations, Canvas). */
    val palette: NotesPalette
        @Composable @ReadOnlyComposable get() = LocalMindfulColors.current.let { NotesPalettes[it.themeKey to it.isDark] ?: notesPalette(it) }

    private val p: NotesPalette @Composable @ReadOnlyComposable get() = palette

    val Page: Color @Composable @ReadOnlyComposable get() = p.page
    val Card: Color @Composable @ReadOnlyComposable get() = p.card
    val Accent: Color @Composable @ReadOnlyComposable get() = p.accent
    val OnAccent: Color @Composable @ReadOnlyComposable get() = p.onAccent
    val AccentSoft: Color @Composable @ReadOnlyComposable get() = p.accentSoft
    val Ink: Color @Composable @ReadOnlyComposable get() = p.ink
    val Secondary: Color @Composable @ReadOnlyComposable get() = p.secondary
    val Tertiary: Color @Composable @ReadOnlyComposable get() = p.tertiary
    val Separator: Color @Composable @ReadOnlyComposable get() = p.separator
    val Fill: Color @Composable @ReadOnlyComposable get() = p.fill
    val Danger: Color @Composable @ReadOnlyComposable get() = p.danger
    val Pin: Color @Composable @ReadOnlyComposable get() = p.pin
    val Move: Color @Composable @ReadOnlyComposable get() = p.move
    val Share: Color @Composable @ReadOnlyComposable get() = p.share
    val Recover: Color @Composable @ReadOnlyComposable get() = p.recover
    val Highlight: Color @Composable @ReadOnlyComposable get() = p.highlight
    val FindHit: Color @Composable @ReadOnlyComposable get() = p.findHit
    val FindCurrent: Color @Composable @ReadOnlyComposable get() = p.findCurrent

    /** A folder or text colour by palette key: "ink" follows the text colour, so it stays visible on dark pages. */
    @Composable @ReadOnlyComposable
    fun of(key: String): Color = if (key == "ink") Ink else HabitPalette.of(key)

    /** Soft page colours for Note Options › Background, by palette key: a tint over the card colour. */
    @Composable @ReadOnlyComposable
    fun page(key: String?): Color = if (key == null) Card else mix(Card, HabitPalette.of(key), if (p.isDark) 0.22f else 0.12f)

    private fun mix(base: Color, c: Color, a: Float) = Color(
        red = base.red + (c.red - base.red) * a, green = base.green + (c.green - base.green) * a, blue = base.blue + (c.blue - base.blue) * a,
    )
}

/**
 * The reference app's typeface: Pretendard Std (SIL Open Font License, docs/licenses/Pretendard-OFL.txt), a
 * variable font, so each weight is one setting of the same file.
 */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val NotesFont: FontFamily = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { w ->
        Font(R.font.pretendard_std_variable, w, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))
    },
)

object NotesType {
    private fun t(size: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(fontFamily = NotesFont, fontSize = size.sp, fontWeight = weight, letterSpacing = 0.sp)
    private val largeTitle = t(32, FontWeight.Bold)
    private val headline = t(17, FontWeight.SemiBold)
    private val body = t(17)
    private val subhead = t(15)
    private val footnote = t(13)
    private val section = t(20, FontWeight.Bold)

    val LargeTitle: TextStyle @Composable @ReadOnlyComposable get() = largeTitle.copy(color = NotesColors.Ink)
    val Headline: TextStyle @Composable @ReadOnlyComposable get() = headline.copy(color = NotesColors.Ink)
    val Body: TextStyle @Composable @ReadOnlyComposable get() = body.copy(color = NotesColors.Ink)
    val Subhead: TextStyle @Composable @ReadOnlyComposable get() = subhead.copy(color = NotesColors.Secondary)
    val Footnote: TextStyle @Composable @ReadOnlyComposable get() = footnote.copy(color = NotesColors.Secondary)
    val SectionHeader: TextStyle @Composable @ReadOnlyComposable get() = section.copy(color = NotesColors.Ink)
    val Accent: TextStyle @Composable @ReadOnlyComposable get() = body.copy(color = NotesColors.Accent)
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
    val tint = if (colorKey == null) NotesColors.Accent else NotesColors.of(colorKey)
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

/** An accent icon in an outlined circle, like the reference app's undo, redo and ••• buttons. */
@Composable
fun CircleBarIcon(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val tint = if (enabled) NotesColors.Accent else NotesColors.Tertiary
    Box(
        modifier.size(40.dp).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(27.dp).border(1.6.dp, tint, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(17.dp))
        }
    }
}

/** A square action at the top of a menu (icon over a short label). */
data class MenuTile(val label: String, val icon: ImageVector, val danger: Boolean = false, val onClick: () -> Unit)

/**
 * One menu line: label (and a grey [subtitle]), icon on the right. With [children] it opens in place, like the
 * reference app's "Note Options ›" and "Math Results ›".
 */
data class MenuItem(
    val label: String,
    val icon: ImageVector? = null,
    val subtitle: String? = null,
    val danger: Boolean = false,
    val enabled: Boolean = true,
    val checked: Boolean = false,
    val children: List<MenuItem>? = null,
    val onClick: () -> Unit = {},
)

/**
 * The reference app's pop-up menu: an optional row of [tiles], then [groups] of lines with a thick gap between
 * groups. Shown under its anchor at the top right.
 */
@Composable
fun IosMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    groups: List<List<MenuItem>>,
    tiles: List<MenuTile> = emptyList(),
    above: Boolean = false,
) {
    if (!expanded) return
    var open by remember { mutableStateOf<String?>(null) }
    val p = NotesColors.palette
    val menuBg = if (p.isDark) Color(0xFF1F1F21) else Color.White
    val gap = if (p.isDark) Color(0xFF111112) else Color(0xFFE9E9EE)
    val gapPx = with(androidx.compose.ui.platform.LocalDensity.current) { 6.dp.roundToPx() }
    androidx.compose.ui.window.Popup(
        popupPositionProvider = remember(above, gapPx) { MenuPosition(above, gapPx) },
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.PopupProperties(focusable = true),
    ) {
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = 4.dp).width(290.dp)
                .shadow(18.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(menuBg)
                .verticalScroll(rememberScrollState()),
        ) {
            if (tiles.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    tiles.forEachIndexed { i, t ->
                        if (i > 0) Box(Modifier.width(0.7.dp).fillMaxHeight().background(NotesColors.Separator))
                        val c = if (t.danger) NotesColors.Danger else NotesColors.Ink
                        Column(
                            Modifier.weight(1f).clickable { onDismiss(); t.onClick() }.padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(t.icon, null, tint = c, modifier = Modifier.size(22.dp))
                            Text(t.label, style = NotesType.Footnote.copy(color = c, fontSize = 14.sp), maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(8.dp).background(gap))
            }
            groups.forEachIndexed { gi, group ->
                if (gi > 0) Box(Modifier.fillMaxWidth().height(8.dp).background(gap))
                group.forEachIndexed { i, item ->
                    if (i > 0) HorizontalDivider(color = NotesColors.Separator, thickness = 0.7.dp)
                    val isOpen = open == item.label
                    MenuLine(item, isOpen, nested = false) {
                        if (item.children != null) open = if (isOpen) null else item.label
                        else { onDismiss(); item.onClick() }
                    }
                    if (isOpen) item.children?.forEach { child ->
                        HorizontalDivider(color = NotesColors.Separator, thickness = 0.7.dp)
                        MenuLine(child, false, nested = true) { onDismiss(); child.onClick() }
                    }
                }
            }
        }
    }
}

/** Under the anchor (or above it), lined up with its right edge and kept on screen. */
private class MenuPosition(private val above: Boolean, private val gap: Int) : androidx.compose.ui.window.PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: androidx.compose.ui.unit.IntRect,
        windowSize: androidx.compose.ui.unit.IntSize,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        popupContentSize: androidx.compose.ui.unit.IntSize,
    ): androidx.compose.ui.unit.IntOffset {
        val x = if (above) anchorBounds.center.x - popupContentSize.width / 2 else anchorBounds.right - popupContentSize.width
        val y = if (above) anchorBounds.top - popupContentSize.height - gap else anchorBounds.bottom + gap
        return androidx.compose.ui.unit.IntOffset(
            x.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
            y.coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0)),
        )
    }
}

@Composable
private fun MenuLine(item: MenuItem, isOpen: Boolean, nested: Boolean, onClick: () -> Unit) {
    val color = when { !item.enabled -> NotesColors.Tertiary; item.danger -> NotesColors.Danger; else -> NotesColors.Ink }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(enabled = item.enabled, onClick = onClick)
            .padding(start = if (nested) 44.dp else 14.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(if (nested) 0.dp else 16.dp)) {
            if (item.children != null) {
                Icon(
                    if (isOpen) Icons.Outlined.KeyboardArrowDown else Icons.AutoMirrored.Outlined.KeyboardArrowRight, null,
                    tint = color, modifier = Modifier.size(18.dp),
                )
            }
        }
        Column(Modifier.weight(1f).padding(start = if (nested) 0.dp else 8.dp)) {
            Text(item.label, style = NotesType.Body.copy(color = color))
            if (item.subtitle != null) Text(item.subtitle, style = NotesType.Footnote.copy(fontSize = 14.sp))
        }
        when {
            item.checked -> Icon(Icons.Outlined.Check, null, tint = NotesColors.Accent, modifier = Modifier.size(20.dp))
            item.icon != null -> Icon(item.icon, null, tint = color, modifier = Modifier.size(22.dp))
        }
    }
}

/** The reference app's icon in miniature: a yellow tab over a lined white page. */
@Composable
fun NotesAppIcon(modifier: Modifier = Modifier, size: Dp = 52.dp) {
    Column(modifier.size(size).shadow(2.dp, RoundedCornerShape(size * 0.23f)).clip(RoundedCornerShape(size * 0.23f)).background(Color.White)) {
        Box(Modifier.fillMaxWidth().height(size * 0.3f).background(Color(0xFFFFCC1A)))
        repeat(3) {
            Box(Modifier.padding(start = size * 0.14f, end = size * 0.14f, top = size * 0.12f).fillMaxWidth().height(size * 0.035f).background(Color(0xFFE9E5DE)))
        }
    }
}

/** The reference app's "new note" icon: a square with a pencil (outline, tinted like any icon). */
val ComposeIcon: ImageVector by lazy {
    ImageVector.Builder("Compose", 24.dp, 24.dp, 24f, 24f).apply {
        val stroke = androidx.compose.ui.graphics.SolidColor(Color.Black)
        addPath(
            androidx.compose.ui.graphics.vector.PathParser().parsePathString("M19,13v5.5a2.5,2.5 0 0 1 -2.5,2.5h-11A2.5,2.5 0 0 1 3,18.5v-11A2.5,2.5 0 0 1 5.5,5H11").toNodes(),
            stroke = stroke, strokeLineWidth = 1.8f, strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round,
            strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round,
        )
        addPath(
            androidx.compose.ui.graphics.vector.PathParser().parsePathString("M18.4,3.6a1.9,1.9 0 0 1 2.7,2.7L13,14.4l-3.6,0.9 0.9,-3.6z").toNodes(),
            stroke = stroke, strokeLineWidth = 1.8f, strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round,
            strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round,
        )
    }.build()
}
