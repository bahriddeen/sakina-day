package uz.sakina.widget

import android.content.Context
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import uz.sakina.R
import uz.sakina.prayer.Prayer

data class PrayerWidgetData(val clock: PrayerClock?, val zone: ZoneId)

/** Home-screen widget: the time until the next prayer, inside a ring that fills as the wait runs out. */
class PrayerWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val e = entry(context)
        val data = prayerData(e)
        val initial = data.first()
        val settings = e.settings().current()
        provideContent {
            val current by remember { data }.collectAsState(initial)
            ThemedWidget(e.settings().settings, settings) { PrayerContent(context, current) }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { PrayerContent(context, WidgetSamples.prayer()) }
    }

    private fun prayerData(e: WidgetEntryPoint): Flow<PrayerWidgetData> =
        e.dayState().state.map { PrayerWidgetData(it.prayerClock(), it.zone) }.distinctUntilChanged()
}

@Composable
internal fun PrayerContent(context: Context, data: PrayerWidgetData) {
    val clock = data.clock
    Box(
        GlanceModifier.fillMaxSize().appWidgetBackground()
            .background(ImageProvider(R.drawable.widget_card), ContentScale.FillBounds, ColorFilter.tint(WidgetColors.Card))
            .clickable(openApp(context, TODAY_PATH)),
        contentAlignment = Alignment.Center,
    ) {
        if (clock == null) {
            Text(
                context.getString(R.string.widget_no_city),
                style = TextStyle(fontSize = 13.sp, color = WidgetColors.Secondary, textAlign = TextAlign.Center),
                modifier = GlanceModifier.padding(16.dp),
            )
            return@Box
        }
        // The ring is a square inside the card; the text scales with it, as on the mock-up's 143 dp ring.
        val size = LocalSize.current
        val ring = min(size.width, size.height) - 28.dp
        val small = (ring.value * 0.09f).coerceIn(11f, 16f).sp
        AndroidRemoteViews(ringViews(context, clock, LocalWidgetPalette.current), GlanceModifier.size(ring))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                context.getString(R.string.widget_in, context.getString(prayerName(clock.next))),
                style = TextStyle(fontSize = small, color = WidgetColors.Secondary),
                maxLines = 1,
            )
            Text(
                countdown(context, clock.minutesLeft),
                style = TextStyle(fontSize = (ring.value * 0.18f).coerceIn(18f, 34f).sp, fontWeight = FontWeight.Bold, color = WidgetColors.Ink),
                maxLines = 1,
            )
            Text(
                clockTime(clock.nextAt, data.zone),
                style = TextStyle(fontSize = small, color = WidgetColors.Secondary),
                maxLines = 1,
            )
        }
    }
}

/** A plain ProgressBar draws the ring (see widget_ring_*.xml), sharp at any size, in the colours of the wait it shows. */
private fun ringViews(context: Context, clock: PrayerClock, palette: WidgetPalette): RemoteViews {
    val layout = when (clock.since) {
        Prayer.FAJR, Prayer.SUNRISE -> R.layout.widget_ring_fajr
        Prayer.DHUHR -> R.layout.widget_ring_dhuhr
        Prayer.ASR -> R.layout.widget_ring_asr
        Prayer.MAGHRIB -> R.layout.widget_ring_maghrib
        Prayer.ISHA -> R.layout.widget_ring_isha
    }
    return RemoteViews(context.packageName, layout).apply {
        setProgressBar(R.id.widget_ring, 1000, (clock.progress * 1000).roundToInt(), false)
        // The pale track follows the theme; the arc keeps its sky colours.
        tintRing(R.id.widget_ring, palette, track = { it.surfaceVariant })
    }
}

class PrayerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PrayerWidget()

    override fun onUpdate(context: Context, appWidgetManager: android.appwidget.AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WidgetTicker.schedule(context)
    }
}
