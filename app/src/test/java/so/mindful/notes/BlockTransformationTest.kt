package so.mindful.notes

import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.text.AnnotatedString
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import so.mindful.notes.ui.editor.SENTINEL
import so.mindful.notes.doc.Span
import so.mindful.notes.doc.SpanKind
import so.mindful.notes.ui.editor.BlockTransformation
import so.mindful.notes.ui.editor.highlightColor
import so.mindful.notes.ui.notesPalette
import so.mindful.ui.theme.ThemeCatalog

class BlockTransformationTest {
    private val palette = notesPalette(ThemeCatalog.colors(ThemeCatalog.Ink, true))

    /** The background drawn over [start, end) of the note text (after the hidden first character); the last style wins. */
    private fun backgroundAt(spans: List<Span>, text: String, at: Int) =
        BlockTransformation(spans, emptyList(), null, null, palette).filter(AnnotatedString(SENTINEL + text)).text.spanStyles
            .filter { it.item.background.isSpecified && at + 1 >= it.start && at + 1 < it.end }.last().item.background

    @Test fun aHighlightTakesTheColourOfTheTextItCovers() {
        val spans = listOf(Span(0, 5, SpanKind.HIGHLIGHT), Span(0, 3, SpanKind.COLOR, "orange"))
        assertThat(backgroundAt(spans, "Hello", 1)).isEqualTo(highlightColor(palette, "orange"))
        assertThat(backgroundAt(spans, "Hello", 4)).isEqualTo(palette.highlight)
        assertThat(highlightColor(palette, "orange")).isNotEqualTo(palette.highlight)
    }
}
