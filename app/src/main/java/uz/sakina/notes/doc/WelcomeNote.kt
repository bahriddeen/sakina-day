package uz.sakina.notes.doc

/** The welcome note's words, in the app's language. */
data class WelcomeTexts(
    val title: String,
    val intro: String,
    val checklists: String,
    val checkOpen: String,
    val checkTick: String,
    val checkAdd: String,
    val style: String,
    val styleHow: String,
    val bold: String,
    val italic: String,
    val underline: String,
    val strike: String,
    val highlight: String,
    val colour: String,
    val lists: String,
    val listsHow: String,
    val bulleted: String,
    val numbered: String,
    val quote: String,
    val maths: String,
    val mathsHow: String,
    val bread: String,
    val milk: String,
    val mathsEnter: String,
    val media: String,
    val mediaHow: String,
    val mediaPhoto: String,
    val tidy: String,
    val tidySwipe: String,
    val tidyFolders: String,
    val tidyMore: String,
)

/** The note someone with no notes finds in Notes: short, and each part is something to try right there. */
object WelcomeNote {
    private const val STYLE_COLOUR = "violet"

    /** [photo] is left out, with the line about it, when it couldn't be saved. */
    fun build(t: WelcomeTexts, photo: Attachment?): NoteDoc {
        val blocks = ArrayList<Block>()
        fun add(type: BlockType, text: String = "", checked: Boolean = false, spans: List<Span> = emptyList(), attachment: Attachment? = null) {
            blocks += Block(blocks.size + 1L, type, text, spans, checked = checked, attachment = attachment)
        }
        fun line(text: String) = add(BlockType.BODY, text)
        fun section(heading: String) {
            line("")
            add(BlockType.HEADING, heading)
        }

        add(BlockType.TITLE, t.title)
        line(t.intro)

        section(t.checklists)
        add(BlockType.CHECK, t.checkOpen, checked = true)
        add(BlockType.CHECK, t.checkTick)
        add(BlockType.CHECK, t.checkAdd)

        section(t.style)
        line(t.styleHow)
        val (styled, spans) = styledWords(t)
        add(BlockType.BODY, styled, spans = spans)

        section(t.lists)
        line(t.listsHow)
        add(BlockType.BULLET, t.bulleted)
        add(BlockType.NUMBERED, t.numbered)
        add(BlockType.QUOTE, t.quote)

        section(t.maths)
        line(t.mathsHow)
        line("${t.bread} = 30")
        line("${t.milk} = 45")
        line("${t.bread} * 2 + ${t.milk} =")
        val sum = blocks.lastIndex
        line(t.mathsEnter)
        line("120 × 4 =")

        section(t.media)
        line(t.mediaHow)
        if (photo != null) {
            line(t.mediaPhoto)
            add(BlockType.IMAGE, attachment = photo)
        }

        section(t.tidy)
        add(BlockType.BULLET, t.tidySwipe)
        add(BlockType.BULLET, t.tidyFolders)
        add(BlockType.BULLET, t.tidyMore)

        // The first sum comes already answered, as a real Math Results answer, so it follows the prices.
        NoteMath.answers(NoteDoc(blocks))[blocks[sum].id]?.let { blocks[sum] = NoteMath.withAnswer(blocks[sum], it) }
        return NoteDoc(blocks)
    }

    /** "Bold, Italic, …" on one line, each word in its own style. */
    private fun styledWords(t: WelcomeTexts): Pair<String, List<Span>> {
        val words = listOf(
            t.bold to SpanKind.BOLD, t.italic to SpanKind.ITALIC, t.underline to SpanKind.UNDERLINE,
            t.strike to SpanKind.STRIKE, t.highlight to SpanKind.HIGHLIGHT, t.colour to SpanKind.COLOR,
        )
        val text = StringBuilder()
        val spans = words.map { (word, kind) ->
            if (text.isNotEmpty()) text.append(", ")
            val start = text.length
            text.append(word)
            Span(start, text.length, kind, STYLE_COLOUR.takeIf { kind == SpanKind.COLOR })
        }
        return text.toString() to spans
    }
}
