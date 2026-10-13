package so.mindful.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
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
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import so.mindful.MainActivity
import so.mindful.R
import so.mindful.data.PlannerRepository
import so.mindful.data.settings.SettingsRepository
import so.mindful.planner.OccurrenceStatus
import so.mindful.ui.state.DayState
import so.mindful.ui.state.DayStateSource

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun planner(): PlannerRepository
    fun settings(): SettingsRepository
    fun clock(): Clock
    fun dayState(): DayStateSource
}

private fun entry(context: Context) = EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)

private val Page = Color(0xFFFAFBF6)
private val Ink = Color(0xFF161614)
private val Secondary = Color(0xFF9B9C97)
private val Track = Color(0xFFEDEEE9)
private val Box = Color(0xFFDCDCD6)

/** Home-screen widget: today's habits, tick them without opening the app. */
class HabitsWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val e = entry(context)
        val data = widgetData(e)
        val initial = data.first()
        // provideGlance runs once per session; updates must flow through composition state, or a tick
        // (or midnight) re-composes the same stale snapshot while the session is alive.
        provideContent {
            val current by remember { data }.collectAsState(initial)
            Content(context, current)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun widgetData(e: WidgetEntryPoint): Flow<WidgetData> =
        e.dayState().state.map { it.today }.distinctUntilChanged().flatMapLatest { today ->
            combine(
                e.planner().observeActivities(),
                e.planner().observeAllDone(),
                e.planner().observeAllSkipped(),
                e.planner().observeOverrides(today, today),
            ) { activities, done, skips, overrides ->
                val doneDates = done.groupBy { it.activityId }.mapValues { (_, v) -> v.map { it.date }.toSet() }
                val skipped = skips.groupBy { it.activityId }.mapValues { (_, v) -> v.map { it.date }.toSet() }
                val notToday = overrides
                    .filter { it.date == today && (it.status == OccurrenceStatus.SKIPPED || (it.movedToDate != null && it.movedToDate != today)) }
                    .map { it.activityId }
                    .toSet()
                HabitWidgetModel.build(today, activities, doneDates, notToday, skipped)
            }
        }

    @Composable
    private fun Content(context: Context, data: WidgetData) {
        Column(GlanceModifier.fillMaxSize().background(Page).cornerRadius(20.dp).padding(14.dp)) {
            Row(GlanceModifier.fillMaxWidth().clickable(actionStartActivity<MainActivity>()), verticalAlignment = Alignment.CenterVertically) {
                Text(context.getString(R.string.widget_title), style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = ColorProvider(Ink)))
                Spacer(GlanceModifier.defaultWeight())
                Text("${data.done}/${data.total}", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = ColorProvider(Ink)))
            }
            Spacer(GlanceModifier.height(8.dp))
            LinearProgressIndicator(
                progress = if (data.total == 0) 0f else data.done.toFloat() / data.total,
                modifier = GlanceModifier.fillMaxWidth().height(6.dp),
                color = ColorProvider(Ink),
                backgroundColor = ColorProvider(Track),
            )
            Spacer(GlanceModifier.height(8.dp))
            if (data.habits.isEmpty()) {
                Text(context.getString(R.string.widget_empty), style = TextStyle(fontSize = 14.sp, color = ColorProvider(Secondary)))
            } else {
                LazyColumn {
                    items(data.habits, itemId = { it.id }) { h ->
                        Row(
                            GlanceModifier.fillMaxWidth().padding(vertical = 6.dp)
                                .clickable(actionRunCallback<ToggleHabitAction>(actionParametersOf(ToggleHabitAction.ID to h.id))),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                GlanceModifier.size(22.dp).cornerRadius(6.dp).background(if (h.done) Ink else Box),
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    GlanceModifier.size(if (h.done) 22.dp else 18.dp).cornerRadius(5.dp).background(if (h.done) Ink else Color.White),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (h.done) Text("✓", style = TextStyle(fontSize = 13.sp, color = ColorProvider(Color.White), fontWeight = FontWeight.Bold))
                                }
                            }
                            Spacer(GlanceModifier.width(10.dp))
                            Text(
                                h.title,
                                maxLines = 1,
                                style = TextStyle(
                                    fontSize = 15.sp,
                                    color = ColorProvider(if (h.done) Secondary else Ink),
                                    textDecoration = if (h.done) TextDecoration.LineThrough else TextDecoration.None,
                                ),
                                modifier = GlanceModifier.defaultWeight(),
                            )
                            if (h.streak > 0) {
                                Text("🔥 ${h.streak}", style = TextStyle(fontSize = 13.sp, color = ColorProvider(Ink)))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Ticking a habit on the widget marks today's occurrence done (or undone). */
class ToggleHabitAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ID] ?: return
        val e = entry(context)
        val today = DayState.from(e.settings().current(), e.clock().instant()).today
        // The habit may have been deleted since the widget last drew; an override for it would violate the FK.
        if (e.planner().getActivity(id) == null) return HabitsWidget().updateAll(context)
        // Flip DONE only: "not open" also covers SKIPPED, which must not be cleared by a tick.
        val done = e.planner().statusOf(id, today) == OccurrenceStatus.DONE
        e.planner().setStatus(id, today, if (done) null else OccurrenceStatus.DONE, e.clock().instant())
        HabitsWidget().updateAll(context)
    }

    companion object {
        val ID = ActionParameters.Key<Long>("activityId")
    }
}

class HabitsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HabitsWidget()
}

/** Refreshes every placed widget; called when data changes, at midnight, and after reboot. */
@Singleton
class WidgetUpdater @Inject constructor(@ApplicationContext private val context: Context) {
    suspend fun refresh() = runCatching { HabitsWidget().updateAll(context) }
}
