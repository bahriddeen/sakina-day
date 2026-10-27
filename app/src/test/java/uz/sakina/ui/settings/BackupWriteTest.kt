package uz.sakina.ui.settings

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.OutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** Export writes the backup into the document the user picked; a failure is reported, never thrown. */
@RunWith(AndroidJUnit4::class)
class BackupWriteTest {
    private val resolver = ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver
    private val uri = Uri.parse("content://com.android.externalstorage.documents/document/primary%3Asakina-backup.json")

    @Test fun theDocumentGetsTheBackup() = runBlocking {
        val out = ByteArrayOutputStream()
        shadowOf(resolver).registerOutputStream(uri, out)
        assertThat(writeBackup(resolver, uri, "{\"city\":\"Андижон\"}")).isTrue()
        assertThat(out.toByteArray().decodeToString()).isEqualTo("{\"city\":\"Андижон\"}")
    }

    @Test fun aFullPhoneIsReportedNotThrown() = runBlocking {
        shadowOf(resolver).registerOutputStream(uri, object : OutputStream() {
            override fun write(b: Int) = throw IOException("No space left on device")
        })
        assertThat(writeBackup(resolver, uri, "{}")).isFalse()
    }

    @Test fun aDocumentTheProviderCantOpenIsReportedNotThrown() = runBlocking {
        shadowOf(resolver).registerOutputStreamSupplier(uri) { throw FileNotFoundException("No such document") }
        assertThat(writeBackup(resolver, uri, "{}")).isFalse()
    }
}
