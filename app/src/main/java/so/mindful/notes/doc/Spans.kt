package so.mindful.notes.doc

/** A style chosen on the toolbar while nothing is selected; applies to the next typed text. */
data class TypingStyle(val kind: SpanKind, val value: String? = null)

/** Keeping inline spans in step with edits, and applying or removing styles over a range. */
object Spans {

    /**
     * Moves [spans] for an edit that replaced `[at, at + removed)` with [inserted] characters. Text typed right
     * after a style continues it (bold stays bold), unless [typing] says what the new text should look like.
     * Editing inside a math result drops the result's mark, so it's no longer recalculated over the user's text.
     */
    fun shift(spans: List<Span>, at: Int, removed: Int, inserted: Int, typing: Set<TypingStyle>?, newLength: Int): List<Span> {
        val delta = inserted - removed
        val editEnd = at + removed
        val out = ArrayList<Span>(spans.size + 2)
        for (sp in spans) {
            val s = sp.start
            val e = sp.end
            val touchesInside = if (removed > 0) s < editEnd && e > at else at > s && at < e
            if (sp.kind == SpanKind.MATH && touchesInside) continue
            // New text takes the style of the first replaced character, or of the character it follows.
            val coversInsert = typing == null && sp.kind.isStyle && inserted > 0 &&
                (if (removed > 0) s <= at && at < e else s < at && at <= e)
            val start = when {
                s < at -> s
                s < editEnd -> if (coversInsert) at else at + inserted
                else -> s + delta
            }
            val end = when {
                e <= at -> if (coversInsert) at + inserted else e
                e <= editEnd -> if (coversInsert) at + inserted else at
                else -> e + delta
            }
            if (end > start) out += sp.copy(start = start, end = end)
        }
        if (typing != null && inserted > 0) {
            // Exactly the chosen styles, even when typing inside a span of another.
            var cut: List<Span> = out
            for (k in SpanKind.entries) if (k.isStyle) cut = remove(cut, at, at + inserted, k)
            return normalize(cut + typing.map { Span(at, at + inserted, it.kind, it.value) }, newLength)
        }
        return normalize(out, newLength)
    }

    /** Clamps to the text, drops empty spans, and merges touching spans of the same style. */
    fun normalize(spans: List<Span>, length: Int): List<Span> {
        val clamped = spans.mapNotNull { s ->
            val a = s.start.coerceIn(0, length)
            val b = s.end.coerceIn(0, length)
            if (b > a) s.copy(start = a, end = b) else null
        }
        val (styles, others) = clamped.partition { it.kind.isStyle }
        val merged = ArrayList<Span>()
        for ((_, group) in styles.groupBy { it.kind to it.value }) {
            var cur: Span? = null
            for (s in group.sortedBy { it.start }) {
                cur = when {
                    cur == null -> s
                    s.start <= cur.end -> cur.copy(end = maxOf(cur.end, s.end))
                    else -> { merged += cur; s }
                }
            }
            cur?.let { merged += it }
        }
        return (merged + others).sortedWith(compareBy({ it.start }, { it.kind.ordinal }, { it.end }))
    }

    /** Removes [kind] (any value) from `[start, end)`, splitting spans that reach outside it. */
    fun remove(spans: List<Span>, start: Int, end: Int, kind: SpanKind): List<Span> = spans.flatMap { s ->
        if (s.kind != kind || s.end <= start || s.start >= end) listOf(s)
        else listOfNotNull(
            if (s.start < start) s.copy(end = start) else null,
            if (s.end > end) s.copy(start = end) else null,
        )
    }

    /** True when every character of `[start, end)` has [kind] (with [value], when given). */
    fun covers(spans: List<Span>, start: Int, end: Int, kind: SpanKind, value: String? = null): Boolean {
        if (end <= start) return false
        var pos = start
        for (s in spans.filter { it.kind == kind && (value == null || it.value == value) }.sortedBy { it.start }) {
            if (s.start > pos) break
            if (s.end > pos) pos = s.end
            if (pos >= end) return true
        }
        return pos >= end
    }

    /** Bold, italic … on: off when the whole range already has it, otherwise on for the whole range. */
    fun toggle(spans: List<Span>, start: Int, end: Int, kind: SpanKind, length: Int): List<Span> =
        if (covers(spans, start, end, kind)) normalize(remove(spans, start, end, kind), length)
        else normalize(spans + Span(start, end, kind), length)

    /** Sets (or with null, clears) a valued style such as [SpanKind.COLOR] over the range. */
    fun set(spans: List<Span>, start: Int, end: Int, kind: SpanKind, value: String?, length: Int): List<Span> {
        val cleared = remove(spans, start, end, kind)
        return normalize(if (value == null) cleared else cleared + Span(start, end, kind, value), length)
    }

    /** The spans inside `[from, to)`, moved so the slice starts at 0. */
    fun slice(spans: List<Span>, from: Int, to: Int): List<Span> = spans.mapNotNull { s ->
        val a = maxOf(s.start, from)
        val b = minOf(s.end, to)
        if (b > a) s.copy(start = a - from, end = b - from) else null
    }

    /** Spans of two texts joined end to end. */
    fun concat(first: List<Span>, firstLength: Int, second: List<Span>): List<Span> =
        normalize(first + second.map { it.copy(start = it.start + firstLength, end = it.end + firstLength) }, Int.MAX_VALUE)

    /** Styles in effect at a caret: those of the character before it (or after it, at the very start). */
    fun stylesAt(spans: List<Span>, offset: Int): Set<TypingStyle> {
        val probe = if (offset > 0) offset - 1 else 0
        return spans.filter { it.kind.isStyle && probe >= it.start && probe < it.end }.map { TypingStyle(it.kind, it.value) }.toSet()
    }

    /** The link (note or web) the caret is in or touching, if any. */
    fun linkAt(spans: List<Span>, offset: Int): Span? =
        spans.firstOrNull { (it.kind == SpanKind.NOTE_LINK || it.kind == SpanKind.URL) && offset >= it.start && offset <= it.end }
}
