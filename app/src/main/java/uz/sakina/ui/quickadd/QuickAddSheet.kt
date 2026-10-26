package uz.sakina.ui.quickadd

import uz.sakina.ui.icons.Cupertino
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.ZoneId
import uz.sakina.R
import uz.sakina.planner.Category
import uz.sakina.planner.parse.Token
import uz.sakina.planner.parse.TokenKind
import uz.sakina.prayer.Prayer
import uz.sakina.ui.categoryName
import uz.sakina.ui.clock
import uz.sakina.ui.durationText
import uz.sakina.ui.prayerName
import uz.sakina.ui.repeatText
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type
import uz.sakina.ui.theme.color
import uz.sakina.ui.theme.readable
import uz.sakina.ui.weekdayShort

@Composable
private fun tokenColor(kind: TokenKind, category: Category?): Color = when (kind) {
    TokenKind.REPEAT -> Color(0xFF76688A)
    TokenKind.PRAYER -> Color(0xFF9A6A50)
    TokenKind.TIME, TokenKind.DATE, TokenKind.END -> Color(0xFF5F6E84)
    TokenKind.DURATION -> Color(0xFF6E7A5C)
    TokenKind.CATEGORY -> category?.color ?: Tokens.Ink
}.readable

/** Tints recognised words inside the text field, Todoist-style; the words themselves stay ink. */
private class TokenHighlight(private val tokens: List<Token>, private val colors: Map<TokenKind, Color>) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val styled = buildAnnotatedString {
            append(text.text)
            for (t in tokens) {
                if (t.range.last < text.length) addStyle(SpanStyle(background = colors.getValue(t.kind).copy(alpha = 0.16f)), t.range.first, t.range.last + 1)
            }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }
}

private val CATEGORY_TAGS = listOf(
    Category.PHYSICAL to "physical",
    Category.SOCIAL to "social",
    Category.FINANCIAL to "financial",
    Category.EDUCATIONAL to "educational",
    Category.SPIRITUAL to "spiritual",
)
private val PRAYER_WORDS = listOf(Prayer.FAJR to "fajr", Prayer.DHUHR to "dhuhr", Prayer.ASR to "asr", Prayer.MAGHRIB to "maghrib", Prayer.ISHA to "isha")

@Composable
fun QuickAddContent(
    state: QuickAddState,
    onText: (String) -> Unit,
    onToggleToken: (Token) -> Unit,
    onClearPreset: () -> Unit,
    onLog: () -> Unit,
    onEditDetails: () -> Unit,
    autoFocus: Boolean = true,
) {
    val focus = remember { FocusRequester() }
    if (autoFocus) LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    // Clear of the keyboard when it's up, of the navigation bar when it's down.
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)).padding(bottom = 16.dp)) {
        if (state.presetPrayer != null) {
            Row(
                Modifier.padding(bottom = 10.dp).clip(CircleShape).background(Tokens.Inset)
                    .clickable(onClick = onClearPreset).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.quick_add_after_prayer, prayerName(state.presetPrayer)), style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
                Icon(Cupertino.Xmark, null, tint = Tokens.TextSecondary, modifier = Modifier.padding(start = 6.dp).size(14.dp))
            }
        }

        val enabledTokens = state.parse.tokens
        val fieldShape = RoundedCornerShape(14.dp)
        BasicTextField(
            value = state.text,
            // The text wraps, so the keyboard shows an Enter key; treat Enter as "Add" rather than a new line.
            onValueChange = { v ->
                if ('\n' in v) {
                    onText(v.replace("\n", ""))
                    // Always asked: log() waits for the parse, and plays the error sound when there's nothing to add.
                    onLog()
                } else {
                    onText(v)
                }
            },
            textStyle = Type.Body.copy(fontSize = 17.sp),
            cursorBrush = SolidColor(Tokens.Ink),
            visualTransformation = TokenHighlight(enabledTokens, TokenKind.entries.associateWith { tokenColor(it, state.parse.category) }),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onLog() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().clip(fieldShape).background(Tokens.Inset)
                        .border(1.5.dp, Tokens.Ink, fieldShape).padding(horizontal = 14.dp, vertical = 14.dp),
                ) {
                    if (state.text.isEmpty()) Text(stringResource(R.string.quick_add_placeholder), style = Type.Body.copy(color = Tokens.Label, fontSize = 17.sp), maxLines = 1)
                    inner()
                }
            },
        )

        // What was understood, one chip per recognised word: tap to turn it back into plain text, or back on.
        // The category always shows, typed or guessed from the title.
        val disabledTokens = state.disabled.map { r -> Token(TokenKind.DATE, r, state.text.substring(r.first, minOf(r.last + 1, state.text.length))) }
        val category = state.draft?.category ?: state.parse.category
        if (enabledTokens.isNotEmpty() || disabledTokens.isNotEmpty() || category != null) {
            Row(Modifier.padding(top = 12.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                enabledTokens.filter { it.kind != TokenKind.CATEGORY }.forEach { t ->
                    TokenChip(tokenLabel(t, state), tokenColor(t.kind, state.parse.category), struck = false) { onToggleToken(t) }
                }
                disabledTokens.forEach { t -> TokenChip(t.text, Tokens.TextSecondary, struck = true) { onToggleToken(t) } }
                if (category != null) {
                    val typed = enabledTokens.firstOrNull { it.kind == TokenKind.CATEGORY }
                    CategoryChip(category, onClick = typed?.let { t -> { onToggleToken(t) } })
                }
            }
        }

        Suggestions(state.text, onText)

        val draft = state.draft
        if (draft != null && state.preview != null) {
            val p = state.preview
            val months = stringArrayResource(R.array.months)
            // "Fri 16 Oct, 18:00 · once": when it next happens, and whether it repeats.
            val date = "${weekdayShort(p.date.dayOfWeek.value)} ${p.date.dayOfMonth} ${months[p.date.monthValue - 1].take(3)}"
            val whenText = p.start?.let { "$date, ${clock(it, p.zone)}" } ?: date
            Text(
                "$whenText · ${repeatText(draft.rule) ?: stringResource(R.string.quick_add_once)}",
                style = Type.Secondary,
                modifier = Modifier.padding(top = 12.dp),
            )
        }

        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val pill = Modifier.weight(1f).heightIn(min = 52.dp).clip(CircleShape)
            Box(
                pill.background(Tokens.Card).border(1.dp, Tokens.PillBorder, CircleShape).clickable(role = Role.Button, onClick = onEditDetails),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.edit_details), style = Type.Body.copy(fontWeight = FontWeight.SemiBold)) }
            Box(
                pill.background(if (state.canLog) Tokens.Selected else Tokens.Disabled)
                    .clickable(enabled = state.canLog, role = Role.Button, onClick = onLog),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.quick_add_submit), style = Type.Body.copy(fontWeight = FontWeight.SemiBold, color = if (state.canLog) Tokens.OnSelected else Tokens.Card)) }
        }
    }
}

/** A recognised word as the app understood it: "tomorrow" reads "Tomorrow", "at 18:00" reads "18:00", "15m" reads "15 min". */
@Composable
private fun tokenLabel(t: Token, state: QuickAddState): String {
    val p = state.parse
    return when (t.kind) {
        TokenKind.DATE -> p.date?.let { d ->
            when (d) {
                state.today -> stringResource(R.string.quick_add_today)
                state.today?.plusDays(1) -> stringResource(R.string.quick_add_tomorrow)
                else -> "${weekdayShort(d.dayOfWeek.value)} ${d.dayOfMonth} ${stringArrayResource(R.array.months)[d.monthValue - 1].take(3)}"
            }
        }
        TokenKind.TIME -> p.minuteOfDay?.let { "%02d:%02d".format(it / 60, it % 60) }
        TokenKind.DURATION -> p.durationMin?.let { durationText(it) }
        TokenKind.PRAYER -> p.prayer?.let { stringResource(R.string.quick_add_after_prayer, prayerName(it)) }
        TokenKind.REPEAT -> p.rule?.let { repeatText(it) }
        else -> null
    } ?: t.text
}

@Composable
private fun TokenChip(text: String, color: Color, struck: Boolean, onClick: () -> Unit) {
    Text(
        text,
        style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = color, textDecoration = if (struck) TextDecoration.LineThrough else null),
        modifier = Modifier.clip(CircleShape).background(color.copy(alpha = 0.14f)).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

/** The category, outlined with its dot; tappable only when it was typed ("#social"), to turn that off. */
@Composable
private fun CategoryChip(category: Category, onClick: (() -> Unit)?) {
    Row(
        Modifier.clip(CircleShape).border(1.dp, Tokens.PillBorder, CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(category.color))
        Text(categoryName(category), style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(start = 6.dp))
    }
}

/** Autocomplete: "#" offers categories, "after " offers prayers. */
@Composable
private fun Suggestions(text: String, onText: (String) -> Unit) {
    val hash = Regex("#([\\p{L}']*)$").find(text)
    val after = Regex("(?i)(?:^|\\s)after\\s+([a-z]*)$").find(text)
    val options: List<Pair<String, String>> = when {
        hash != null -> CATEGORY_TAGS.filter { it.second.startsWith(hash.groupValues[1].lowercase()) && it.second != hash.groupValues[1].lowercase() }
            .map { (c, tag) -> categoryName(c) to text.substring(0, hash.range.first) + "#$tag " }
        after != null -> PRAYER_WORDS.filter { it.second.startsWith(after.groupValues[1].lowercase()) && it.second != after.groupValues[1].lowercase() }
            .map { (p, word) -> prayerName(p) to text.substring(0, text.length - after.groupValues[1].length) + "$word " }
        else -> emptyList()
    }
    if (options.isEmpty()) return
    Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (label, replacement) ->
            Text(
                label,
                style = Type.Body.copy(fontSize = 14.sp),
                modifier = Modifier.clip(CircleShape).border(1.dp, Tokens.PillBorder, CircleShape)
                    .clickable { onText(replacement) }.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
}
