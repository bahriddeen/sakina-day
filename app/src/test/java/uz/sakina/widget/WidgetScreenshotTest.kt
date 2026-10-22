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

    private fun focus(context: Context, status: FocusStatus, mode: uz.sakina.focus.FocusMode = uz.sakina.focus.FocusMode.FOCUS): FocusWidgetData {
        val running = WidgetSamples.focus(context)
        return when (status) {
            FocusStatus.RUNNING -> if (mode == uz.sakina.focus.FocusMode.FOCUS) running
                else running.copy(mode = mode, label = null, remainingMs = 250_000, plannedMs = 300_000, round = 4, filledRounds = 3)
            FocusStatus.PAUSED -> running.copy(status = status, endsAt = null, remainingMs = (18 * 60 + 42) * 1000L, round = 4, filledRounds = 4)
            FocusStatus.IDLE -> running.copy(status = status, endsAt = null, label = null, remainingMs = 25 * 60_000L, round = 4, filledRounds = 3)
        }
    }

    private val focusWide = DpSize(358.dp, 170.dp)
    private val focusStrip = DpSize(358.dp, 72.dp)

    @Test fun focusWideIdle() = snap("focus-wide-idle", focusWide) { FocusContent(it, focus(it, FocusStatus.IDLE)) }
    @Test fun focusWideRunning() = snap("focus-wide-running", focusWide) { FocusContent(it, focus(it, FocusStatus.RUNNING)) }
    @Test fun focusWideBreak() = snap("focus-wide-break", focusWide) { FocusContent(it, focus(it, FocusStatus.RUNNING, uz.sakina.focus.FocusMode.SHORT_BREAK)) }
    @Test fun focusWidePaused() = snap("focus-wide-paused", focusWide) { FocusContent(it, focus(it, FocusStatus.PAUSED)) }
    @Test fun focusWideDark() = snap("focus-wide-dark", focusWide, dark = true) { FocusContent(it, focus(it, FocusStatus.RUNNING)) }
    @Test fun focusSquareIdle() = snap("focus-square-idle", square) { FocusContent(it, focus(it, FocusStatus.IDLE)) }
    @Test fun focusSquareRunning() = snap("focus-square-running", square) { FocusContent(it, focus(it, FocusStatus.RUNNING)) }
    @Test fun focusSquareBreak() = snap("focus-square-break", square) { FocusContent(it, focus(it, FocusStatus.RUNNING, uz.sakina.focus.FocusMode.SHORT_BREAK)) }
    @Test fun focusSquarePaused() = snap("focus-square-paused", square) { FocusContent(it, focus(it, FocusStatus.PAUSED)) }
    @Test fun focusStripIdle() = snap("focus-strip-idle", focusStrip) { FocusContent(it, focus(it, FocusStatus.IDLE)) }
    @Test fun focusStripRunning() = snap("focus-strip-running", focusStrip) { FocusContent(it, focus(it, FocusStatus.RUNNING)) }

    /** The widgets in another theme and the app's dark appearance: the accent and the neutrals both follow it. */
    private fun themed(theme: String, content: @Composable (Context) -> Unit): @Composable (Context) -> Unit = { c ->
        androidx.compose.runtime.CompositionLocalProvider(
            LocalWidgetPalette provides WidgetPalette.of(uz.sakina.data.settings.AppSettings(theme = theme, appearance = uz.sakina.data.settings.Appearance.DARK)),
        ) { content(c) }
    }

    @Test fun todayKaleDark() = snap("today-kale-dark", wide, content = themed("kale") { TodayContent(it, WidgetSamples.today(it), preview = true) })
    @Test fun focusRaspberryDark() = snap("focus-raspberry-dark", focusWide, content = themed("raspberry") { FocusContent(it, focus(it, FocusStatus.RUNNING), preview = true) })
    @Test fun focusSquareBlueberryDark() = snap("focus-square-blueberry-dark", square, content = themed("blueberry") { FocusContent(it, focus(it, FocusStatus.IDLE), preview = true) })
    @Test fun prayerLagoonDark() = snap("prayer-lagoon-dark", square, content = themed("lagoon") { PrayerContent(it, WidgetSamples.prayer()) })
}
