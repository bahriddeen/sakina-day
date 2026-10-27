package uz.sakina.di

import android.content.Context
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

/** An unreadable settings file must not stop the app from opening (AUD-010). */
@RunWith(AndroidJUnit4::class)
class SettingsStoreTest {
    @Test fun anUnreadableSettingsFileStartsOverInsteadOfFailing(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = context.preferencesDataStoreFile("settings")
        file.parentFile?.mkdirs()
        file.writeBytes(byteArrayOf(0x0a, 0x7f, 0x01, 0x02, 0x03)) // a length past the end: not a valid preferences file
        try {
            assertThat(DataModule.settingsStore(context).data.first().asMap()).isEmpty()
        } finally {
            file.delete()
        }
    }
}
