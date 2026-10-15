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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.text.SpanStyle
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
import uz.sakina.ui.components.OutlineButton
import uz.sakina.ui.components.PrimaryButton
import uz.sakina.ui.components.SectionLabel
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

/** Colours recognised tokens inside the text field, Todoist-style. */
private class TokenHighlight(private val tokens: List<Token>, private val colors: Map<TokenKind, Color>) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val styled = buildAnnotatedString {
            append(text.text)
            for (t in tokens) {
                if (t.range.last < text.length) {
                    val c = colors.getValue(t.kind)
                    addStyle(SpanStyle(color = c, background = c.copy(alpha = 0.12f)), t.range.first, t.range.last + 1)
                }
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
    zone: ZoneId,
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
        SectionLabel(stringResource(R.string.quick_add_title), Modifier.padding(bottom = 10.dp))

        if (state.presetPrayer != null) {
            Row(
                Modifier.padding(bottom = 10.dp).clip(CircleShape).background(Tokens.Inset)
                    .border(1.dp, Tokens.PillBorder, CircleShape).clickable(onClick = onClearPreset)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.quick_add_after_prayer, prayerName(state.presetPrayer)), style = Type.Body.copy(fontSize = 14.sp))
                Icon(Cupertino.Xmark, null, tint = Tokens.TextSecondary, modifier = Modifier.padding(start = 6.dp).size(14.dp))
            }
        }

        val enabledTokens = state.parse.tokens
        BasicTextField(
            value = state.text,
            // The text wraps, so the keyboard shows an Enter key; treat Enter as "Log" rather than a new line.
            onValueChange = { v ->
                if ('\n' in v) {
                    onText(v.replace("\n", ""))
                    if (state.canLog) onLog()
                } else {
                    onText(v)
                }
            },
            textStyle = Type.Body.copy(fontSize = 17.sp),
            cursorBrush = SolidColor(Tokens.Ink),
            visualTransformation = TokenHighlight(enabledTokens, TokenKind.entries.associateWith { tokenColor(it, state.parse.category) }),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (state.canLog) onLog() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Tokens.Inset)
                        .border(1.dp, Tokens.Border, RoundedCornerShape(10.dp)).padding(horizontal = 14.dp, vertical = 14.dp),
                ) {
                    if (state.text.isEmpty()) Text(stringResource(R.string.quick_add_placeholder), style = Type.Body.copy(color = Tokens.Label, fontSize = 17.sp), maxLines = 1)
                    inner()
                }
            },
        )

        // Recognised tokens and disabled ones: tap to turn a match back into plain text, or re-enable it.
        val disabledTokens = state.disabled.map { r -> Token(TokenKind.DATE, r, state.text.substring(r.first, minOf(r.last + 1, state.text.length))) }
        if (enabledTokens.isNotEmpty() || disabledTokens.isNotEmpty()) {
            Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                enabledTokens.forEach { t -> TokenChip(t.text, tokenColor(t.kind, state.parse.category), struck = false) { onToggleToken(t) } }
                disabledTokens.forEach { t -> TokenChip(t.text, Tokens.TextSecondary, struck = true) { onToggleToken(t) } }
            }
        }

        Suggestions(state.text, onText)

        val draft = state.draft
        if (draft != null && state.preview != null) {
            val p = state.preview
            val months = stringArrayResource(R.array.months)
            val parts = buildList {
                add("${weekdayShort(p.date.dayOfWeek.value)} ${p.date.dayOfMonth} ${months[p.date.monthValue - 1].take(3)}")
                p.start?.let { add(clock(it, zone)) }
                add(durationText(draft.durationMin))
                add(categoryName(draft.category))
                repeatText(draft.rule)?.let { add(stringResource(R.string.quick_add_repeats, it)) }
            }
            Text(
                stringResource(R.string.quick_add_preview, parts.joinToString(" · ")),
                style = Type.Mono.copy(fontSize = 13.sp),
                modifier = Modifier.padding(top = 10.dp),
            )
        }

        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.End) {
            OutlineButton(stringResource(R.string.edit_details), onClick = onEditDetails)
            Spacer(Modifier.width(8.dp))
            PrimaryButton(stringResource(R.string.quick_add_submit), onClick = onLog, enabled = state.canLog)
        }
    }
}

@Composable
private fun TokenChip(text: String, color: Color, struck: Boolean, onClick: () -> Unit) {
    Text(
        text,
        style = Type.Body.copy(fontSize = 13.sp, color = color, textDecoration = if (struck) TextDecoration.LineThrough else null),
        modifier = Modifier.clip(CircleShape).background(color.copy(alpha = 0.10f)).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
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
