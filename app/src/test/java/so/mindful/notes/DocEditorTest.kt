package so.mindful.notes

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import so.mindful.notes.doc.Block
import so.mindful.notes.doc.BlockType
import so.mindful.notes.doc.Caret
import so.mindful.notes.doc.DocEditor
import so.mindful.notes.doc.History
import so.mindful.notes.doc.NoteDoc
import so.mindful.notes.doc.NoteText
import so.mindful.notes.doc.Span
import so.mindful.notes.doc.SpanKind
import so.mindful.notes.doc.Spans
import so.mindful.notes.doc.TypingStyle

class DocEditorTest {
    private fun doc(vararg blocks: Block) = NoteDoc(blocks.toList())
    private fun body(id: Long, text: String, type: BlockType = BlockType.BODY, spans: List<Span> = emptyList(), indent: Int = 0, checked: Boolean = false) =
        Block(id, type, text, spans, indent, checked)

    // ---- Spans while typing ----

    @Test fun typingAtTheEndOfBoldContinuesBold() {
        val d = doc(body(1, "Hi", spans = listOf(Span(0, 2, SpanKind.BOLD))))
        val r = DocEditor.edit(d, 1, "Hi!", 3)
        assertThat(r.doc.blocks[0].spans).containsExactly(Span(0, 3, SpanKind.BOLD))
    }

    @Test fun typingBeforeAStyleDoesNotTakeIt() {
        val d = doc(body(1, "bold", spans = listOf(Span(0, 4, SpanKind.BOLD))))
        val r = DocEditor.edit(d, 1, "a bold", 2)
        assertThat(r.doc.blocks[0].spans).containsExactly(Span(2, 6, SpanKind.BOLD))
    }

    @Test fun aStyleTurnedOffOnTheToolbarStopsAtTheCaret() {
        val d = doc(body(1, "bold", spans = listOf(Span(0, 4, SpanKind.BOLD))))
        val r = DocEditor.edit(d, 1, "bold x", 6, typing = emptySet())
        assertThat(r.doc.blocks[0].spans).containsExactly(Span(0, 4, SpanKind.BOLD))
    }

    @Test fun typingWithAChosenStyleInsideAnotherSplitsIt() {
        val d = doc(body(1, "abcd", spans = listOf(Span(0, 4, SpanKind.BOLD))))
        val r = DocEditor.edit(d, 1, "abXcd", 3, typing = setOf(TypingStyle(SpanKind.ITALIC)))
        assertThat(r.doc.blocks[0].spans).containsExactly(Span(0, 2, SpanKind.BOLD), Span(2, 3, SpanKind.ITALIC), Span(3, 5, SpanKind.BOLD))
    }

    @Test fun deletingShrinksSpansAndDropsEmptyOnes() {
        val d = doc(body(1, "one two", spans = listOf(Span(0, 3, SpanKind.BOLD), Span(4, 7, SpanKind.ITALIC))))
        val r = DocEditor.edit(d, 1, "one", 3)
        assertThat(r.doc.blocks[0].spans).containsExactly(Span(0, 3, SpanKind.BOLD))
    }

    @Test fun retypingOverABoldWordKeepsItBold() {
        val d = doc(body(1, "x bold y", spans = listOf(Span(2, 6, SpanKind.BOLD))))
        val r = DocEditor.edit(d, 1, "x new y", 5)
        assertThat(r.doc.blocks[0].spans).containsExactly(Span(2, 5, SpanKind.BOLD))
    }

    @Test fun repeatedLettersAreInsertedAtTheCaret() {
        val d = doc(body(1, "aa", spans = listOf(Span(0, 1, SpanKind.BOLD))))
        // Typing "a" after the first (bold) "a": the bold run grows, not the second letter.
        val r = DocEditor.edit(d, 1, "aaa", 2)
        assertThat(r.doc.blocks[0].spans).containsExactly(Span(0, 2, SpanKind.BOLD))
        assertThat(r.caret).isEqualTo(Caret(1, 2))
    }

    @Test fun linksDoNotGrowWhenTypingAfterThem() {
        val d = doc(body(1, "see Plan", spans = listOf(Span(4, 8, SpanKind.NOTE_LINK, "7"))))
        val r = DocEditor.edit(d, 1, "see Plan now", 12)
        assertThat(r.doc.blocks[0].spans).containsExactly(Span(4, 8, SpanKind.NOTE_LINK, "7"))
    }

    @Test fun toggleTurnsAStyleOnThenOff() {
        val on = Spans.toggle(emptyList(), 0, 4, SpanKind.BOLD, 10)
        assertThat(on).containsExactly(Span(0, 4, SpanKind.BOLD))
        assertThat(Spans.toggle(on, 1, 3, SpanKind.BOLD, 10)).containsExactly(Span(0, 1, SpanKind.BOLD), Span(3, 4, SpanKind.BOLD))
        // Partly bold → all bold.
        assertThat(Spans.toggle(on, 2, 8, SpanKind.BOLD, 10)).containsExactly(Span(0, 8, SpanKind.BOLD))
    }

    // ---- Enter ----

    @Test fun enterSplitsTheLineAndItsStyles() {
        val d = doc(body(1, "Hello world", spans = listOf(Span(0, 11, SpanKind.BOLD))))
        val r = DocEditor.edit(d, 1, "Hello\n world", 6)
        assertThat(r.doc.blocks.map { it.text }).containsExactly("Hello", " world").inOrder()
        assertThat(r.doc.blocks[1].spans).containsExactly(Span(0, 6, SpanKind.BOLD))
        assertThat(r.caret).isEqualTo(Caret(2, 0))
        assertThat(r.structural).isTrue()
    }

    @Test fun enterAfterATitleStartsPlainText() {
        val r = DocEditor.edit(doc(body(1, "Groceries", BlockType.TITLE)), 1, "Groceries\n", 10)
        assertThat(r.doc.blocks.map { it.type }).containsExactly(BlockType.TITLE, BlockType.BODY).inOrder()
    }

    @Test fun enterContinuesAListUntickedAndAtTheSameDepth() {
        val d = doc(body(1, "Milk", BlockType.CHECK, indent = 1, checked = true))
        val r = DocEditor.edit(d, 1, "Milk\n", 5)
        val next = r.doc.blocks[1]
        assertThat(next.type).isEqualTo(BlockType.CHECK)
        assertThat(next.indent).isEqualTo(1)
        assertThat(next.checked).isFalse()
    }

    @Test fun enterOnAnEmptyItemLiftsItThenEndsTheList() {
        val nested = doc(body(1, "", BlockType.BULLET, indent = 1))
        val lifted = DocEditor.edit(nested, 1, "\n", 1).doc
        assertThat(lifted.blocks.single().indent).isEqualTo(0)
        assertThat(lifted.blocks.single().type).isEqualTo(BlockType.BULLET)
        val ended = DocEditor.edit(lifted, 1, "\n", 1).doc
        assertThat(ended.blocks.single().type).isEqualTo(BlockType.BODY)
    }

    @Test fun enterAtTheStartOfALineOpensALineAbove() {
        val d = doc(body(1, "Task", BlockType.CHECK))
        val r = DocEditor.edit(d, 1, "\nTask", 1)
        assertThat(r.doc.blocks.map { it.text }).containsExactly("", "Task").inOrder()
        assertThat(r.doc.blocks[0].type).isEqualTo(BlockType.CHECK)
        assertThat(r.caret).isEqualTo(Caret(1, 0))
    }

    @Test fun enterKeepsAnOfferedMathAnswer() {
        val r = DocEditor.edit(doc(body(1, "2+3=")), 1, "2+3=\n", 5, suggestion = "5")
        assertThat(r.doc.blocks.single().text).isEqualTo("2+3=5")
        assertThat(r.doc.blocks.single().spans).containsExactly(Span(4, 5, SpanKind.MATH))
    }

    // ---- Backspace at the start ----

    @Test fun backspaceTurnsAnItemBackIntoTextThenJoinsLines() {
        val d = doc(body(1, "Shopping"), body(2, "Milk", BlockType.BULLET))
        val text = DocEditor.backspaceAtStart(d, 2).doc
        assertThat(text.blocks[1].type).isEqualTo(BlockType.BODY)
        val joined = DocEditor.backspaceAtStart(text, 2)
        assertThat(joined.doc.blocks.single().text).isEqualTo("ShoppingMilk")
        // The joined line keeps the id of the line the caret was in, so its field (and the keyboard) keeps focus
        // and a held Backspace carries on deleting into the line above.
        assertThat(joined.caret).isEqualTo(Caret(2, 8))
    }

    @Test fun joiningKeepsTheStyleOfTheLineAboveAndTheIdOfTheLineBelow() {
        val d = doc(body(1, "Trip", BlockType.TITLE), body(2, "plan"), body(3, "end"))
        val joined = DocEditor.backspaceAtStart(d, 2).doc
        assertThat(joined.blocks.map { it.id }).containsExactly(2L, 3L).inOrder()
        assertThat(joined.blocks[0].type).isEqualTo(BlockType.TITLE)
        assertThat(joined.blocks[0].text).isEqualTo("Tripplan")
    }

    @Test fun backspaceLiftsANestedItemFirst() {
        val d = doc(body(1, "a", BlockType.BULLET), body(2, "b", BlockType.BULLET, indent = 2))
        assertThat(DocEditor.backspaceAtStart(d, 2).doc.blocks[1].indent).isEqualTo(1)
    }

    @Test fun backspaceJoinsStylesOfBothLines() {
        val d = doc(body(1, "ab", spans = listOf(Span(0, 2, SpanKind.BOLD))), body(2, "cd", spans = listOf(Span(0, 2, SpanKind.ITALIC))))
        val joined = DocEditor.backspaceAtStart(d, 2).doc.blocks.single()
        assertThat(joined.spans).containsExactly(Span(0, 2, SpanKind.BOLD), Span(2, 4, SpanKind.ITALIC))
    }

    @Test fun backspaceRemovesADividerAbove() {
        val d = doc(body(1, "a"), Block(2, BlockType.DIVIDER), body(3, "b"))
        assertThat(DocEditor.backspaceAtStart(d, 3).doc.blocks.map { it.id }).containsExactly(1L, 3L).inOrder()
    }

    @Test fun backspaceOnTheFirstLineDoesNothing() {
        val d = doc(body(1, "Title", BlockType.TITLE))
        assertThat(DocEditor.backspaceAtStart(d, 1).doc).isEqualTo(d)
    }

    // ---- Shortcuts, paste, links ----

    @Test fun dashSpaceStartsABulletedList() {
        val r = DocEditor.edit(doc(body(1, "-")), 1, "- ", 2)
        assertThat(r.doc.blocks.single().type).isEqualTo(BlockType.BULLET)
        assertThat(r.doc.blocks.single().text).isEmpty()
        assertThat(r.caret).isEqualTo(Caret(1, 0))
    }

    @Test fun shortcutsForNumbersChecklistsAndQuotes() {
        assertThat(DocEditor.edit(doc(body(1, "1.")), 1, "1. ", 3).doc.blocks.single().type).isEqualTo(BlockType.NUMBERED)
        assertThat(DocEditor.edit(doc(body(1, "[]")), 1, "[] ", 3).doc.blocks.single().type).isEqualTo(BlockType.CHECK)
        assertThat(DocEditor.edit(doc(body(1, ">")), 1, "> ", 2).doc.blocks.single().type).isEqualTo(BlockType.QUOTE)
        // Only at the start of a plain line.
        assertThat(DocEditor.edit(doc(body(1, "a -")), 1, "a - ", 4).doc.blocks.single().type).isEqualTo(BlockType.BODY)
        assertThat(DocEditor.edit(doc(body(1, "-", BlockType.TITLE)), 1, "- ", 2).doc.blocks.single().type).isEqualTo(BlockType.TITLE)
    }

    @Test fun pastedMarkdownBecomesFormattedLines() {
        val r = DocEditor.edit(doc(body(1, "")), 1, "# Trip\n- [ ] Tickets\n- [x] **Hotel**\n\tsub", 0 + 38)
        val b = r.doc.blocks
        assertThat(b.map { it.type }).containsExactly(BlockType.TITLE, BlockType.CHECK, BlockType.CHECK, BlockType.BODY).inOrder()
        assertThat(b[1].text).isEqualTo("Tickets")
        assertThat(b[2].checked).isTrue()
        assertThat(b[2].spans).containsExactly(Span(0, 5, SpanKind.BOLD))
    }

    @Test fun pasteInTheMiddleKeepsTheRestOfTheLine() {
        val r = DocEditor.edit(doc(body(1, "AB")), 1, "Ax\nyB", 4)
        assertThat(r.doc.blocks.map { it.text }).containsExactly("Ax", "yB").inOrder()
        assertThat(r.caret).isEqualTo(Caret(2, 1))
    }

    @Test fun twoGreaterThanSignsAskForANoteLink() {
        val r = DocEditor.edit(doc(body(1, "see >")), 1, "see >>", 6)
        assertThat(r.linkTrigger?.start).isEqualTo(4)
        assertThat(r.linkTrigger?.end).isEqualTo(6)
    }

    // ---- Lists and checklists ----

    @Test fun listButtonTogglesOnAndOff() {
        val d = doc(body(1, "a"), body(2, "b"))
        val on = DocEditor.toggleList(d, listOf(1L, 2L), BlockType.NUMBERED)
        assertThat(on.blocks.map { it.type }).containsExactly(BlockType.NUMBERED, BlockType.NUMBERED)
        assertThat(DocEditor.toggleList(on, listOf(1L, 2L), BlockType.NUMBERED).blocks.map { it.type }).containsExactly(BlockType.BODY, BlockType.BODY)
    }

    @Test fun numbersRestartAfterOtherLinesAndCountPerDepth() {
        val d = doc(
            body(1, "a", BlockType.NUMBERED), body(2, "b", BlockType.NUMBERED), body(3, "b1", BlockType.NUMBERED, indent = 1),
            body(4, "c", BlockType.NUMBERED), body(5, "text"), body(6, "x", BlockType.NUMBERED),
        )
        assertThat(NoteText.listNumbers(d)).isEqualTo(mapOf(1L to 1, 2L to 2, 3L to 1, 4L to 3, 6L to 1))
    }

    @Test fun sortCheckedItemsMovesTickedItemsDown() {
        val d = doc(body(1, "head"), body(2, "a", BlockType.CHECK), body(3, "b", BlockType.CHECK), body(4, "c", BlockType.CHECK, checked = true), body(5, "tail"))
        val ticked = DocEditor.toggleChecked(d, 2, sortChecked = true)
        assertThat(ticked.blocks.map { it.id }).containsExactly(1L, 3L, 4L, 2L, 5L).inOrder()
        val unticked = DocEditor.toggleChecked(ticked, 4, sortChecked = true)
        assertThat(unticked.blocks.map { it.id }).containsExactly(1L, 3L, 4L, 2L, 5L).inOrder()
        assertThat(unticked.block(4)!!.checked).isFalse()
        // Without sorting, items stay where they are.
        assertThat(DocEditor.toggleChecked(d, 2, sortChecked = false).blocks.map { it.id }).containsExactly(1L, 2L, 3L, 4L, 5L).inOrder()
    }

    @Test fun indentStaysWithinLimitsAndOnlyForLists() {
        val d = doc(body(1, "a", BlockType.BULLET), body(2, "b"))
        val r = DocEditor.indent(d, listOf(1L, 2L), +9)
        assertThat(r.blocks.map { it.indent }).containsExactly(NoteDoc.MAX_INDENT, 0).inOrder()
    }

    // ---- Attachments ----

    @Test fun anAttachmentSplitsTheLineAndALineFollows() {
        val pic = Block(0, BlockType.IMAGE)
        val r = DocEditor.insertBlocks(doc(body(1, "abcd")), Caret(1, 2), listOf(pic))
        assertThat(r.doc.blocks.map { it.type }).containsExactly(BlockType.BODY, BlockType.IMAGE, BlockType.BODY).inOrder()
        assertThat(r.doc.blocks.map { it.text }).containsExactly("ab", "", "cd").inOrder()
        assertThat(r.caret.blockId).isEqualTo(r.doc.blocks[2].id)
    }

    @Test fun anAttachmentAtTheEndGetsAnEmptyLineAfterIt() {
        val r = DocEditor.insertBlocks(doc(body(1, "ab")), Caret(1, 2), listOf(Block(0, BlockType.DIVIDER)))
        assertThat(r.doc.blocks.map { it.type }).containsExactly(BlockType.BODY, BlockType.DIVIDER, BlockType.BODY).inOrder()
        assertThat(r.doc.blocks.map { it.id }.toSet()).hasSize(3)
    }

    @Test fun removingTheLastLineLeavesALineToTypeIn() {
        val d = doc(Block(1, BlockType.IMAGE))
        assertThat(DocEditor.normalize(d).blocks.last().type).isEqualTo(BlockType.BODY)
        assertThat(DocEditor.removeBlock(doc(body(1, "x"), Block(2, BlockType.IMAGE)), 1).blocks.map { it.type })
            .containsExactly(BlockType.IMAGE, BlockType.BODY).inOrder()
    }

    @Test fun historyUndoesAndRedoes() {
        val h = History<String>()
        h.record("a")
        h.record("ab")
        assertThat(h.undo("abc")).isEqualTo("ab")
        assertThat(h.undo("ab")).isEqualTo("a")
        assertThat(h.redo("a")).isEqualTo("ab")
        h.record("ab")
        assertThat(h.canRedo).isFalse()
    }

    @Test fun summaryUsesTheFirstTwoLinesAndTheFirstPicture() {
        val d = doc(body(1, ""), body(2, "  Trip  ", BlockType.TITLE), Block(3, BlockType.IMAGE, attachment = so.mindful.notes.doc.Attachment("p.jpg", so.mindful.notes.doc.AttachmentKind.IMAGE)), body(4, "Pack light"))
        val s = NoteText.summary(d)
        assertThat(s.title).isEqualTo("Trip")
        assertThat(s.preview).isEqualTo("Pack light")
        assertThat(s.thumb).isEqualTo("p.jpg")
    }

    @Test fun sortingCheckedItemsMovesItemsTickedEarlierDownAndKeepsTheirOrder() {
        val d = doc(
            body(1, "Shopping"),
            body(2, "a", BlockType.CHECK, checked = true), body(3, "b", BlockType.CHECK), body(4, "c", BlockType.CHECK, checked = true), body(5, "d", BlockType.CHECK),
            body(6, "text"),
            body(7, "x", BlockType.CHECK, checked = true), body(8, "y", BlockType.CHECK),
        )
        val sorted = DocEditor.sortCheckedRuns(d)
        assertThat(sorted.blocks.map { it.id }).containsExactly(1L, 3L, 5L, 2L, 4L, 6L, 8L, 7L).inOrder()
        // Already sorted: the same instance, so nothing is marked as changed.
        assertThat(DocEditor.sortCheckedRuns(sorted)).isSameInstanceAs(sorted)
    }
}
