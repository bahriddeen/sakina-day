package uz.sakina.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.RemoteViews
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import uz.sakina.R

/**
 * The widgets Settings › Widgets offers, in the order shown. [size] is the size the in-app preview is drawn at
 * (its default home-screen size); [cells] is how many launcher cells it takes.
 */
enum class WidgetKind(
    val receiver: Class<out GlanceAppWidgetReceiver>,
    @param:StringRes val title: Int,
    @param:StringRes val description: Int,
    val cells: String,
    val size: DpSize,
) {
    TODAY(HabitsWidgetReceiver::class.java, R.string.widget_today_name, R.string.widget_today_description, "4 × 3", DpSize(358.dp, 264.dp)),
    PRAYER(PrayerWidgetReceiver::class.java, R.string.widget_prayer_name, R.string.widget_prayer_description, "2 × 2", DpSize(170.dp, 170.dp)),
    FOCUS(FocusWidgetReceiver::class.java, R.string.widget_focus_name, R.string.widget_focus_description, "4 × 2", DpSize(358.dp, 170.dp)),
}

/** Draws [kind] with the widget picker's sample data in [palette], exactly as the launcher would (it is the widget's own code). */
suspend fun widgetPreview(context: Context, kind: WidgetKind, size: DpSize = kind.size, palette: WidgetPalette = WidgetPalette.Default): RemoteViews =
    Sample(palette) { c ->
        when (kind) {
            WidgetKind.TODAY -> TodayContent(c, WidgetSamples.today(c), preview = true)
            WidgetKind.PRAYER -> PrayerContent(c, WidgetSamples.prayer())
            WidgetKind.FOCUS -> FocusContent(c, WidgetSamples.focus(c), preview = true)
        }
    }.compose(context, size = size)

/**
 * Puts a widget preview into [parent], as the launcher would. It inflates with a plain context of the same
 * configuration (language, dark mode): an AppCompat screen's inflater swaps ImageView for AppCompatImageView,
 * which RemoteViews refuses to drive, and that crashed the app.
 */
fun applyWidgetPreview(views: RemoteViews, parent: ViewGroup): View =
    views.apply(parent.context.createConfigurationContext(parent.context.resources.configuration), parent)

/** Whether the launcher can place a widget for us (most do since Android 8; some third-party ones don't). */
fun canPinWidgets(context: Context): Boolean = AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

/** Opens the launcher's "Add to home screen" dialog for [kind]. */
fun pinWidget(context: Context, kind: WidgetKind): Boolean =
    AppWidgetManager.getInstance(context).requestPinAppWidget(ComponentName(context, kind.receiver), null, null)

private class Sample(private val palette: WidgetPalette, private val content: @Composable (Context) -> Unit) : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) = provideContent {
        CompositionLocalProvider(LocalWidgetPalette provides palette) { content(context) }
    }
}
