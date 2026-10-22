package uz.sakina.widget

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the home-screen widgets the way a launcher would (RemoteViews applied to views), over a night wallpaper.
 * Robolectric doesn't fill a widget's list, so the Today widget's task rows only show on a device.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class WidgetScreenshotTest {

    private class Scene(private val content: @Composable (Context) -> Unit) : GlanceAppWidget() {
        override val sizeMode: SizeMode = SizeMode.Exact
        override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent { content(context) }
    }

    private fun snap(name: String, size: DpSize, dark: Boolean = false, content: @Composable (Context) -> Unit) = runBlocking {
        if (dark) RuntimeEnvironment.setQualifiers("+night")
        val context = ApplicationProvider.getApplicationContext<Context>()
        val views = Scene(content).compose(context, size = size)
        val density = context.resources.displayMetrics.density
        val wallpaper = FrameLayout(context).apply { setBackgroundColor(0xFF1B2335.toInt()) }
        val pad = (16 * density).toInt()
        val widget = views.apply(context, wallpaper)
        wallpaper.addView(widget, FrameLayout.LayoutParams((size.width.value * density).toInt(), (size.height.value * density).toInt()).apply { setMargins(pad, pad, pad, pad) })
        val w = ((size.width.value + 32) * density).toInt()
        val h = ((size.height.value + 32) * density).toInt()
        wallpaper.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        wallpaper.layout(0, 0, w, h)
        val bitmap = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        wallpaper.draw(android.graphics.Canvas(bitmap))
        bitmap.captureRoboImage("screenshots/widget-$name.png")
    }

    private val wide = DpSize(358.dp, 256.dp)
    private val square = DpSize(170.dp, 170.dp)

    @Test fun today() = snap("today", wide) { TodayContent(it, WidgetSamples.today(it)) }

    @Test fun todayDark() = snap("today-dark", wide, dark = true) { TodayContent(it, WidgetSamples.today(it)) }

    @Test fun todayEmpty() = snap("today-empty", DpSize(358.dp, 124.dp)) {
        TodayContent(it, WidgetSamples.today(it).copy(tasks = emptyList(), done = 0, total = 0))
    }

    @Test fun todayNoCity() = snap("today-no-city", DpSize(358.dp, 124.dp)) {
        TodayContent(it, WidgetSamples.today(it).copy(clock = null, tasks = emptyList(), done = 0, total = 0))
    }

    @Test fun prayer() = snap("prayer", square) { PrayerContent(it, WidgetSamples.prayer()) }

    @Test fun prayerDark() = snap("prayer-dark", square, dark = true) { PrayerContent(it, WidgetSamples.prayer()) }

    @Test fun prayerAfternoon() = snap("prayer-asr", square) {
        val c = WidgetSamples.prayer()
        PrayerContent(it, c.copy(clock = c.clock!!.copy(current = uz.sakina.prayer.Prayer.ASR, since = uz.sakina.prayer.Prayer.ASR, next = uz.sakina.prayer.Prayer.MAGHRIB, minutesLeft = 42, progress = 0.78f)))
    }
}
