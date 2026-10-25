package uz.sakina.ui.components

import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.sakina.R
import uz.sakina.planner.Category
import uz.sakina.ui.icons.Cupertino
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type
import uz.sakina.ui.theme.color

private val CARD_RADIUS = 12.dp
val CardShape = RoundedCornerShape(CARD_RADIUS)

/** Card (white in light themes) with the thin warm border used on every screen. */
@Composable
fun MCard(
    modifier: Modifier = Modifier,
    padding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(Tokens.Card)
            .border(1.dp, Tokens.Border, CardShape)
            .padding(padding),
        content = content,
    )
}

/** Where a piece of a card split across lazy-list items sits ([cardSlice]). */
enum class SlicePos { TOP, MIDDLE, BOTTOM, ALONE }

/**
 * One piece of an [MCard] split into lazy-list items, so a long card builds only the rows on screen. Each piece
 * draws its part of the card: rounded at the card's top and bottom, just the sides in between.
 */
fun Modifier.cardSlice(pos: SlicePos, card: Color, border: Color): Modifier {
    val shape = when (pos) {
        SlicePos.TOP -> RoundedCornerShape(topStart = CARD_RADIUS, topEnd = CARD_RADIUS)
        SlicePos.MIDDLE -> RectangleShape
        SlicePos.BOTTOM -> RoundedCornerShape(bottomStart = CARD_RADIUS, bottomEnd = CARD_RADIUS)
        SlicePos.ALONE -> CardShape
    }
    return fillMaxWidth().clip(shape).background(card).drawWithContent {
        drawContent()
        // The whole card's outline, reaching past this piece's ends and cut to it, so no line shows where pieces meet.
        val stroke = 1.dp.toPx()
        val radius = CARD_RADIUS.toPx()
        val top = if (pos == SlicePos.TOP || pos == SlicePos.ALONE) 0f else -2 * radius
        val bottom = if (pos == SlicePos.BOTTOM || pos == SlicePos.ALONE) size.height else size.height + 2 * radius
        clipRect {
            drawRoundRect(
                border, topLeft = Offset(stroke / 2, top + stroke / 2), size = Size(size.width - stroke, bottom - top - stroke),
                cornerRadius = CornerRadius(radius - stroke / 2), style = Stroke(stroke),
            )
        }
    }
}

/** Top bar on the card colour: title, grey subtitle, optional trailing actions, hairline below. */
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    actionSpacing: Dp = 8.dp,
    /** Makes the title a button with a ⌄ after it (Today's date opens the calendar); [titleClickLabel] says what it opens. */
    onTitleClick: (() -> Unit)? = null,
    titleClickLabel: String? = null,
    /** A pushed screen: ‹ on the left, before the title; actions (edit, settings) stay on the right. */
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier.fillMaxWidth().background(Tokens.Card).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = if (onBack != null) 4.dp else 20.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) { Icon(Cupertino.ChevronBack, stringResource(R.string.cd_back), tint = Tokens.Ink, modifier = Modifier.size(22.dp)) }
            }
            Column(
                Modifier.weight(1f)
                    .then(if (onTitleClick != null) Modifier.clickable(role = Role.Button, onClickLabel = titleClickLabel, onClick = onTitleClick) else Modifier),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // One line: a long title (Uzbek dates) shrinks a little to fit instead of being cut off.
                    val titleStyle = Type.ScreenTitle
                    androidx.compose.foundation.text.BasicText(
                        title, style = titleStyle, maxLines = 1,
                        autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 17.sp, maxFontSize = titleStyle.fontSize),
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (onTitleClick != null) {
                        Icon(Cupertino.ChevronDown, null, tint = Tokens.TextSecondary, modifier = Modifier.padding(start = 6.dp).size(16.dp))
                    }
                }
                if (subtitle != null) Text(subtitle, style = Type.ScreenSubtitle)
            }
            Row(Modifier.padding(start = 8.dp), horizontalArrangement = Arrangement.spacedBy(actionSpacing), verticalAlignment = Alignment.CenterVertically, content = actions)
        }
        HorizontalDivider(color = Tokens.Hairline, thickness = 1.dp)
    }
}

/** Rounded choice chip: filled with the accent when selected, outlined otherwise. */
@Composable
fun Pill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    mono: Boolean = false,
    shape: androidx.compose.ui.graphics.Shape = CircleShape,
    horizontalPadding: Dp = 14.dp,
) {
    val haptics = LocalHapticFeedback.current
    Box(
        modifier
            .clip(shape)
            .background(if (selected) Tokens.Selected else Tokens.Card)
            .border(1.dp, if (selected) Tokens.Selected else Tokens.PillBorder, shape)
            .clickable(role = Role.RadioButton) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onClick()
            }
            .padding(horizontal = horizontalPadding, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        val base = if (mono) Type.MonoStrong.copy(fontSize = 15.sp) else Type.Body.copy(fontSize = 15.sp)
        Text(text, style = base.copy(color = if (selected) Tokens.OnSelected else Tokens.Ink))
    }
}

/** Small uppercase grey label above a group of controls. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = Type.Label, modifier = modifier)
}

@Composable
fun CategoryDot(category: Category, modifier: Modifier = Modifier, size: Dp = 9.dp) {
    Box(modifier.size(size).clip(CircleShape).background(category.color))
}

@Composable
private fun BaseButton(
    text: String,
    onClick: () -> Unit,
    background: Color,
    border: BorderStroke?,
    textStyle: TextStyle,
    modifier: Modifier,
    enabled: Boolean,
    leading: (@Composable () -> Unit)?,
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier
            .height(40.dp)
            .clip(shape)
            .background(background)
            .then(if (border != null) Modifier.border(border, shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        leading?.invoke()
        Text(text, style = textStyle)
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
) = BaseButton(
    text, onClick,
    background = if (enabled) Tokens.Selected else Tokens.Disabled,
    border = null,
    textStyle = Type.Body.copy(color = if (enabled) Tokens.OnSelected else Tokens.Card),
    modifier = modifier, enabled = enabled, leading = leading,
)

@Composable
fun OutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Tokens.Ink,
    leading: (@Composable () -> Unit)? = null,
) = BaseButton(
    text, onClick,
    background = Tokens.Card,
    border = BorderStroke(1.dp, if (color == Tokens.Ink) Tokens.PillBorder else color),
    textStyle = Type.Body.copy(color = if (enabled) color else Tokens.Disabled),
    modifier = modifier, enabled = enabled, leading = leading,
)

@Composable
fun DangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) = BaseButton(
    text, onClick,
    background = Tokens.Danger,
    border = null,
    textStyle = Type.Body.copy(color = Tokens.OnDanger),
    modifier = modifier, enabled = true, leading = leading,
)

/** Small rounded badge, e.g. "NOW" or "new". */
@Composable
fun Badge(text: String, background: Color, textColor: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        style = Type.Label.copy(color = textColor, letterSpacing = 0.5.sp, fontSize = 11.sp),
        modifier = modifier.clip(RoundedCornerShape(4.dp)).background(background).padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/**
 * Padding for scrolling content on screens without the bottom bar: the last item scrolls clear of the
 * system navigation (gesture) bar instead of sitting underneath it.
 */
@Composable
fun screenPadding(all: Dp = 16.dp): PaddingValues {
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return PaddingValues(start = all, top = all, end = all, bottom = all + nav)
}
