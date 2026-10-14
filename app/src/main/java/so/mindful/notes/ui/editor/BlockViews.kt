package so.mindful.notes.ui.editor

import kotlin.math.roundToInt
import so.mindful.ui.icons.Cupertino
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import so.mindful.R
import so.mindful.notes.doc.Block
import so.mindful.notes.doc.BlockType
import so.mindful.notes.doc.Span
import so.mindful.notes.doc.SpanKind
import so.mindful.notes.ui.NoteImage
import so.mindful.notes.ui.NotesColors
import so.mindful.notes.ui.NotesPalette
import so.mindful.ui.icons.HabitPalette

/** How a line's text looks: headings larger and bold, code monospaced; Font & Size scales everything. */
@Composable @ReadOnlyComposable
fun blockTextStyle(type: BlockType, scale: Float, serif: Boolean, checked: Boolean = false): TextStyle {
    val family = if (serif) FontFamily.Serif else FontFamily.Default
    val ink = if (checked) NotesColors.Secondary else NotesColors.Ink
    fun s(size: Float, line: Float, weight: FontWeight = FontWeight.Normal, f: FontFamily = family) =
        TextStyle(fontSize = (size * scale).sp, lineHeight = (line * scale).sp, fontWeight = weight, fontFamily = f, color = ink)
    return when (type) {
        BlockType.TITLE -> s(28f, 35f, FontWeight.Bold)
        BlockType.HEADING -> s(22f, 29f, FontWeight.Bold)
        BlockType.SUBHEADING -> s(19f, 26f, FontWeight.SemiBold)
        BlockType.MONO -> s(15f, 22f, f = FontFamily.Monospace)
        else -> s(17f, 25f)
    }
}

private val urlRe = Regex("""https?://[^\s]+|www\.[^\s]+""")

/**
 * Draws a line's inline styles, links, Find hits and an offered math answer (grey, after the caret). The text it
 * gets starts with [SENTINEL], which is why span offsets move by one.
 */
/** A highlight behind text in [colorKey]: that colour, see-through, like the reference app; plain or ink text gets the yellow marker. */
fun highlightColor(colors: NotesPalette, colorKey: String?): Color =
    if (colorKey == null || colorKey == "ink") colors.highlight
    else HabitPalette.of(colorKey).copy(alpha = if (colors.isDark) 0.32f else 0.24f)

class BlockTransformation(
    private val spans: List<Span>,
    private val hits: List<IntRange>,
    private val current: IntRange?,
    private val ghost: String?,
    private val colors: NotesPalette,
) : VisualTransformation {
    /** A text colour from the palette; "ink" follows the page's text colour, the rest are lifted a little on dark pages. */
    private fun textColor(key: String?): Color = when {
        key == null || key == "ink" -> colors.ink
        colors.isDark -> lerp(HabitPalette.of(key), Color.White, 0.3f)
        else -> HabitPalette.of(key)
    }

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val off = if (raw.startsWith(SENTINEL)) 1 else 0
        val len = raw.length
        val b = AnnotatedString.Builder(raw)
        fun add(style: SpanStyle, start: Int, end: Int) {
            val a = (start + off).coerceIn(0, len)
            val z = (end + off).coerceIn(0, len)
            if (z > a) b.addStyle(style, a, z)
        }
        val link = SpanStyle(color = colors.accent, textDecoration = TextDecoration.Underline)
        for (s in spans) {
            when (s.kind) {
                SpanKind.BOLD -> add(SpanStyle(fontWeight = FontWeight.Bold), s.start, s.end)
                SpanKind.ITALIC -> add(SpanStyle(fontStyle = FontStyle.Italic), s.start, s.end)
                SpanKind.UNDERLINE -> add(SpanStyle(textDecoration = TextDecoration.Underline), s.start, s.end)
                SpanKind.STRIKE -> add(SpanStyle(textDecoration = TextDecoration.LineThrough), s.start, s.end)
                SpanKind.HIGHLIGHT -> {
                    add(SpanStyle(background = colors.highlight), s.start, s.end)
                    // Where the highlighted text is coloured, the highlight takes that colour.
                    for (c in spans) if (c.kind == SpanKind.COLOR) add(SpanStyle(background = highlightColor(colors, c.value)), maxOf(s.start, c.start), minOf(s.end, c.end))
                }
                SpanKind.COLOR -> add(SpanStyle(color = textColor(s.value)), s.start, s.end)
                SpanKind.NOTE_LINK, SpanKind.URL -> add(link, s.start, s.end)
                SpanKind.MATH -> add(SpanStyle(color = colors.accent, fontWeight = FontWeight.Medium), s.start, s.end)
            }
        }
        // Underline and strikethrough over the same text: both lines.
        for (u in spans.filter { it.kind == SpanKind.UNDERLINE }) for (t in spans.filter { it.kind == SpanKind.STRIKE }) {
            val a = maxOf(u.start, t.start)
            val z = minOf(u.end, t.end)
            if (z > a) add(SpanStyle(textDecoration = TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))), a, z)
        }
        val content = raw.substring(off)
        urlRe.findAll(content).forEach { m -> if (spans.none { it.kind == SpanKind.URL && it.start <= m.range.first && it.end > m.range.first }) add(link, m.range.first, m.range.last + 1) }
        for (h in hits) add(SpanStyle(background = if (h == current) colors.findCurrent else colors.findHit), h.first, h.last + 1)
        if (ghost == null) return TransformedText(b.toAnnotatedString(), OffsetMapping.Identity)
        b.append(AnnotatedString(ghost, SpanStyle(color = colors.tertiary)))
        return TransformedText(
            b.toAnnotatedString(),
            object : OffsetMapping {
                override fun originalToTransformed(offset: Int) = offset
                override fun transformedToOriginal(offset: Int) = offset.coerceAtMost(len)
            },
        )
    }

    override fun equals(other: Any?) = other is BlockTransformation && other.spans == spans && other.hits == hits && other.current == current && other.ghost == ghost
    override fun hashCode() = spans.hashCode() * 31 + hits.hashCode() * 7 + (ghost?.hashCode() ?: 0)
}

/**
 * One text line: list marker or checkbox, nesting, and the field. Checkboxes can be ticked in Read Only notes too.
 */
@Composable
fun TextBlock(
    block: Block,
    value: TextFieldValue,
    number: Int?,
    scale: Float,
    serif: Boolean,
    readOnly: Boolean,
    hits: List<IntRange>,
    current: IntRange?,
    ghost: String?,
    focusRequester: FocusRequester,
    onValueChange: (TextFieldValue) -> Unit,
    onFocus: (Boolean) -> Unit,
    onToggleCheck: () -> Unit,
) {
    val style = blockTextStyle(block.type, scale, serif, block.type == BlockType.CHECK && block.checked)
    val fontPx = with(LocalDensity.current) { style.fontSize.toPx() }
    val notes = NotesColors.palette
    val transformation = remember(block.spans, hits, current, ghost, notes) { BlockTransformation(block.spans, hits, current, ghost, notes) }
    val indent = if (block.type.canIndent) 24.dp * block.indent else 0.dp
    val topPad = when (block.type) { BlockType.TITLE -> 6.dp; BlockType.HEADING, BlockType.SUBHEADING -> 8.dp; else -> 1.dp }
    Row(
        Modifier.fillMaxWidth().padding(start = indent, top = topPad).height(IntrinsicSize.Min)
            .then(if (block.type == BlockType.MONO) Modifier.background(NotesColors.Fill.copy(alpha = 0.6f)).padding(horizontal = 8.dp) else Modifier),
    ) {
        when (block.type) {
            // Markers line up with the text's real first baseline, whatever the font, text size or phone.
            BlockType.BULLET, BlockType.DASHED, BlockType.NUMBERED -> Box(Modifier.width(28.dp * scale.coerceAtLeast(1f)).alignByBaseline()) {
                Text(
                    when (block.type) { BlockType.BULLET -> "•"; BlockType.DASHED -> "–"; else -> "${number ?: 1}." },
                    style = style.copy(fontWeight = FontWeight.Normal, color = NotesColors.Ink),
                    maxLines = 1,
                )
            }
            // The circle's middle sits a third of the font size above the baseline: halfway up the capitals.
            BlockType.CHECK -> Box(
                Modifier.width(32.dp).alignBy { it.measuredHeight / 2 + (fontPx * 0.36f).roundToInt() },
                contentAlignment = Alignment.CenterStart,
            ) { CheckCircle(block.checked, block.text, onToggleCheck) }
            BlockType.QUOTE -> Box(Modifier.padding(end = 12.dp).width(3.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(NotesColors.Tertiary))
            else -> {}
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            readOnly = readOnly,
            textStyle = style,
            cursorBrush = SolidColor(NotesColors.Accent),
            visualTransformation = transformation,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.weight(1f).alignByBaseline().focusRequester(focusRequester).onFocusChanged { onFocus(it.isFocused) },
        )
    }
}

@Composable
private fun CheckCircle(checked: Boolean, label: String, onClick: () -> Unit) {
    val desc = label.ifBlank { stringResource(R.string.notes_cd_checkbox) }
    Box(
        Modifier.size(22.dp).clip(CircleShape)
            .then(if (checked) Modifier.background(NotesColors.Accent) else Modifier.border(1.6.dp, NotesColors.Tertiary, CircleShape))
            // A checkbox named after its item, so TalkBack reads "Milk, checkbox, checked".
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onClick() })
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) { if (checked) Icon(Cupertino.Checkmark, null, tint = NotesColors.OnAccent, modifier = Modifier.size(16.dp)) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DividerBlock(onLongClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().combinedClickable(onClick = {}, onLongClick = onLongClick).padding(vertical = 14.dp)) {
        HorizontalDivider(color = NotesColors.Tertiary, thickness = 1.dp)
    }
}

/** A picture at full width; tap to view, touch and hold for its menu. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ImageBlock(block: Block, file: File, onOpen: () -> Unit, onLongClick: () -> Unit) {
    val a = block.attachment ?: return
    val ratio = if (a.width > 0 && a.height > 0) (a.width.toFloat() / a.height).coerceIn(0.4f, 3f) else 4f / 3f
    NoteImage(
        file,
        Modifier.padding(vertical = 8.dp).fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(10.dp))
            .combinedClickable(onClick = onOpen, onLongClick = onLongClick),
        maxPx = 1440,
    )
}

/** A recording card: play or pause, name, length and progress. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AudioBlock(block: Block, playing: Boolean, progress: Float, positionText: String?, onPlay: () -> Unit, onLongClick: () -> Unit) {
    val a = block.attachment ?: return
    Row(
        Modifier.padding(vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(NotesColors.Page)
            .combinedClickable(onClick = onPlay, onLongClick = onLongClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(NotesColors.Accent).clickable(onClick = onPlay), contentAlignment = Alignment.Center) {
            Icon(
                if (playing) Cupertino.PauseFill else Cupertino.PlayFill,
                stringResource(if (playing) R.string.notes_pause else R.string.notes_play), tint = NotesColors.OnAccent,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Cupertino.Waveform, null, tint = NotesColors.Accent, modifier = Modifier.size(16.dp))
                Text(a.name ?: stringResource(R.string.notes_new_recording), style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = NotesColors.Ink), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp))
            }
            LinearProgressIndicator(
                progress = { progress }, color = NotesColors.Accent, trackColor = NotesColors.Fill, drawStopIndicator = {},
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
            )
        }
        Text(positionText ?: durationText(a.durationMs), style = TextStyle(fontSize = 13.sp, color = NotesColors.Secondary, fontFeatureSettings = "tnum"), modifier = Modifier.padding(start = 12.dp))
    }
}

fun durationText(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}
