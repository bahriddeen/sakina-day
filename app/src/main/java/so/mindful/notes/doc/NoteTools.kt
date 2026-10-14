package so.mindful.notes.doc

/** One hit of Find in Note. */
data class Match(val blockId: Long, val start: Int, val end: Int)

/** Find & Replace inside one note, with Match Case and Whole Words. */
object Find {
    fun matches(doc: NoteDoc, query: String, matchCase: Boolean, wholeWords: Boolean): List<Match> {
        if (query.isEmpty()) return emptyList()
        val out = ArrayList<Match>()
        for (b in doc.blocks) {
            if (!b.type.isText) continue
            var from = 0
            while (true) {
                val i = b.text.indexOf(query, from, ignoreCase = !matchCase)
                if (i < 0) break
                val end = i + query.length
                val whole = !wholeWords || ((i == 0 || !b.text[i - 1].isLetterOrDigit()) && (end == b.text.length || !b.text[end].isLetterOrDigit()))
                if (whole) out += Match(b.id, i, end)
                from = i + maxOf(1, query.length)
            }
        }
        return out
    }

    fun replace(doc: NoteDoc, match: Match, with: String): NoteDoc =
        DocEditor.replaceText(doc, match.blockId, match.start, match.end, with).doc

    /** Replaces every hit, last first so earlier offsets stay valid. */
    fun replaceAll(doc: NoteDoc, query: String, with: String, matchCase: Boolean, wholeWords: Boolean): Pair<NoteDoc, Int> {
        val hits = matches(doc, query, matchCase, wholeWords)
        var d = doc
        for (m in hits.asReversed()) d = replace(d, m, with)
        return d to hits.size
    }
}

/**
 * Note Overview ("Summarize"): counts, open and done tasks, headings as key points, links and attachments. Runs on
 * the phone like the reference app's, without guessing at "decisions" or "contacts".
 */
data class NoteOverview(
    val words: Int,
    val characters: Int,
    val readMinutes: Int,
    val openTasks: List<String>,
    val doneTasks: Int,
    val keyPoints: List<String>,
    val links: List<String>,
    val images: Int,
    val recordings: Int,
) {
    val isEmpty: Boolean get() = words < 3 && images == 0 && recordings == 0

    companion object {
        private val urlRe = Regex("""https?://\S+""")

        fun of(doc: NoteDoc): NoteOverview {
            val text = doc.blocks.filter { it.type.isText }
            val words = text.sumOf { b -> b.text.split(Regex("\\s+")).count { it.any(Char::isLetterOrDigit) } }
            val links = text.flatMap { b ->
                b.spans.filter { it.kind == SpanKind.URL || it.kind == SpanKind.NOTE_LINK }.map { b.text.substring(it.start, it.end) } +
                    urlRe.findAll(b.text).map { it.value }.toList()
            }.distinct()
            return NoteOverview(
                words = words,
                characters = text.sumOf { it.text.length },
                readMinutes = maxOf(1, (words + 199) / 200),
                openTasks = text.filter { it.type == BlockType.CHECK && !it.checked && it.text.isNotBlank() }.map { it.text },
                doneTasks = text.count { it.type == BlockType.CHECK && it.checked },
                keyPoints = text.drop(1).filter { (it.type.isHeading || it.spans.any { s -> s.kind == SpanKind.HIGHLIGHT }) && it.text.isNotBlank() }
                    .map { it.text },
                links = links,
                images = doc.attachments.count { it.kind == AttachmentKind.IMAGE },
                recordings = doc.attachments.count { it.kind == AttachmentKind.AUDIO },
            )
        }
    }
}
