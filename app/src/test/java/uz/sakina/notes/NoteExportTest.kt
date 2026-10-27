package uz.sakina.notes

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import uz.sakina.notes.doc.NoteDoc
import uz.sakina.notes.platform.NoteExport

@RunWith(AndroidJUnit4::class)
class NoteExportTest {
    private val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
    private val exports = File(activity.cacheDir, "exports").apply { mkdirs() }

    @Test fun fileNamesKeepTheTitleWithoutWhatOtherAppsChokeOn() {
        assertThat(NoteExport.fileName("Сафар: Тошкент/Самарқанд", "md")).isEqualTo("Сафар  Тошкент Самарқанд.md")
        assertThat(NoteExport.fileName("  ", "pdf")).isEqualTo("Note.pdf")
        assertThat(NoteExport.fileName("a".repeat(300), "html")).isEqualTo("a".repeat(60) + ".html")
    }

    @Test fun anExportThatCantBeWrittenIsReportedNotThrown(): Unit = runBlocking {
        // A folder in the export's place makes every write fail, as a full phone does.
        for (ext in listOf("md", "html", "png")) File(exports, "Trip.$ext").mkdirs()
        val doc = NoteDoc.ofText("Trip\nSamarkand")
        val files = uz.sakina.notes.data.NoteFiles(File(activity.filesDir, "notes").apply { mkdirs() })
        assertThat(NoteExport.shareMarkdown(activity, doc, "Trip")).isFalse()
        // PDF goes the same way, but Robolectric can't build a PdfDocument (it's native), so it's left to a device.
        assertThat(NoteExport.shareHtml(activity, doc, "Trip", files)).isFalse()
        assertThat(NoteExport.shareImage(activity, android.graphics.Bitmap.createBitmap(4, 4, android.graphics.Bitmap.Config.ARGB_8888), "Trip")).isFalse()
        // Nothing half-made is offered to another app.
        assertThat(shadowOf(activity).nextStartedActivity).isNull()
    }

    @Test fun sharingAnExportClearsOutOnesFromEarlierDays(): Unit = runBlocking {
        val now = System.currentTimeMillis()
        val old = File(exports, "Old trip.html").apply { writeText("<html/>"); setLastModified(now - 2 * 24 * 3600_000L) }
        val recent = File(exports, "Just shared.pdf").apply { writeText("%PDF"); setLastModified(now - 3600_000L) }

        NoteExport.shareMarkdown(activity, NoteDoc.ofText("Shopping\nbread"), "Shopping")

        val sent = shadowOf(activity).nextStartedActivity.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        assertThat(sent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotEqualTo(0)
        assertThat(File(exports, "Shopping.md").readText()).contains("bread")
        // A day is plenty for the app it went to; HTML and PDF exports with pictures can be megabytes each.
        assertThat(old.exists()).isFalse()
        // One shared an hour ago may still be on its way.
        assertThat(recent.exists()).isTrue()
    }
}
