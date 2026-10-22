package uz.sakina.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import uz.sakina.R
import uz.sakina.planner.DayPlanner
import uz.sakina.planner.OccurrenceStatus
import uz.sakina.prayer.Prayer
import uz.sakina.ui.state.DayState

/** Home-screen widget: the current prayer, what to do after it (tick it off here), and the time until the next one. */
class TodayWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val e = entry(context)
        val data = todayData(e)
        val initial = data.first()
        val settings = e.settings().current()
        // provideGlance runs once per session; updates must flow through composition state, or a tick
        // (or midnight) re-composes the same stale snapshot while the session is alive.
        provideContent {
            val current by remember { data }.collectAsState(initial)
            ThemedWidget(e.settings().settings, settings) { TodayContent(context, current) }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { TodayContent(context, WidgetSamples.today(context), preview = true) }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun todayData(e: WidgetEntryPoint): Flow<TodayWidgetData> =
        e.dayState().day.flatMapLatest { (today, _) ->
            combine(
                e.dayState().state,
                e.planner().observeActivities(),
                e.planner().observeOverrides(today.minusDays(7), today.plusDays(7)),
            ) { s, activities, overrides ->
                val plan = DayPlanner.plan(s.today, s.schedule(s.today), s.zone, activities, overrides)
                TodayWidgetModel.build(plan, s.prayerClock(), s.now, s.zone)
            }
        }
}

@Composable
internal fun TodayContent(context: Context, data: TodayWidgetData, preview: Boolean = false) {
    Column(GlanceModifier.fillMaxSize().appWidgetBackground().background(ImageProvider(R.drawable.widget_card), ContentScale.FillBounds, ColorFilter.tint(WidgetColors.Card))) {
        Header(context, data)
        Line()
        if (data.tasks.isEmpty()) {
            val prayer = data.clock?.current
            Row(
                GlanceModifier.fillMaxWidth().height(52.dp).padding(horizontal = 16.dp).clickable(openApp(context, quickAddPath(data.clock))),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (prayer != null) context.getString(R.string.widget_nothing_after, context.getString(prayerName(prayer)))
                    else context.getString(R.string.widget_nothing_today),
                    style = TextStyle(fontSize = 15.sp, color = WidgetColors.Secondary),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                )
                Text(
                    context.getString(R.string.widget_add),
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = WidgetColors.Ink),
                )
            }
        } else {
            if (preview) {
                // A scrolling list is only filled in by a launcher; drawn anywhere else (Settings › Widgets, the
                // widget picker) it stays empty. A preview's three sample rows don't need to scroll.
                Column(GlanceModifier.defaultWeight().fillMaxWidth()) { data.tasks.forEach { TaskRow(it) } }
            } else {
                LazyColumn(GlanceModifier.defaultWeight().fillMaxWidth()) {
                    items(data.tasks, itemId = { it.id }) { TaskRow(it) }
                }
            }
            // Below about three rows the count would crowd out the tasks themselves. A preview always shows it: the
            // picker draws it at the widget's smallest size and then stretches it.
            if (preview || LocalSize.current.height >= 190.dp) {
                Text(
                    context.getString(R.string.widget_done_today, data.done, data.total),
                    style = TextStyle(fontSize = 13.sp, color = WidgetColors.Secondary),
                    maxLines = 1,
                    modifier = GlanceModifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun Header(context: Context, data: TodayWidgetData) {
    val clock = data.clock
    Row(GlanceModifier.fillMaxWidth().padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(GlanceModifier.defaultWeight().clickable(openApp(context, TODAY_PATH)), verticalAlignment = Alignment.CenterVertically) {
            Badge(clock)
            Spacer(GlanceModifier.width(10.dp))
            Column {
                Text(
                    when {
                        clock == null -> context.getString(R.string.widget_today)
                        clock.current == null -> context.getString(R.string.widget_morning)
                        else -> context.getString(R.string.widget_now, context.getString(prayerName(clock.current)))
                    },
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = WidgetColors.Ink),
                    maxLines = 1,
                )
                Text(
                    if (clock == null) context.getString(R.string.widget_no_city)
                    else context.getString(R.string.widget_next, context.getString(prayerName(clock.next)), countdown(context, clock.minutesLeft), clockTime(clock.nextAt, data.zone)),
                    style = TextStyle(fontSize = 13.sp, color = WidgetColors.Secondary),
                    maxLines = 1,
                )
            }
        }
        Spacer(GlanceModifier.width(8.dp))
        Box(
            GlanceModifier.size(44.dp).background(ImageProvider(R.drawable.widget_button), ContentScale.FillBounds, ColorFilter.tint(WidgetColors.Button))
                .clickable(openApp(context, quickAddPath(clock))),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                ImageProvider(R.drawable.widget_glyph_plus),
                contentDescription = context.getString(R.string.widget_add_task),
                modifier = GlanceModifier.size(22.dp),
                colorFilter = ColorFilter.tint(WidgetColors.OnButton),
            )
        }
    }
}

/** The prayer's glyph on a disc in its sky colour; a plain calendar without prayer times. */
@Composable
private fun Badge(clock: PrayerClock?) {
    val (disc, glyph) = when {
        clock == null -> WidgetColors.Secondary to R.drawable.widget_glyph_today
        clock.current == null -> WidgetColors.BadgeMorning to R.drawable.widget_glyph_morning
        else -> when (clock.current) {
            Prayer.FAJR, Prayer.SUNRISE -> WidgetColors.BadgeFajr to R.drawable.widget_glyph_fajr
            Prayer.DHUHR -> WidgetColors.BadgeDhuhr to R.drawable.widget_glyph_dhuhr
            Prayer.ASR -> WidgetColors.BadgeAsr to R.drawable.widget_glyph_asr
            Prayer.MAGHRIB -> WidgetColors.BadgeMaghrib to R.drawable.widget_glyph_maghrib
            Prayer.ISHA -> WidgetColors.BadgeIsha to R.drawable.widget_glyph_isha
        }
    }
    Box(GlanceModifier.size(28.dp), contentAlignment = Alignment.Center) {
        Image(ImageProvider(R.drawable.widget_badge), null, GlanceModifier.size(28.dp), colorFilter = ColorFilter.tint(disc))
        Image(ImageProvider(glyph), null, GlanceModifier.size(16.dp), colorFilter = ColorFilter.tint(WidgetColors.BadgeGlyph))
    }
}

@Composable
private fun TaskRow(task: WidgetTask) {
    Column(GlanceModifier.fillMaxWidth()) {
        Row(
            GlanceModifier.fillMaxWidth().height(48.dp).padding(start = 18.dp, end = 16.dp)
                .clickable(actionRunCallback<ToggleHabitAction>(actionParametersOf(ToggleHabitAction.ID to task.id))),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Ticked: a box in the theme's colour with a tick. Empty: the outline colour with the card's inside.
            Box(
                GlanceModifier.size(20.dp).background(
                    ImageProvider(R.drawable.widget_box), ContentScale.FillBounds,
                    ColorFilter.tint(if (task.done) WidgetColors.Checked else WidgetColors.Box),
                ),
                contentAlignment = Alignment.Center,
            ) {
                if (task.done) {
                    Image(
                        ImageProvider(R.drawable.widget_glyph_check), null, GlanceModifier.size(14.dp),
                        colorFilter = ColorFilter.tint(WidgetColors.OnButton),
                    )
                } else {
                    Spacer(GlanceModifier.size(17.dp).background(ImageProvider(R.drawable.widget_box_inner), ContentScale.FillBounds, ColorFilter.tint(WidgetColors.Card)))
                }
            }
            Spacer(GlanceModifier.width(20.dp))
            Text(
                task.title,
                maxLines = 1,
                style = TextStyle(fontSize = 15.sp, color = if (task.done) WidgetColors.Secondary else WidgetColors.Ink),
                modifier = GlanceModifier.defaultWeight(),
            )
            task.time?.let {
                Spacer(GlanceModifier.width(8.dp))
                Text(clockTime(it), style = TextStyle(fontSize = 15.sp, color = WidgetColors.Secondary))
            }
        }
        Line()
    }
}

@Composable
private fun Line() {
    Spacer(GlanceModifier.fillMaxWidth().height(1.dp).background(WidgetColors.Line))
}

/** The widget's + opens Quick Add set to the current prayer (none in the morning or without prayer times). */
private fun quickAddPath(clock: PrayerClock?): String =
    clock?.current?.let { "$QUICK_ADD_PATH/${it.name}" } ?: QUICK_ADD_PATH

/** Ticking a task on the widget marks today's occurrence done (or undone). */
class ToggleHabitAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ID] ?: return
        val e = entry(context)
        val today = DayState.from(e.settings().current(), e.clock().instant()).today
        // The task may have been deleted since the widget last drew; an override for it would violate the FK.
        if (e.planner().getActivity(id) == null) return TodayWidget().updateAll(context)
        // Flip DONE only: "not open" also covers SKIPPED, which must not be cleared by a tick.
        val done = e.planner().statusOf(id, today) == OccurrenceStatus.DONE
        e.planner().setStatus(id, today, if (done) null else OccurrenceStatus.DONE, e.clock().instant())
        TodayWidget().updateAll(context)
    }

    companion object {
        val ID = ActionParameters.Key<Long>("activityId")
    }
}

/** Named for the habits widget it replaced: renaming the receiver would drop the widget from people's home screens. */
class HabitsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()

    override fun onUpdate(context: Context, appWidgetManager: android.appwidget.AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WidgetTicker.schedule(context)
    }
}
