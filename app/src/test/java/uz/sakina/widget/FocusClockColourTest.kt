package uz.sakina.widget

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.Chronometer
import android.widget.FrameLayout
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import uz.sakina.data.settings.AppSettings
import uz.sakina.data.settings.Appearance

/**
 * A running Pomodoro's countdown is a Chronometer, drawn outside Glance. Its colour must come from the app's
 * Appearance, not the phone's dark mode: set to Dark on a light phone, it was near-black on the dark card.
 */
@RunWith(RobolectricTestRunner::class)
class FocusClockColourTest {

    private class Scene(private val palette: WidgetPalette, private val data: FocusWidgetData) : GlanceAppWidget() {
        override val sizeMode: SizeMode = SizeMode.Exact
        override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent {
            CompositionLocalProvider(LocalWidgetPalette provides palette) { FocusContent(context, data) }
        }
    }

    private fun clocks(v: View): List<Chronometer> = when (v) {
        is Chronometer -> listOf(v)
        is ViewGroup -> (0 until v.childCount).flatMap { clocks(v.getChildAt(it)) }
        else -> emptyList()
    }

    private fun clockColour(appearance: Appearance, size: DpSize) = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val palette = WidgetPalette.of(AppSettings(theme = "kale", appearance = appearance))
        val running = WidgetSamples.focus(context).copy(endsAt = Instant.now().plusSeconds(300), remainingMs = 300_000)
        val views = Scene(palette, running).compose(context, size = size)
        val clock = clocks(views.apply(context, FrameLayout(context))).single()
        clock.currentTextColor to palette
    }

    @Test fun darkAppearanceOnALightPhoneUsesTheDarkInk() {
        listOf(DpSize(358.dp, 170.dp), DpSize(170.dp, 170.dp), DpSize(358.dp, 72.dp)).forEach { size ->
            val (colour, palette) = clockColour(Appearance.DARK, size)
            assertThat(colour).isEqualTo(palette.dark.onSurface.toArgb())
        }
    }

    @Test fun lightAppearanceUsesTheLightInk() {
        val (colour, palette) = clockColour(Appearance.LIGHT, DpSize(358.dp, 170.dp))
        assertThat(colour).isEqualTo(palette.light.onSurface.toArgb())
    }
}
