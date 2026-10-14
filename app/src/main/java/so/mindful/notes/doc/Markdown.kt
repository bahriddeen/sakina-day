package so.mindful.notes.doc

/**
 * Markdown in and out: "Copy Markdown" / share, and pasting Markdown into a note. Headings map to the three heading
 * styles, `- `/`* ` to bullets, `+ ` to dashes, `1. ` to numbers, `- [ ]` to checklists, `>` to quotes, fences to
 * monostyled lines and `---` to a divider. Inline: bold, italic, strikethrough, `==highlight==`, `<u>underline</u>`
 * and `[text](url)` links.
 */
object Markdown {

    /** One parsed line, before it gets a block id. */
    data class Line(val type: BlockType, val text: String, val spans: List<Span>, val indent: Int = 0, val checked: Boolean = false)

    private val checkRe = Regex("""^[-*+]\s+\[([ xX])]\s?(.*)$""")
    private val bulletRe = Regex("""^([-*+])\s+(.*)$""")
    private val numberRe = Regex("""^\d{1,9}[.)]\s+(.*)$""")
    private val headingRe = Regex("""^(#{1,6})\s+(.*)$""")
    private val dividerRe = Regex("""^(?:-{3,}|\*{3,}|_{3,})$""")

    fun parse(markdown: String): List<Line> {
        val raw = markdown.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val unit = raw.mapNotNull { l -> leadingSpaces(l).takeIf { it > 0 && l.isNotBlank() } }.minOrNull()?.coerceAtLeast(2) ?: 4
        val out = ArrayList<Line>()
        var inFence = false
        for (line in raw) {
            if (line.trimStart().startsWith("```")) { inFence = !inFence; continue }
            if (inFence) { out += Line(BlockType.MONO, line, emptyList()); continue }
            out += parseLine(line, unit)
        }
        return out
    }

    /** A single line; [indentUnit] is how many spaces make one level of nesting. */
    fun parseLine(line: String, indentUnit: Int = 4): Line {
        val level = (leadingSpaces(line) / indentUnit).coerceIn(0, NoteDoc.MAX_INDENT)
        val t = line.trim()
        checkRe.matchEntire(t)?.let { m ->
            val (text, spans) = inline(m.groupValues[2])
            return Line(BlockType.CHECK, text, spans, level, checked = m.groupValues[1].isNotBlank())
        }
        if (dividerRe.matches(t)) return Line(BlockType.DIVIDER, "", emptyList())
        headingRe.matchEntire(t)?.let { m ->
            val type = when (m.groupValues[1].length) { 1 -> BlockType.TITLE; 2 -> BlockType.HEADING; else -> BlockType.SUBHEADING }
            val (text, spans) = inline(m.groupValues[2])
            return Line(type, text, spans)
        }
        bulletRe.matchEntire(t)?.let { m ->
            val (text, spans) = inline(m.groupValues[2])
            return Line(if (m.groupValues[1] == "+") BlockType.DASHED else BlockType.BULLET, text, spans, level)
        }
        numberRe.matchEntire(t)?.let { m ->
            val (text, spans) = inline(m.groupValues[1])
            return Line(BlockType.NUMBERED, text, spans, level)
        }
        if (t.startsWith(">")) {
            val (text, spans) = inline(t.removePrefix(">").trimStart())
            return Line(BlockType.QUOTE, text, spans)
        }
        val (text, spans) = inline(line.trimEnd())
        return Line(BlockType.BODY, text, spans)
    }

    private fun leadingSpaces(l: String): Int {
        var n = 0
        for (c in l) { if (c == ' ') n++ else if (c == '\t') n += 4 else break }
        return n
    }

    private class Rule(val re: Regex, val kind: SpanKind?, val also: SpanKind? = null)

    private val rules = listOf(
        Rule(Regex("""\*\*\*(?=\S)(.+?)(?<=\S)\*\*\*(?!\*)"""), SpanKind.BOLD, also = SpanKind.ITALIC),
        Rule(Regex("""\*\*(?=\S)(.+?)(?<=\S)\*\*"""), SpanKind.BOLD),
        Rule(Regex("""__(?=\S)(.+?)(?<=\S)__"""), SpanKind.BOLD),
        Rule(Regex("""~~(?=\S)(.+?)(?<=\S)~~"""), SpanKind.STRIKE),
        Rule(Regex("""==(?=\S)(.+?)(?<=\S)=="""), SpanKind.HIGHLIGHT),
        Rule(Regex("""<u>(.+?)</u>"""), SpanKind.UNDERLINE),
        Rule(Regex("""\[([^\]]+)]\((\S+?)\)"""), SpanKind.URL),
        Rule(Regex("""(?<!\*)\*(?=\S)(.+?)(?<=\S)\*(?!\*)"""), SpanKind.ITALIC),
        Rule(Regex("""(?<![\w_])_(?=\S)(.+?)(?<=\S)_(?![\w_])"""), SpanKind.ITALIC),
        Rule(Regex("""`([^`]+)`"""), null),
    )

    /** Inline Markdown to plain text plus spans; nested markers (`***both***`) work. */
    fun inline(src: String): Pair<String, List<Span>> {
        val sb = StringBuilder()
        val spans = ArrayList<Span>()
        var pos = 0
        while (pos < src.length) {
            var best: Pair<Rule, MatchResult>? = null
            for (r in rules) {
                val m = r.re.find(src, pos) ?: continue
                if (best == null || m.range.first < best.second.range.first) best = r to m
            }
            if (best == null) break
            val (rule, m) = best
            sb.append(src, pos, m.range.first)
            val start = sb.length
            var content = m.groupValues[1]
            var end = m.range.last + 1
            // "**a *b***": the italic inside closes together with the bold, so the bold ends one star later.
            if (rule.kind == SpanKind.BOLD && rule.also == null && src.startsWith("**", m.range.first) &&
                content.count { it == '*' } % 2 == 1 && src.getOrNull(end) == '*'
            ) { content += "*"; end++ }
            if (rule.kind == null) {
                sb.append(content)
            } else {
                val (inner, innerSpans) = if (rule.kind == SpanKind.URL) content to emptyList() else inline(content)
                sb.append(inner)
                innerSpans.forEach { spans += it.copy(start = it.start + start, end = it.end + start) }
                spans += Span(start, sb.length, rule.kind, if (rule.kind == SpanKind.URL) m.groupValues[2] else null)
                rule.also?.let { spans += Span(start, sb.length, it) }
            }
            pos = end
        }
        sb.append(src, pos, src.length)
        return sb.toString() to Spans.normalize(spans, sb.length)
    }

    // ---- Export ----

    fun export(doc: NoteDoc): String {
        val numbers = NoteText.listNumbers(doc)
        val lines = ArrayList<String>()
        var inFence = false
        for (b in doc.blocks) {
            if (b.type == BlockType.MONO != inFence) { lines += "```"; inFence = !inFence }
            val pad = "    ".repeat(if (b.type.canIndent) b.indent else 0)
            val text = if (b.type == BlockType.MONO) b.text else inlineOut(b.text, b.spans)
            lines += when (b.type) {
                BlockType.TITLE -> "# $text"
                BlockType.HEADING -> "## $text"
                BlockType.SUBHEADING -> "### $text"
                BlockType.BULLET -> "$pad- $text"
                BlockType.DASHED -> "$pad+ $text"
                BlockType.NUMBERED -> "$pad${numbers[b.id]}. $text"
                BlockType.CHECK -> "$pad- [${if (b.checked) "x" else " "}] $text"
                BlockType.QUOTE -> "$pad> $text"
                BlockType.DIVIDER -> "---"
                BlockType.IMAGE -> "![${b.attachment?.name ?: "image"}](${b.attachment?.id ?: ""})"
                BlockType.AUDIO -> "[${b.attachment?.name ?: "audio"}](${b.attachment?.id ?: ""})"
                BlockType.BODY, BlockType.MONO -> text
            }
        }
        if (inFence) lines += "```"
        return lines.joinToString("\n").trimEnd()
    }

    private val order = listOf(SpanKind.URL, SpanKind.BOLD, SpanKind.ITALIC, SpanKind.STRIKE, SpanKind.HIGHLIGHT, SpanKind.UNDERLINE)

    private fun open(s: Span) = when (s.kind) {
        SpanKind.BOLD -> "**"; SpanKind.ITALIC -> "*"; SpanKind.STRIKE -> "~~"; SpanKind.HIGHLIGHT -> "=="
        SpanKind.UNDERLINE -> "<u>"; SpanKind.URL -> "["; else -> ""
    }

    private fun close(s: Span) = when (s.kind) {
        SpanKind.BOLD -> "**"; SpanKind.ITALIC -> "*"; SpanKind.STRIKE -> "~~"; SpanKind.HIGHLIGHT -> "=="
        SpanKind.UNDERLINE -> "</u>"; SpanKind.URL -> "](${s.value})"; else -> ""
    }

    /**
     * Spans back to markers, kept properly nested: a style is closed and reopened when another one ends inside it.
     * An italic reopened right after a closing star uses `_`, so the markers don't run together.
     */
    fun inlineOut(text: String, spans: List<Span>): String {
        val used = spans.filter { it.kind in order }
        if (used.isEmpty()) return text
        val cuts = (used.flatMap { listOf(it.start, it.end) } + 0 + text.length).filter { it in 0..text.length }.toSortedSet().toList()
        val sb = StringBuilder()
        val stack = ArrayList<Pair<Span, String>>()
        for (i in 0 until cuts.size - 1) {
            val a = cuts[i]
            val b = cuts[i + 1]
            val want = used.filter { it.start <= a && it.end >= b }.sortedWith(compareBy({ order.indexOf(it.kind) }, { it.start }))
            val keep = stack.indexOfFirst { it.first !in want }.let { if (it == -1) stack.size else it }
            while (stack.size > keep) { val (sp, mark) = stack.removeAt(stack.lastIndex); sb.append(close(sp, mark)) }
            for (s in want) if (stack.none { it.first == s }) {
                val mark = if (s.kind == SpanKind.ITALIC && sb.endsWith("*")) "_" else open(s)
                sb.append(mark)
                stack += s to mark
            }
            sb.append(text, a, b)
        }
        while (stack.isNotEmpty()) { val (sp, mark) = stack.removeAt(stack.lastIndex); sb.append(close(sp, mark)) }
        return sb.toString()
    }

    private fun close(s: Span, mark: String) = if (mark == "_") "_" else close(s)
}
