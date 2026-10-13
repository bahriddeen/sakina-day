package so.mindful.notes.doc

import kotlinx.serialization.Serializable

/**
 * A note is a list of blocks, one per line or attachment, like the reference app's editor: the first text block is
 * the title. Text blocks carry inline [Span]s; attachments point at a file by [Attachment.id].
 */
@Serializable
enum class BlockType {
    TITLE, HEADING, SUBHEADING, BODY, MONO, BULLET, DASHED, NUMBERED, CHECK, QUOTE, DIVIDER, IMAGE, AUDIO;

    val isText: Boolean get() = this != DIVIDER && this != IMAGE && this != AUDIO
    val isList: Boolean get() = this == BULLET || this == DASHED || this == NUMBERED || this == CHECK
    val isHeading: Boolean get() = this == TITLE || this == HEADING || this == SUBHEADING
    /** Can be nested with indent (lists, checklists and quotes). */
    val canIndent: Boolean get() = isList || this == QUOTE
}

/**
 * Inline formatting over `[start, end)` of a block's text. Styles (bold … colour) grow as you type at their end;
 * links and math results don't.
 */
@Serializable
enum class SpanKind {
    BOLD, ITALIC, UNDERLINE, STRIKE, HIGHLIGHT, COLOR,
    /** [Span.value] is the linked note's id. */
    NOTE_LINK,
    /** [Span.value] is the web address. */
    URL,
    /** A result written by Math Results; recalculated when the sum above it changes. */
    MATH;

    val isStyle: Boolean get() = ordinal <= COLOR.ordinal
}

@Serializable
data class Span(val start: Int, val end: Int, val kind: SpanKind, val value: String? = null)

@Serializable
enum class AttachmentKind { IMAGE, AUDIO }

/** A file in the notes attachment folder named by [id]; recordings have a [name] and [durationMs]. */
@Serializable
data class Attachment(
    val id: String,
    val kind: AttachmentKind,
    val name: String? = null,
    val durationMs: Long = 0,
    val width: Int = 0,
    val height: Int = 0,
)

@Serializable
data class Block(
    val id: Long,
    val type: BlockType = BlockType.BODY,
    val text: String = "",
    val spans: List<Span> = emptyList(),
    val indent: Int = 0,
    val checked: Boolean = false,
    val attachment: Attachment? = null,
)

@Serializable
data class NoteDoc(val blocks: List<Block> = emptyList()) {
    fun nextId(): Long = (blocks.maxOfOrNull { it.id } ?: 0) + 1
    fun indexOf(id: Long): Int = blocks.indexOfFirst { it.id == id }
    fun block(id: Long): Block? = blocks.firstOrNull { it.id == id }

    val attachments: List<Attachment> get() = blocks.mapNotNull { it.attachment }

    /** Nothing written and nothing attached: a new note left like this is discarded. */
    val isBlank: Boolean get() = blocks.all { it.type.isText && it.text.isBlank() }

    companion object {
        const val MAX_INDENT = 4

        /** A new note: one empty line in the style chosen in settings ("Notes start with"). */
        fun empty(startWith: BlockType = BlockType.TITLE) = NoteDoc(listOf(Block(1, startWith)))

        fun ofText(text: String, startWith: BlockType = BlockType.TITLE): NoteDoc {
            val lines = text.split('\n')
            return NoteDoc(lines.mapIndexed { i, l -> Block(i + 1L, if (i == 0) startWith else BlockType.BODY, l) })
        }
    }
}

/** Shown in lists: the first line, the next line, and the first picture. */
data class NoteSummary(val title: String, val preview: String, val thumb: String?, val plain: String)

object NoteText {
    const val TITLE_MAX = 120
    const val PREVIEW_MAX = 160

    fun summary(doc: NoteDoc): NoteSummary {
        val lines = doc.blocks.filter { it.type.isText && it.text.isNotBlank() }.map { it.text.trim() }
        return NoteSummary(
            title = lines.firstOrNull()?.take(TITLE_MAX).orEmpty(),
            preview = lines.drop(1).firstOrNull()?.take(PREVIEW_MAX).orEmpty(),
            thumb = doc.blocks.firstOrNull { it.attachment?.kind == AttachmentKind.IMAGE }?.attachment?.id,
            plain = plain(doc),
        )
    }

    /** Readable plain text, used for search and "Share Note": list markers and checkboxes in front. */
    fun plain(doc: NoteDoc): String {
        val numbers = listNumbers(doc)
        return doc.blocks.mapNotNull { b ->
            val pad = "    ".repeat(b.indent)
            when (b.type) {
                BlockType.BULLET -> "$pad• ${b.text}"
                BlockType.DASHED -> "$pad- ${b.text}"
                BlockType.NUMBERED -> "$pad${numbers[b.id]}. ${b.text}"
                BlockType.CHECK -> "$pad${if (b.checked) "✓" else "○"} ${b.text}"
                BlockType.QUOTE -> "$pad| ${b.text}"
                BlockType.DIVIDER -> "———"
                BlockType.IMAGE, BlockType.AUDIO -> b.attachment?.name
                else -> b.text
            }
        }.joinToString("\n").trimEnd()
    }

    /** The number shown before each numbered item: counting restarts after any other line at the same depth. */
    fun listNumbers(doc: NoteDoc): Map<Long, Int> {
        val out = HashMap<Long, Int>()
        val counters = IntArray(NoteDoc.MAX_INDENT + 2)
        for (b in doc.blocks) {
            if (b.type == BlockType.NUMBERED) {
                val level = b.indent.coerceIn(0, NoteDoc.MAX_INDENT)
                counters[level] += 1
                for (deeper in level + 1 until counters.size) counters[deeper] = 0
                out[b.id] = counters[level]
            } else {
                val level = if (b.type.canIndent) b.indent.coerceIn(0, NoteDoc.MAX_INDENT) else 0
                for (l in level until counters.size) counters[l] = 0
            }
        }
        return out
    }
}
