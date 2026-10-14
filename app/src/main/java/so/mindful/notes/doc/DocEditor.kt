package so.mindful.notes.doc

/** Where the caret is: a block and a character offset in its text. */
data class Caret(val blockId: Long, val offset: Int)

/** ">>" was just typed at `[start, end)` of [blockId]: the screen opens the note picker. */
data class LinkTrigger(val blockId: Long, val start: Int, val end: Int)

/**
 * The outcome of an edit. [structural] means more changed than the one field the keyboard edited (a line was split,
 * joined, restyled or its text rewritten), so every field must be refreshed from [doc].
 */
data class EditResult(val doc: NoteDoc, val caret: Caret, val structural: Boolean = false, val linkTrigger: LinkTrigger? = null)

/**
 * The editing rules, as in the reference app (and Apple Notes, which it copies): Enter continues a list and ends it
 * on an empty item; Backspace at the start of a list item turns it back into text, then joins it with the line
 * above; "- ", "1. ", "[] ", "> " and "# " at the start of a line start a list, checklist, quote or heading; pasted
 * Markdown becomes formatted lines. Pure functions over [NoteDoc]; the screen only renders.
 */
object DocEditor {

    /**
     * The keyboard changed [blockId]'s text to [newText] with the caret at [caret]. [typing] is the style chosen on
     * the toolbar for new text (null: continue the surrounding style). [suggestion] is a math answer on offer at the
     * end of this line; Enter there keeps it instead of starting a new line.
     */
    fun edit(doc: NoteDoc, blockId: Long, newText: String, caret: Int, typing: Set<TypingStyle>? = null, suggestion: String? = null): EditResult {
        val idx = doc.indexOf(blockId)
        if (idx < 0) return EditResult(doc, Caret(blockId, 0))
        val b = doc.blocks[idx]
        val old = b.text
        if (old == newText) return EditResult(doc, Caret(blockId, caret.coerceIn(0, newText.length)))

        // Where the edit happened: the suffix may not reach before the caret, which settles "aa" vs "a" + "a".
        var suffix = 0
        val maxSuffix = minOf(old.length, newText.length - caret.coerceIn(0, newText.length))
        while (suffix < maxSuffix && old[old.length - 1 - suffix] == newText[newText.length - 1 - suffix]) suffix++
        var prefix = 0
        val maxPrefix = minOf(old.length, newText.length) - suffix
        while (prefix < maxPrefix && old[prefix] == newText[prefix]) prefix++
        val at = prefix
        val removed = old.length - suffix - prefix
        val inserted = newText.substring(prefix, newText.length - suffix)

        if ('\n' in inserted) {
            return if (inserted == "\n" && removed == 0) enter(doc, idx, at, suggestion)
            else paste(doc, idx, at, removed, inserted)
        }

        val spans = Spans.shift(b.spans, at, removed, inserted.length, typing, newText.length)
        val edited = b.copy(text = newText, spans = spans)
        shortcut(edited, at, inserted, removed)?.let { converted ->
            return EditResult(doc.replace(idx, converted), Caret(blockId, 0), structural = true)
        }
        val trigger = if (inserted == ">" && at >= 1 && newText.regionMatches(at - 1, ">>", 0, 2)) LinkTrigger(blockId, at - 1, at + 1) else null
        return EditResult(doc.replace(idx, edited), Caret(blockId, at + inserted.length), linkTrigger = trigger)
    }

    private val shortcuts = listOf(
        "- " to BlockType.BULLET, "* " to BlockType.BULLET, "• " to BlockType.BULLET, "– " to BlockType.DASHED,
        "[] " to BlockType.CHECK, "[ ] " to BlockType.CHECK, "> " to BlockType.QUOTE,
        "# " to BlockType.HEADING, "## " to BlockType.SUBHEADING,
    )
    private val numberShortcut = Regex("""^\d{1,3}[.)] """)

    /** A plain line whose start was just typed as "- ", "1. " … becomes that kind of line. */
    private fun shortcut(b: Block, at: Int, inserted: String, removed: Int): Block? {
        if (b.type != BlockType.BODY || inserted != " " || removed != 0) return null
        val head = b.text.substring(0, at + 1)
        val type = shortcuts.firstOrNull { it.first == head }?.second
            ?: if (numberShortcut.matches(head)) BlockType.NUMBERED else return null
        return b.copy(type = type, text = b.text.substring(head.length), spans = Spans.slice(b.spans, head.length, b.text.length))
    }

    private fun enter(doc: NoteDoc, idx: Int, at: Int, suggestion: String?): EditResult {
        val b = doc.blocks[idx]
        if (suggestion != null && at == b.text.length) {
            val answered = NoteMath.withAnswer(b, suggestion)
            return EditResult(doc.replace(idx, answered), Caret(b.id, answered.text.length), structural = true)
        }
        // Enter on an empty list item, quote or code line ends it: first un-nest, then back to plain text.
        if (b.text.isEmpty() && (b.type.canIndent || b.type == BlockType.MONO)) {
            val ended = if (b.type.canIndent && b.indent > 0) b.copy(indent = b.indent - 1) else b.copy(type = BlockType.BODY, indent = 0, checked = false)
            return EditResult(doc.replace(idx, ended), Caret(b.id, 0), structural = true)
        }
        val nextType = if (b.type.isHeading) BlockType.BODY else b.type
        val id = doc.nextId()
        if (at == 0 && b.text.isNotEmpty()) {
            // At the start of a line: an empty line opens above it, and the caret stays with the text.
            val above = Block(id, nextType, indent = if (nextType.canIndent) b.indent else 0)
            return EditResult(doc.copy(blocks = doc.blocks.toMutableList().apply { add(idx, above) }), Caret(b.id, 0), structural = true)
        }
        val left = b.copy(text = b.text.substring(0, at), spans = Spans.slice(b.spans, 0, at).filterNot { it.kind == SpanKind.MATH && it.end == at && at < b.text.length })
        val right = Block(
            id = id,
            type = nextType,
            text = b.text.substring(at),
            spans = Spans.slice(b.spans, at, b.text.length),
            indent = if (nextType.canIndent) b.indent else 0,
        )
        val blocks = doc.blocks.toMutableList().apply { set(idx, left); add(idx + 1, right) }
        return EditResult(doc.copy(blocks = blocks), Caret(id, 0), structural = true)
    }

    private fun paste(doc: NoteDoc, idx: Int, at: Int, removed: Int, inserted: String): EditResult {
        val b = doc.blocks[idx]
        val before = b.text.substring(0, at)
        val after = b.text.substring(at + removed)
        val beforeSpans = Spans.slice(b.spans, 0, at)
        val afterSpans = Spans.slice(b.spans, at + removed, b.text.length)
        val lines = Markdown.parse(inserted).ifEmpty { listOf(Markdown.Line(BlockType.BODY, "", emptyList())) }
        var nextId = doc.nextId()
        val made = ArrayList<Block>()
        lines.forEachIndexed { i, line ->
            made += if (i == 0) {
                val adopt = before.isEmpty() && b.type == BlockType.BODY
                b.copy(
                    type = if (adopt) line.type else b.type,
                    indent = if (adopt) line.indent else b.indent,
                    checked = if (adopt) line.checked else b.checked,
                    text = before + line.text,
                    spans = Spans.concat(beforeSpans, before.length, line.spans),
                )
            } else {
                Block(nextId++, line.type, line.text, line.spans, line.indent, line.checked)
            }
        }
        val last = made.last()
        val caretOffset = last.text.length
        made[made.lastIndex] = last.copy(text = last.text + after, spans = Spans.concat(last.spans, last.text.length, afterSpans))
        val blocks = doc.blocks.toMutableList().apply { removeAt(idx); addAll(idx, made) }
        return EditResult(doc.copy(blocks = blocks), Caret(made.last().id, caretOffset), structural = true)
    }

    /**
     * Backspace with the caret at the very start of [blockId]: un-nest, then turn a list item, quote or code line
     * into plain text, then join the line with the one above (removing a divider in between).
     */
    fun backspaceAtStart(doc: NoteDoc, blockId: Long): EditResult {
        val idx = doc.indexOf(blockId)
        val b = doc.blocks.getOrNull(idx) ?: return EditResult(doc, Caret(blockId, 0))
        if (b.type.canIndent && b.indent > 0) return EditResult(doc.replace(idx, b.copy(indent = b.indent - 1)), Caret(b.id, 0), structural = true)
        if (b.type.canIndent || b.type == BlockType.MONO) {
            return EditResult(doc.replace(idx, b.copy(type = BlockType.BODY, checked = false)), Caret(b.id, 0), structural = true)
        }
        if (idx == 0) return EditResult(doc, Caret(b.id, 0))
        val prev = doc.blocks[idx - 1]
        return when {
            prev.type == BlockType.DIVIDER ->
                EditResult(doc.copy(blocks = doc.blocks.toMutableList().apply { removeAt(idx - 1) }), Caret(b.id, 0), structural = true)
            !prev.type.isText -> {
                // An attachment above: an empty line goes away and the caret moves above the attachment.
                if (b.text.isNotEmpty()) return EditResult(doc, Caret(b.id, 0))
                val above = doc.blocks.subList(0, idx - 1).lastOrNull { it.type.isText }
                    ?: return EditResult(doc, Caret(b.id, 0))
                val blocks = doc.blocks.toMutableList().apply { removeAt(idx) }
                EditResult(normalize(doc.copy(blocks = blocks)), Caret(above.id, above.text.length), structural = true)
            }
            else -> {
                // The joined line looks like the line above but keeps this line's id: its field stays focused, so
                // the keyboard isn't restarted and a held Backspace keeps deleting into the line above.
                val joined = prev.copy(id = b.id, text = prev.text + b.text, spans = Spans.concat(prev.spans, prev.text.length, b.spans))
                val blocks = doc.blocks.toMutableList().apply { set(idx - 1, joined); removeAt(idx) }
                EditResult(doc.copy(blocks = blocks), Caret(b.id, prev.text.length), structural = true)
            }
        }
    }

    /** Title / Heading / Subheading / Body / Monostyled for the given lines (lists and quotes become that style too). */
    fun setStyle(doc: NoteDoc, ids: Collection<Long>, type: BlockType): NoteDoc = doc.mapBlocks(ids) {
        it.copy(type = type, indent = if (type.canIndent) it.indent else 0, checked = if (type == BlockType.CHECK) it.checked else false)
    }

    /** The list buttons: on for all given lines, or off (back to text) when they all already are that list. */
    fun toggleList(doc: NoteDoc, ids: Collection<Long>, type: BlockType): NoteDoc {
        val text = doc.blocks.filter { it.id in ids && it.type.isText }
        val allSet = text.isNotEmpty() && text.all { it.type == type }
        return setStyle(doc, text.map { it.id }, if (allSet) BlockType.BODY else type)
    }

    /** Nest (+1) or lift (−1) list items and quotes. */
    fun indent(doc: NoteDoc, ids: Collection<Long>, delta: Int): NoteDoc = doc.mapBlocks(ids) {
        if (it.type.canIndent) it.copy(indent = (it.indent + delta).coerceIn(0, NoteDoc.MAX_INDENT)) else it
    }

    /**
     * Ticks or unticks a checklist item. With [sortChecked] ("Sort Checked Items: Automatically") a ticked item moves
     * below the unticked ones of its checklist, and an unticked one moves back up above the ticked ones.
     */
    fun toggleChecked(doc: NoteDoc, blockId: Long, sortChecked: Boolean): NoteDoc {
        val idx = doc.indexOf(blockId)
        val b = doc.blocks.getOrNull(idx)?.takeIf { it.type == BlockType.CHECK } ?: return doc
        val flipped = b.copy(checked = !b.checked)
        val blocks = doc.blocks.toMutableList().apply { set(idx, flipped) }
        if (!sortChecked) return doc.copy(blocks = blocks)
        var first = idx
        while (first > 0 && blocks[first - 1].type == BlockType.CHECK) first--
        var last = idx
        while (last < blocks.lastIndex && blocks[last + 1].type == BlockType.CHECK) last++
        blocks.removeAt(idx)
        last--
        val target = if (flipped.checked) last + 1
        else (first..last).firstOrNull { blocks[it].checked } ?: (last + 1)
        blocks.add(target, flipped)
        return doc.copy(blocks = blocks)
    }

    /**
     * "Sort Checked Items: Automatically" for items ticked before it was turned on: in every checklist, ticked items
     * go below the unticked ones, each group keeping its order. Returns the same instance when nothing moves.
     */
    fun sortCheckedRuns(doc: NoteDoc): NoteDoc {
        val out = ArrayList<Block>(doc.blocks.size)
        var i = 0
        while (i < doc.blocks.size) {
            if (doc.blocks[i].type != BlockType.CHECK) { out += doc.blocks[i]; i++; continue }
            val end = (i until doc.blocks.size).firstOrNull { doc.blocks[it].type != BlockType.CHECK } ?: doc.blocks.size
            val run = doc.blocks.subList(i, end)
            out += run.filter { !it.checked } + run.filter { it.checked }
            i = end
        }
        return if (out == doc.blocks) doc else doc.copy(blocks = out)
    }

    /** Bold, italic, underline, strikethrough and highlight on/off over a selection in one line. */
    fun toggleSpan(doc: NoteDoc, blockId: Long, start: Int, end: Int, kind: SpanKind): NoteDoc {
        val idx = doc.indexOf(blockId)
        val b = doc.blocks.getOrNull(idx) ?: return doc
        if (end <= start) return doc
        return doc.replace(idx, b.copy(spans = Spans.toggle(b.spans, start, end, kind, b.text.length)))
    }

    /** Text colour (a palette key) over a selection; null clears it. */
    fun setColor(doc: NoteDoc, blockId: Long, start: Int, end: Int, color: String?): NoteDoc {
        val idx = doc.indexOf(blockId)
        val b = doc.blocks.getOrNull(idx) ?: return doc
        if (end <= start) return doc
        return doc.replace(idx, b.copy(spans = Spans.set(b.spans, start, end, SpanKind.COLOR, color, b.text.length)))
    }

    /**
     * Replaces `[start, end)` of a line with [text]. The new text keeps the replaced text's style, plus [extra]
     * spans relative to it (a link). Used by Find & Replace and when a link is inserted.
     */
    fun replaceText(doc: NoteDoc, blockId: Long, start: Int, end: Int, text: String, extra: List<Span> = emptyList(), plain: Boolean = false): EditResult {
        val idx = doc.indexOf(blockId)
        val b = doc.blocks.getOrNull(idx) ?: return EditResult(doc, Caret(blockId, 0))
        val s = start.coerceIn(0, b.text.length)
        val e = end.coerceIn(s, b.text.length)
        val newText = b.text.substring(0, s) + text + b.text.substring(e)
        val shifted = Spans.shift(b.spans, s, e - s, text.length, if (plain) emptySet() else null, newText.length)
        val withExtra = Spans.normalize(shifted + extra.map { it.copy(start = it.start + s, end = it.end + s) }, newText.length)
        return EditResult(doc.replace(idx, b.copy(text = newText, spans = withExtra)), Caret(b.id, s + text.length), structural = true)
    }

    /**
     * Puts [blocks] (a divider, a picture, a recording) at the caret: the line is split there, and a text line
     * always follows so writing can go on below.
     */
    fun insertBlocks(doc: NoteDoc, caret: Caret?, blocks: List<Block>): EditResult {
        var nextId = doc.nextId()
        val fresh = blocks.map { it.copy(id = nextId++) }
        val idx = caret?.let { doc.indexOf(it.blockId) } ?: -1
        val list = doc.blocks.toMutableList()
        val target = list.getOrNull(idx)
        if (target == null || !target.type.isText) {
            val at = if (idx < 0) list.size else idx + 1
            list.addAll(at, fresh)
            val trailing = Block(nextId, BlockType.BODY)
            list.add(at + fresh.size, trailing)
            return EditResult(normalize(doc.copy(blocks = list)), Caret(trailing.id, 0), structural = true)
        }
        val offset = caret!!.offset.coerceIn(0, target.text.length)
        if (offset == 0 && (target.text.isNotEmpty() || target.type == BlockType.BODY)) {
            // Before the line (an empty plain line becomes the line after the attachment).
            list.addAll(idx, fresh)
            return EditResult(normalize(doc.copy(blocks = list)), Caret(target.id, 0), structural = true)
        }
        val left = target.copy(text = target.text.substring(0, offset), spans = Spans.slice(target.spans, 0, offset))
        val rightType = if (offset < target.text.length) (if (target.type.isHeading) BlockType.BODY else target.type) else BlockType.BODY
        val right = Block(
            nextId, rightType, target.text.substring(offset), Spans.slice(target.spans, offset, target.text.length),
            indent = if (rightType.canIndent) target.indent else 0,
        )
        list[idx] = left
        list.addAll(idx + 1, fresh + right)
        return EditResult(normalize(doc.copy(blocks = list)), Caret(right.id, 0), structural = true)
    }

    fun removeBlock(doc: NoteDoc, blockId: Long): NoteDoc = normalize(doc.copy(blocks = doc.blocks.filterNot { it.id == blockId }))

    /** Moves an attachment (or any line) up or down by [by] lines. */
    fun moveBlock(doc: NoteDoc, blockId: Long, by: Int): NoteDoc {
        val idx = doc.indexOf(blockId)
        if (idx < 0) return doc
        val to = (idx + by).coerceIn(0, doc.blocks.lastIndex)
        if (to == idx) return doc
        val list = doc.blocks.toMutableList()
        list.add(to, list.removeAt(idx))
        return normalize(doc.copy(blocks = list))
    }

    fun updateBlock(doc: NoteDoc, blockId: Long, change: (Block) -> Block): NoteDoc {
        val idx = doc.indexOf(blockId)
        return if (idx < 0) doc else doc.replace(idx, change(doc.blocks[idx]))
    }

    /** There is always a text line to type in, and one after the last attachment. */
    fun normalize(doc: NoteDoc): NoteDoc {
        if (doc.blocks.lastOrNull()?.type?.isText == true) return doc
        return doc.copy(blocks = doc.blocks + Block(doc.nextId(), BlockType.BODY))
    }

    private fun NoteDoc.replace(idx: Int, b: Block) = copy(blocks = blocks.toMutableList().apply { set(idx, b) })

    private fun NoteDoc.mapBlocks(ids: Collection<Long>, f: (Block) -> Block) =
        copy(blocks = blocks.map { if (it.id in ids && it.type.isText) f(it) else it })
}

/** Undo and Redo over whole snapshots (notes are small); a burst of typing is one step. */
class History<T>(private val limit: Int = 200) {
    private val undo = ArrayDeque<T>()
    private val redo = ArrayDeque<T>()

    val canUndo: Boolean get() = undo.isNotEmpty()
    val canRedo: Boolean get() = redo.isNotEmpty()

    /** Call with the state from just before a change. */
    fun record(before: T) {
        undo.addLast(before)
        if (undo.size > limit) undo.removeFirst()
        redo.clear()
    }

    fun undo(current: T): T? = undo.removeLastOrNull()?.also { redo.addLast(current) }
    fun redo(current: T): T? = redo.removeLastOrNull()?.also { undo.addLast(current) }
}
