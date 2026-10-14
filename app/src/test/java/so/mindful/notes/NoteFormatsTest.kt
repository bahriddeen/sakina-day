package so.mindful.notes

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import so.mindful.notes.doc.Block
import so.mindful.notes.doc.BlockType
import so.mindful.notes.doc.Find
import so.mindful.notes.doc.Markdown
import so.mindful.notes.doc.MathMode
import so.mindful.notes.doc.NoteDoc
import so.mindful.notes.doc.NoteMath
import so.mindful.notes.doc.NoteOverview
import so.mindful.notes.doc.Span
import so.mindful.notes.doc.SpanKind

class NoteFormatsTest {
    private fun lines(vararg t: String) = NoteDoc(t.mapIndexed { i, s -> Block(i + 1L, BlockType.BODY, s) })

    // ---- Markdown ----

    @Test fun inlineMarkdownBecomesSpans() {
        val (text, spans) = Markdown.inline("a **b** *c* ~~d~~ ==e== <u>f</u> [g](https://x.org) `h` ***i***")
        assertThat(text).isEqualTo("a b c d e f g h i")
        assertThat(spans).containsAtLeast(
            Span(2, 3, SpanKind.BOLD), Span(4, 5, SpanKind.ITALIC), Span(6, 7, SpanKind.STRIKE),
            Span(8, 9, SpanKind.HIGHLIGHT), Span(10, 11, SpanKind.UNDERLINE), Span(12, 13, SpanKind.URL, "https://x.org"),
            Span(16, 17, SpanKind.BOLD), Span(16, 17, SpanKind.ITALIC),
        )
    }

    @Test fun snakeCaseAndLoneStarsStayText() {
        assertThat(Markdown.inline("file_name_here and 2 * 3 * 4").first).isEqualTo("file_name_here and 2 * 3 * 4")
    }

    @Test fun exportAndImportRoundTrip() {
        val doc = NoteDoc(
            listOf(
                Block(1, BlockType.TITLE, "Trip"),
                Block(2, BlockType.HEADING, "Packing"),
                Block(3, BlockType.CHECK, "Passport", checked = true),
                Block(4, BlockType.CHECK, "Charger", indent = 1),
                Block(5, BlockType.BULLET, "Bold one", listOf(Span(0, 4, SpanKind.BOLD))),
                Block(6, BlockType.DASHED, "dash"),
                Block(7, BlockType.NUMBERED, "first"),
                Block(8, BlockType.NUMBERED, "second"),
                Block(9, BlockType.QUOTE, "quoted"),
                Block(10, BlockType.DIVIDER),
                Block(11, BlockType.MONO, "val x = 1"),
                Block(12, BlockType.BODY, "see site", listOf(Span(4, 8, SpanKind.URL, "https://a.b"))),
            ),
        )
        val md = Markdown.export(doc)
        assertThat(md).isEqualTo(
            """
            # Trip
            ## Packing
            - [x] Passport
                - [ ] Charger
            - **Bold** one
            + dash
            1. first
            2. second
            > quoted
            ---
            ```
            val x = 1
            ```
            see [site](https://a.b)
            """.trimIndent(),
        )
        val back = Markdown.parse(md)
        assertThat(back.map { it.type }).isEqualTo(doc.blocks.map { it.type })
        assertThat(back.map { it.text }).isEqualTo(doc.blocks.map { it.text })
        assertThat(back[3].indent).isEqualTo(1)
        assertThat(back[2].checked).isTrue()
        assertThat(back[11].spans).containsExactly(Span(4, 8, SpanKind.URL, "https://a.b"))
    }

    @Test fun overlappingStylesExportAsNestedMarkers() {
        val out = Markdown.inlineOut("abcdef", listOf(Span(0, 4, SpanKind.BOLD), Span(2, 6, SpanKind.ITALIC)))
        val (text, spans) = Markdown.inline(out)
        assertThat(text).isEqualTo("abcdef")
        assertThat(spans.filter { it.kind == SpanKind.BOLD }.sumOf { it.end - it.start }).isEqualTo(4)
    }

    @Test fun twoSpaceIndentsAreUnderstood() {
        val l = Markdown.parse("- a\n  - b\n    - c")
        assertThat(l.map { it.indent }).containsExactly(0, 1, 2).inOrder()
    }

    // ---- Math ----

    private fun answer(vararg t: String) = NoteMath.answers(lines(*t))[t.size.toLong()]

    @Test fun arithmeticAndPrecedence() {
        assertThat(answer("2 + 3 × 4 =")).isEqualTo("14")
        assertThat(answer("(2 + 3) * 4 =")).isEqualTo("20")
        assertThat(answer("2^10 =")).isEqualTo("1024")
        assertThat(answer("10 / 4 =")).isEqualTo("2.5")
        assertThat(answer("-3 + 1 =")).isEqualTo("-2")
        assertThat(answer("0.1 + 0.2 =")).isEqualTo("0.3")
    }

    @Test fun percentages() {
        assertThat(answer("20% of 50 =")).isEqualTo("10")
        assertThat(answer("80 + 10% =")).isEqualTo("88")
        assertThat(answer("80 - 25% =")).isEqualTo("60")
    }

    @Test fun functionsAndConstants() {
        assertThat(answer("sqrt(16) =")).isEqualTo("4")
        assertThat(answer("sin 30 =")).isEqualTo("0.5")
        assertThat(answer("round(2.6) =")).isEqualTo("3")
        assertThat(answer("2 * pi =")).isEqualTo("6.28318530718")
    }

    @Test fun variablesFlowDown() {
        assertThat(answer("rent = 400", "food = 150", "rent + food =")).isEqualTo("550")
        assertThat(answer("price = 3", "Price * 2 =")).isEqualTo("6")
    }

    @Test fun listTotalsStopAtAnEmptyLineAndIncludeAnEarlierTotal() {
        assertThat(answer("Bread 3.50", "Milk 1.20", "total =")).isEqualTo("4.7")
        assertThat(answer("a 1", "b 2", "total =", "c 4", "total =")).isEqualTo("7")
        assertThat(answer("old 100", "", "x 1", "y 2", "sum =")).isEqualTo("3")
    }

    @Test fun currencyIsKept() {
        assertThat(answer("$5 + $3.25 =")).isEqualTo("$8.25")
        assertThat(answer("12€ * 2 =")).isEqualTo("€24")
    }

    @Test fun commaNumbers() {
        assertThat(answer("1,000 + 1 =")).isEqualTo("1001")
        assertThat(answer("2,5 * 2 =")).isEqualTo("5")
    }

    @Test fun notASumGivesNoAnswer() {
        assertThat(answer("hello =")).isNull()
        assertThat(answer("2 +")).isNull()
        assertThat(answer("2 + 2")).isNull()
    }

    @Test fun insertModeWritesTheAnswerAndKeepsItUpToDate() {
        val typed = NoteMath.refresh(lines("x = 2", "x * 10 ="), MathMode.INSERT, justTyped = 2)
        assertThat(typed.blocks[1].text).isEqualTo("x * 10 =20")
        assertThat(typed.blocks[1].spans).containsExactly(Span(8, 10, SpanKind.MATH))
        val changed = typed.copy(blocks = typed.blocks.toMutableList().apply { set(0, Block(1, BlockType.BODY, "x = 5")) })
        assertThat(NoteMath.refresh(changed, MathMode.SUGGEST).blocks[1].text).isEqualTo("x * 10 =50")
        // Off: left alone.
        assertThat(NoteMath.refresh(changed, MathMode.OFF).blocks[1].text).isEqualTo("x * 10 =20")
    }

    @Test fun suggestionOnlyForAnUnansweredLine() {
        assertThat(NoteMath.suggestion(lines("3*3="), 1)).isEqualTo("9")
        val answered = NoteMath.refresh(lines("3*3="), MathMode.INSERT, justTyped = 1)
        assertThat(NoteMath.suggestion(answered, 1)).isNull()
    }

    // ---- Find, overview, lock ----

    @Test fun findHonoursCaseAndWholeWords() {
        val d = lines("Cat category cat", "CAT")
        assertThat(Find.matches(d, "cat", matchCase = false, wholeWords = false)).hasSize(4)
        assertThat(Find.matches(d, "cat", matchCase = true, wholeWords = false)).hasSize(2)
        assertThat(Find.matches(d, "cat", matchCase = false, wholeWords = true)).hasSize(3)
        val (replaced, n) = Find.replaceAll(d, "cat", "dog", matchCase = false, wholeWords = true)
        assertThat(n).isEqualTo(3)
        assertThat(replaced.blocks.map { it.text }).containsExactly("dog category dog", "dog").inOrder()
    }

    @Test fun overviewCountsTasksAndWords() {
        val d = NoteDoc(listOf(
            Block(1, BlockType.TITLE, "Week plan"), Block(2, BlockType.HEADING, "Work"),
            Block(3, BlockType.CHECK, "Email Ali"), Block(4, BlockType.CHECK, "Report", checked = true),
            Block(5, BlockType.BODY, "Read https://example.org today"),
        ))
        val o = NoteOverview.of(d)
        assertThat(o.words).isEqualTo(9)
        assertThat(o.openTasks).containsExactly("Email Ali")
        assertThat(o.doneTasks).isEqualTo(1)
        assertThat(o.keyPoints).containsExactly("Work")
        assertThat(o.links).containsExactly("https://example.org")
    }

    @Test fun htmlKeepsStructureNestingAndStylesAndEscapesText() {
        val d = NoteDoc(listOf(
            Block(1, BlockType.TITLE, "Trip <1>"),
            Block(2, BlockType.BULLET, "Bags", listOf(Span(0, 4, SpanKind.BOLD))),
            Block(3, BlockType.BULLET, "Passport", indent = 1),
            Block(4, BlockType.CHECK, "Tickets", checked = true),
            Block(5, BlockType.QUOTE, "Go & see"),
            Block(6, BlockType.DIVIDER),
            Block(7, BlockType.BODY, "see site", listOf(Span(4, 8, SpanKind.URL, "https://a.b"), Span(0, 8, SpanKind.ITALIC))),
        ))
        val html = so.mindful.notes.doc.NoteHtml.render(d, "Trip <1>")
        assertThat(html).contains("<h1>Trip &lt;1&gt;</h1>")
        assertThat(html).contains("<ul><li><b>Bags</b></li><ul><li>Passport</li></ul></ul>")
        assertThat(html).contains("<ul class=\"check\"><li>☑ Tickets</li></ul>")
        assertThat(html).contains("<blockquote>Go &amp; see</blockquote>")
        assertThat(html).contains("<hr>")
        assertThat(html).contains("<i>see <a href=\"https://a.b\">site</a></i>")
    }
}
