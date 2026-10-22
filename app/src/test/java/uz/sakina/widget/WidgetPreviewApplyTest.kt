package uz.sakina.widget

import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

/**
 * Settings › Widgets draws each widget inside the app. The app's screens are AppCompat activities, whose inflater
 * swaps ImageView for AppCompatImageView; RemoteViews refuses to call setImageResource on that, so applying a
 * widget there crashed the app. Previews must be applied with a plain context.
 */
@RunWith(RobolectricTestRunner::class)
class WidgetPreviewApplyTest {

    private fun appCompatActivity(): AppCompatActivity {
        val controller = Robolectric.buildActivity(AppCompatActivity::class.java)
        controller.get().setTheme(androidx.appcompat.R.style.Theme_AppCompat_Light_NoActionBar)
        return controller.setup().get()
    }

    @Test fun everyWidgetAppliesInsideAnAppCompatScreen() = runBlocking {
        val activity = appCompatActivity()
        WidgetKind.entries.forEach { kind ->
            val parent = FrameLayout(activity)
            val view = applyWidgetPreview(widgetPreview(activity, kind), parent)
            assertThat(view).isNotNull()
        }
    }

    @Test fun theTodayPreviewShowsItsSampleTasks() = runBlocking {
        val activity = appCompatActivity()
        val view = applyWidgetPreview(widgetPreview(activity, WidgetKind.TODAY), FrameLayout(activity))
        val texts = mutableListOf<String>()
        fun collect(v: android.view.View) {
            if (v is android.widget.TextView) texts += v.text.toString()
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) collect(v.getChildAt(i))
        }
        collect(view)
        assertThat(texts).containsAtLeast(activity.getString(uz.sakina.R.string.widget_sample_dhikr), "20:56")
        Unit
    }
}
