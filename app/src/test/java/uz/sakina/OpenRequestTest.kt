package uz.sakina

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

/** What MainActivity opens when it's created: the link that launched it, once. */
@RunWith(AndroidJUnit4::class)
class OpenRequestTest {
    private fun link(path: String) = Intent().putExtra(MainActivity.EXTRA_OPEN, path)

    @Test fun aFreshStartOpensTheLinkItWasLaunchedWith() {
        assertThat(openRequestAtCreate(link("notes/quick"), restored = false)).isEqualTo("notes/quick")
        val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Bread/milk")
        assertThat(openRequestAtCreate(share, restored = false)).isEqualTo("notes/share/Bread/milk")
        assertThat(openRequestAtCreate(Intent(Intent.ACTION_MAIN), restored = false)).isNull()
    }

    @Test fun aRecreatedActivityDoesntOpenItAgain() {
        // A rotation, a dark-mode or language switch, or a return after Android freed the app: the saved screens
        // come back by themselves, and the same launch intent with them. Opening it again stacked another copy.
        assertThat(openRequestAtCreate(link("notes/quick"), restored = true)).isNull()
        assertThat(openRequestAtCreate(link("qazo"), restored = true)).isNull()
    }
}
