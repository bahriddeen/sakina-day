package uz.sakina.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The widget picker's preview images (res/drawable-nodpi/widget_preview_*.png), shown on Android versions without
 * generated previews and until one is published: each widget drawn by its own code with the sample evening, on a
 * transparent background. `./gradlew recordRoborazziDebug --tests 'uz.sakina.widget.WidgetPreviewImagesTest'`
 * redraws them; a plain test run only checks that they still render.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class WidgetPreviewImagesTest {

    private fun record(kind: WidgetKind, name: String) = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val density = context.resources.displayMetrics.density
        val w = (kind.size.width.value * density).toInt()
        val h = (kind.size.height.value * density).toInt()
        val parent = FrameLayout(context)
        val widget = applyWidgetPreview(widgetPreview(context, kind), parent)
        parent.addView(widget, FrameLayout.LayoutParams(w, h))
        parent.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        parent.layout(0, 0, w, h)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        parent.draw(Canvas(bitmap))
        bitmap.captureRoboImage("src/main/res/drawable-nodpi/$name.png")
    }

    @Test fun today() = record(WidgetKind.TODAY, "widget_preview_today")

    @Test fun prayer() = record(WidgetKind.PRAYER, "widget_preview_prayer")

    @Test fun focus() = record(WidgetKind.FOCUS, "widget_preview_focus")
}
