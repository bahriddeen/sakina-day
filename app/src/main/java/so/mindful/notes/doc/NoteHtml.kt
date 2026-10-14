package so.mindful.notes.doc

/**
 * "Export HTML": a self-contained page. Headings, lists (nested by indent), checklists, quotes, code and dividers
 * keep their meaning; inline styles become tags; pictures are embedded by [imageData] (a data: URL, or null to
 * leave them out); recordings become their name.
 */
object NoteHtml {
    fun render(doc: NoteDoc, title: String, imageData: (Attachment) -> String? = { null }): String {
        val sb = StringBuilder()
        sb.append("<!DOCTYPE html>\n<html><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">")
        sb.append("<title>").append(esc(title)).append("</title>")
        sb.append("<style>body{font-family:-apple-system,system-ui,sans-serif;max-width:720px;margin:2em auto;padding:0 1em;line-height:1.5}")
        sb.append("blockquote{border-left:3px solid #ccc;margin:0;padding-left:1em;color:#555}pre{background:#f4f4f4;padding:.6em;border-radius:6px}")
        sb.append("ul.check{list-style:none;padding-left:1.2em}img{max-width:100%;border-radius:8px}mark{background:#ffe066}</style></head><body>\n")
        val numbers = NoteText.listNumbers(doc)
        var i = 0
        val blocks = doc.blocks
        while (i < blocks.size) {
            val b = blocks[i]
            when {
                b.type.isList -> {
                    // A run of list lines becomes nested lists; a change of kind at the same depth starts a new list.
                    val end = (i until blocks.size).firstOrNull { !blocks[it].type.isList } ?: blocks.size
                    renderList(sb, blocks.subList(i, end), numbers)
                    i = end
                    continue
                }
                b.type == BlockType.MONO -> {
                    val end = (i until blocks.size).firstOrNull { blocks[it].type != BlockType.MONO } ?: blocks.size
                    sb.append("<pre><code>").append(blocks.subList(i, end).joinToString("\n") { esc(it.text) }).append("</code></pre>\n")
                    i = end
                    continue
                }
                b.type == BlockType.TITLE -> sb.append("<h1>").append(inline(b)).append("</h1>\n")
                b.type == BlockType.HEADING -> sb.append("<h2>").append(inline(b)).append("</h2>\n")
                b.type == BlockType.SUBHEADING -> sb.append("<h3>").append(inline(b)).append("</h3>\n")
                b.type == BlockType.QUOTE -> sb.append("<blockquote>").append(inline(b)).append("</blockquote>\n")
                b.type == BlockType.DIVIDER -> sb.append("<hr>\n")
                b.type == BlockType.IMAGE -> b.attachment?.let { a -> imageData(a)?.let { sb.append("<p><img src=\"").append(it).append("\" alt=\"\"></p>\n") } }
                b.type == BlockType.AUDIO -> sb.append("<p>🎙 ").append(esc(b.attachment?.name ?: "Recording")).append("</p>\n")
                b.text.isEmpty() -> sb.append("<p><br></p>\n")
                else -> sb.append("<p>").append(inline(b)).append("</p>\n")
            }
            i++
        }
        sb.append("</body></html>\n")
        return sb.toString()
    }

    private fun renderList(sb: StringBuilder, items: List<Block>, numbers: Map<Long, Int>) {
        // The lists now open, outermost first, as (opening tag, closing tag).
        val open = ArrayList<Pair<String, String>>()
        fun closeOne() { sb.append(open.removeAt(open.lastIndex).second) }
        for (b in items) {
            val depth = b.indent.coerceAtLeast(0)
            val kind = when (b.type) {
                BlockType.NUMBERED -> "<ol>" to "</ol>"
                BlockType.CHECK -> "<ul class=\"check\">" to "</ul>"
                BlockType.DASHED -> "<ul style=\"list-style-type:'– '\">" to "</ul>"
                else -> "<ul>" to "</ul>"
            }
            while (open.size > depth + 1) closeOne()
            // Another kind of list at the same depth starts a new list.
            if (open.size == depth + 1 && open.last().first != kind.first) closeOne()
            while (open.size < depth + 1) {
                sb.append(if (b.type == BlockType.NUMBERED) "<ol start=\"${numbers[b.id] ?: 1}\">" else kind.first)
                open += kind
            }
            sb.append("<li>")
            if (b.type == BlockType.CHECK) sb.append(if (b.checked) "☑ " else "☐ ")
            sb.append(inline(b)).append("</li>")
        }
        while (open.isNotEmpty()) closeOne()
        sb.append('\n')
    }

    /** Inline styles as properly nested tags (a style is closed and reopened where another ends inside it). */
    fun inline(b: Block): String {
        val text = b.text
        val used = b.spans.filter { it.kind != SpanKind.MATH }
        if (used.isEmpty()) return esc(text)
        val cuts = (used.flatMap { listOf(it.start, it.end) } + 0 + text.length).filter { it in 0..text.length }.toSortedSet().toList()
        val sb = StringBuilder()
        val stack = ArrayList<Span>()
        for (k in 0 until cuts.size - 1) {
            val a = cuts[k]
            val z = cuts[k + 1]
            val want = used.filter { it.start <= a && it.end >= z }.sortedBy { it.kind.ordinal }
            val keep = stack.indexOfFirst { it !in want }.let { if (it == -1) stack.size else it }
            while (stack.size > keep) sb.append(close(stack.removeAt(stack.lastIndex)))
            for (s in want) if (s !in stack) { sb.append(open(s)); stack += s }
            sb.append(esc(text.substring(a, z)))
        }
        while (stack.isNotEmpty()) sb.append(close(stack.removeAt(stack.lastIndex)))
        return sb.toString()
    }

    private fun open(s: Span) = when (s.kind) {
        SpanKind.BOLD -> "<b>"; SpanKind.ITALIC -> "<i>"; SpanKind.UNDERLINE -> "<u>"; SpanKind.STRIKE -> "<s>"
        SpanKind.HIGHLIGHT -> "<mark>"; SpanKind.COLOR -> "<span class=\"c-${esc(s.value.orEmpty())}\">"
        SpanKind.URL -> "<a href=\"${esc(s.value.orEmpty())}\">"; SpanKind.NOTE_LINK -> "<a>"
        SpanKind.MATH -> ""
    }

    private fun close(s: Span) = when (s.kind) {
        SpanKind.BOLD -> "</b>"; SpanKind.ITALIC -> "</i>"; SpanKind.UNDERLINE -> "</u>"; SpanKind.STRIKE -> "</s>"
        SpanKind.HIGHLIGHT -> "</mark>"; SpanKind.COLOR -> "</span>"; SpanKind.URL, SpanKind.NOTE_LINK -> "</a>"
        SpanKind.MATH -> ""
    }

    fun esc(s: String): String = buildString(s.length) {
        for (c in s) when (c) {
            '&' -> append("&amp;"); '<' -> append("&lt;"); '>' -> append("&gt;"); '"' -> append("&quot;")
            else -> append(c)
        }
    }
}
