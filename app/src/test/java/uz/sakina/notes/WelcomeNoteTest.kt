package uz.sakina.notes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import uz.sakina.notes.doc.Attachment
import uz.sakina.notes.doc.AttachmentKind
import uz.sakina.notes.doc.BlockType.BODY
import uz.sakina.notes.doc.BlockType.BULLET
import uz.sakina.notes.doc.BlockType.CHECK
import uz.sakina.notes.doc.BlockType.HEADING
import uz.sakina.notes.doc.BlockType.IMAGE
import uz.sakina.notes.doc.BlockType.NUMBERED
import uz.sakina.notes.doc.BlockType.QUOTE
import uz.sakina.notes.doc.BlockType.TITLE
import uz.sakina.notes.doc.MathMode
import uz.sakina.notes.doc.NoteMath
import uz.sakina.notes.doc.NoteText
import uz.sakina.notes.doc.SpanKind
import uz.sakina.notes.doc.WelcomeNote
import uz.sakina.notes.ui.welcomeTexts

/** The note a new user finds in Notes: its sums work and its styles sit on their words, in every language. */
@RunWith(AndroidJUnit4::class)
class WelcomeNoteTest {
    private val res get() = ApplicationProvider.getApplicationContext<Context>().resources
    private val photo = Attachment("welcome.jpg", AttachmentKind.IMAGE, width = 1080, height = 720)

    private fun check() {
        val t = welcomeTexts(res)
        val doc = WelcomeNote.build(t, photo)
        // The written answer is what Math Results computes, and stays so after a refresh.
        val written = doc.blocks.single { b -> b.spans.any { it.kind == SpanKind.MATH } }
        assertThat(written.text).isEqualTo("${t.bread} * 2 + ${t.milk} =105")
        assertThat(NoteMath.refresh(doc, MathMode.SUGGEST)).isSameInstanceAs(doc)
        val open = doc.blocks.single { it.text == "120 × 4 =" }
        assertThat(NoteMath.suggestion(doc, open.id)).isEqualTo("480")
        // Each style covers exactly its own word.
        val styled = doc.blocks.single { b -> b.spans.any { it.kind == SpanKind.BOLD } }
        assertThat(styled.spans.associate { it.kind to styled.text.substring(it.start, it.end) }).containsExactly(
            SpanKind.BOLD, t.bold, SpanKind.ITALIC, t.italic, SpanKind.UNDERLINE, t.underline,
            SpanKind.STRIKE, t.strike, SpanKind.HIGHLIGHT, t.highlight, SpanKind.COLOR, t.colour,
        )
        assertThat(styled.spans.single { it.kind == SpanKind.COLOR }.value).isEqualTo("violet")
        assertThat(doc.blocks.map { it.id }.distinct()).hasSize(doc.blocks.size)
    }

    @Test fun english() = check()
    @Test @Config(qualifiers = "uz") fun ozbekcha() = check()
    @Test @Config(qualifiers = "uz-rXN") fun ozbekca() = check()
    @Test @Config(qualifiers = "ru-rRU") fun russian() = check()

    @Test fun linesFollowTheDesign() {
        val doc = WelcomeNote.build(welcomeTexts(res), photo)
        assertThat(doc.blocks.map { it.type }).containsExactly(
            TITLE, BODY,
            BODY, HEADING, CHECK, CHECK, CHECK,
            BODY, HEADING, BODY, BODY,
            BODY, HEADING, BODY, BULLET, NUMBERED, QUOTE,
            BODY, HEADING, BODY, BODY, BODY, BODY, BODY, BODY,
            BODY, HEADING, BODY, BODY, IMAGE,
            BODY, HEADING, BULLET, BULLET, BULLET,
        ).inOrder()
        assertThat(doc.blocks.filter { it.type == CHECK }.map { it.checked }).containsExactly(true, false, false).inOrder()
        assertThat(doc.blocks.single { it.type == IMAGE }.attachment).isEqualTo(photo)
        assertThat(NoteText.summary(doc).title).isEqualTo("Welcome to Notes 👋")
    }

    @Test fun withoutThePhotoTheRestIsThere() {
        val t = welcomeTexts(res)
        val doc = WelcomeNote.build(t, null)
        assertThat(doc.attachments).isEmpty()
        assertThat(doc.blocks.map { it.text }).contains(t.mediaHow)
        assertThat(doc.blocks.map { it.text }).doesNotContain(t.mediaPhoto)
    }
}
