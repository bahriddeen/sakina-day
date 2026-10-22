package uz.sakina.widget

import android.content.Context
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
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
import androidx.glance.unit.ColorProvider
import kotlin.math.roundToInt
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import uz.sakina.R
import uz.sakina.focus.FocusMode
import uz.sakina.focus.platform.FocusController
import uz.sakina.ui.theme.MindfulColors

/**
 * Home-screen widget for the Pomodoro mini-app: start, pause, skip and the time left without opening the app.
 * Wide (4×2) it shows the round, the task and a progress bar; square (2×2) a ring; one row high (4×1) a strip.
 */
class FocusWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val e = entry(context)
        val data = focusData(e)
        val initial = data.first()
        val settings = e.settings().current()
        provideContent {
            val current by remember { data }.collectAsState(initial)
            ThemedWidget(e.settings().settings, settings) { FocusContent(context, current) }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { FocusContent(context, WidgetSamples.focus(context), preview = true) }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun focusData(e: WidgetEntryPoint): Flow<FocusWidgetData> =
        e.dayState().day.flatMapLatest { (today, zone) ->
            combine(
                e.focus().timer,
                e.focus().settings,
                e.focus().sessionsSince(today.atStartOfDay(zone).toInstant()),
                e.dayState().state,
            ) { timer, settings, sessions, s ->
                // The actual time, not the minute tick's: the countdown starts from it, and a tap seconds into a
                // minute would otherwise show up to a minute too much (25:36 for a 25-minute session).
                FocusWidgetModel.build(timer, settings, sessions.map { it.session }, e.clock().instant(), s.zone)
            }
        }
}

@Composable
internal fun FocusContent(context: Context, data: FocusWidgetData, preview: Boolean = false) {
    val size = LocalSize.current
    Box(
        GlanceModifier.fillMaxSize().appWidgetBackground()
            .background(ImageProvider(R.drawable.widget_card), ContentScale.FillBounds, ColorFilter.tint(WidgetColors.Card))
            .clickable(openApp(context, FocusController.FOCUS_ID)),
    ) {
        when {
            size.height < 110.dp -> Strip(context, data, preview)
            size.width < 250.dp -> Square(context, data, min(size.width, size.height), preview)
            else -> Wide(context, data, preview)
        }
    }
}

@Composable
private fun Wide(context: Context, data: FocusWidgetData, preview: Boolean) {
    Column(GlanceModifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp)) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(GlanceModifier.size(32.dp), contentAlignment = Alignment.Center) {
                Image(ImageProvider(R.drawable.widget_badge), null, GlanceModifier.size(32.dp), colorFilter = ColorFilter.tint(fill(data)))
                Image(ImageProvider(R.drawable.widget_glyph_timer), null, GlanceModifier.size(18.dp), colorFilter = ColorFilter.tint(WidgetColors.OnButton))
            }
            Spacer(GlanceModifier.width(10.dp))
            Column(GlanceModifier.defaultWeight()) {
                Text(roundLine(context, data), style = TextStyle(fontSize = 13.sp, color = label(data)), maxLines = 1)
                Text(title(context, data), style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = WidgetColors.Ink), maxLines = 1)
            }
            if (data.rounds <= MAX_DOTS) {
                Spacer(GlanceModifier.width(8.dp))
                Dots(data)
            }
        }
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight()) {
                Clock(data, 44f, live = !preview, modifier = GlanceModifier.fillMaxWidth())
                Text(subLine(context, data), style = TextStyle(fontSize = 13.sp, color = WidgetColors.Secondary), maxLines = 1)
            }
            Primary(context, data, 52.dp)
            Secondary(context, data)?.let { (glyph, action, description) ->
                Spacer(GlanceModifier.width(10.dp))
                RoundButton(glyph, null, action, description, 48.dp)
            }
        }
        Spacer(GlanceModifier.height(12.dp))
        LinearProgressIndicator(
            progress = 1f - data.left,
            modifier = GlanceModifier.fillMaxWidth().height(6.dp),
            color = fill(data),
            backgroundColor = WidgetColors.Track,
        )
    }
}

@Composable
private fun Square(context: Context, data: FocusWidgetData, side: Dp, preview: Boolean) {
    val ring = side - 24.dp
    Box(GlanceModifier.fillMaxSize().padding(10.dp)) {
        Text(
            context.getString(R.string.widget_focus_goal, data.doneToday, data.goal),
            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = WidgetColors.Secondary),
        )
    }
    Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AndroidRemoteViews(ringViews(context, data, data.left, LocalWidgetPalette.current), GlanceModifier.size(ring))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (data.status == FocusStatus.PAUSED) context.getString(R.string.widget_focus_paused_short) else modeName(context, data.mode),
                style = TextStyle(fontSize = (ring.value * 0.085f).coerceIn(11f, 15f).sp, color = label(data)),
                maxLines = 1,
            )
            Clock(data, (ring.value * 0.2f).coerceIn(20f, 40f), centred = true, live = !preview, modifier = GlanceModifier.width(ring * 0.8f))
            Spacer(GlanceModifier.height(6.dp))
            Primary(context, data, (ring.value * 0.3f).coerceIn(36f, 56f).dp)
        }
    }
}

@Composable
private fun Strip(context: Context, data: FocusWidgetData, preview: Boolean) {
    Row(GlanceModifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(GlanceModifier.size(46.dp), contentAlignment = Alignment.Center) {
            AndroidRemoteViews(ringViews(context, data, if (data.goal == 0) 0f else data.doneToday.toFloat() / data.goal, LocalWidgetPalette.current, goal = true), GlanceModifier.size(46.dp))
            Text(
                context.getString(R.string.widget_focus_goal, data.doneToday, data.goal),
                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = WidgetColors.Ink),
            )
        }
        Spacer(GlanceModifier.width(12.dp))
        Column(GlanceModifier.defaultWeight()) {
            if (data.status == FocusStatus.IDLE) {
                Text(context.getString(R.string.widget_focus_name), style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = WidgetColors.Ink), maxLines = 1)
                Text(
                    context.getString(R.string.widget_focus_focused_today, hoursMinutes(context, data.focusedTodayMs)),
                    style = TextStyle(fontSize = 13.sp, color = WidgetColors.Secondary),
                    maxLines = 1,
                )
            } else {
                Clock(data, 20f, live = !preview, modifier = GlanceModifier.fillMaxWidth())
                Text(roundLine(context, data), style = TextStyle(fontSize = 13.sp, color = label(data)), maxLines = 1)
            }
        }
        Spacer(GlanceModifier.width(8.dp))
        if (data.status == FocusStatus.IDLE) {
            Row(
                GlanceModifier.background(ImageProvider(R.drawable.widget_pill), ContentScale.FillBounds, ColorFilter.tint(fill(data)))
                    .padding(horizontal = 18.dp, vertical = 11.dp)
                    .clickable(focusAction(FocusOp.START)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(ImageProvider(R.drawable.widget_glyph_play), context.getString(R.string.focus_start), GlanceModifier.size(16.dp), colorFilter = ColorFilter.tint(WidgetColors.OnButton))
                Spacer(GlanceModifier.width(8.dp))
                Text(
                    context.getString(R.string.widget_focus_start_minutes, (data.plannedMs / 60_000).toInt()),
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = WidgetColors.OnButton),
                )
            }
        } else {
            Primary(context, data, 44.dp)
        }
    }
}

/** The time left: a self-ticking chronometer while running, plain text otherwise (and in a preview, which holds still). */
@Composable
private fun Clock(data: FocusWidgetData, sizeSp: Float, centred: Boolean = false, live: Boolean = true, modifier: GlanceModifier = GlanceModifier) {
    if (data.status == FocusStatus.RUNNING && live) {
        val views = RemoteViews(LocalContext.current.packageName, R.layout.widget_focus_clock).apply {
            setChronometer(R.id.widget_clock, SystemClock.elapsedRealtime() + data.remainingMs, null, true)
            setChronometerCountDown(R.id.widget_clock, true)
            setTextViewTextSize(R.id.widget_clock, TypedValue.COMPLEX_UNIT_SP, sizeSp)
            if (centred) setInt(R.id.widget_clock, "setGravity", Gravity.CENTER_HORIZONTAL)
            // Drawn outside Glance, so its colour is set here: the layout's resource colour follows the phone's dark
            // mode, and with the app set to Dark on a light phone the countdown was near-black on the dark card.
            setTextColor(R.id.widget_clock, LocalWidgetPalette.current, LocalContext.current) { it.onSurface }
        }
        // Stretched to the room it has: the chronometer sets its text after it is measured.
        AndroidRemoteViews(views, modifier)
    } else {
        Text(
            FocusController.mmss(data.remainingMs),
            style = TextStyle(
                fontSize = sizeSp.sp,
                fontWeight = FontWeight.Bold,
                color = if (data.status == FocusStatus.PAUSED) WidgetColors.Secondary else WidgetColors.Ink,
            ),
            maxLines = 1,
        )
    }
}

/** Start, pause or resume, filled in the session's colour. */
@Composable
private fun Primary(context: Context, data: FocusWidgetData, size: Dp) {
    val (glyph, op, description) = when (data.status) {
        FocusStatus.IDLE -> Triple(R.drawable.widget_glyph_play, FocusOp.START, R.string.focus_start)
        FocusStatus.RUNNING -> Triple(R.drawable.widget_glyph_pause, FocusOp.PAUSE, R.string.focus_pause)
        FocusStatus.PAUSED -> Triple(R.drawable.widget_glyph_play, FocusOp.RESUME, R.string.focus_resume)
    }
    // Paused, only the ring and bar go grey: Resume stays ink, as it is what to press.
    RoundButton(glyph, if (data.status == FocusStatus.PAUSED) WidgetColors.Button else fill(data), focusAction(op), context.getString(description), size)
}

/** Skip while running, stop while paused; nothing before a session starts. */
private fun Secondary(context: Context, data: FocusWidgetData): Triple<Int, Action, String>? = when (data.status) {
    FocusStatus.IDLE -> null
    FocusStatus.RUNNING -> Triple(R.drawable.widget_glyph_skip, focusAction(FocusOp.SKIP), context.getString(R.string.focus_skip))
    FocusStatus.PAUSED -> Triple(R.drawable.widget_stop, focusAction(FocusOp.RESET), context.getString(R.string.focus_reset))
}

/** A filled disc ([fill]), or an outlined one when [fill] is null (the outline colour with the card's inside). */
@Composable
private fun RoundButton(glyph: Int, fill: ColorProvider?, action: Action, description: String, size: Dp) {
    Box(
        GlanceModifier.size(size)
            .background(ImageProvider(R.drawable.widget_badge), ContentScale.FillBounds, ColorFilter.tint(fill ?: WidgetColors.Outline))
            .clickable(action),
        contentAlignment = Alignment.Center,
    ) {
        if (fill == null) Disc(size - 3.dp, WidgetColors.Card)
        Image(
            ImageProvider(glyph), description,
            GlanceModifier.size(if (glyph == R.drawable.widget_stop) size * 0.26f else size * 0.42f),
            colorFilter = ColorFilter.tint(if (fill != null) WidgetColors.OnButton else WidgetColors.Ink),
        )
    }
}

@Composable
private fun Disc(size: Dp, color: ColorProvider) {
    Image(ImageProvider(R.drawable.widget_badge), null, GlanceModifier.size(size), colorFilter = ColorFilter.tint(color))
}

/** One dot per focus round before the long break. */
@Composable
private fun Dots(data: FocusWidgetData) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        repeat(data.rounds) { i ->
            if (i > 0) Spacer(GlanceModifier.width(5.dp))
            Box(GlanceModifier.size(9.dp), contentAlignment = Alignment.Center) {
                Disc(9.dp, if (i < data.filledRounds) WidgetColors.Button else WidgetColors.Secondary)
                if (i >= data.filledRounds) Disc(6.dp, WidgetColors.Card)
            }
        }
    }
}

/** The ring in the session's colour on a pale track, both from the theme (Android 12 and later). */
private fun ringViews(context: Context, data: FocusWidgetData, share: Float, palette: WidgetPalette, goal: Boolean = false): RemoteViews {
    val layout = when {
        goal -> R.layout.widget_focus_ring_focus
        data.status == FocusStatus.PAUSED -> R.layout.widget_focus_ring_paused
        data.isBreak -> R.layout.widget_focus_ring_break
        else -> R.layout.widget_focus_ring_focus
    }
    return RemoteViews(context.packageName, layout).apply {
        setProgressBar(R.id.widget_ring, 1000, (share * 1000).roundToInt(), false)
        tintRing(R.id.widget_ring, palette, track = { it.surfaceVariant }, progress = { c -> if (goal) c.primary else sessionColor(data, c) })
    }
}

/** The session's colour: the theme's for focus, green for a break, grey while paused. */
@Composable
private fun fill(data: FocusWidgetData): ColorProvider = when {
    data.status == FocusStatus.PAUSED -> WidgetColors.Paused
    data.isBreak -> WidgetColors.Break
    else -> WidgetColors.Button
}

private fun sessionColor(data: FocusWidgetData, c: MindfulColors): androidx.compose.ui.graphics.Color = when {
    data.status == FocusStatus.PAUSED -> c.disabled
    data.isBreak -> c.streakGreen
    else -> c.primary
}

/** The small line above the title: green in a break, grey otherwise. */
@Composable
private fun label(data: FocusWidgetData): ColorProvider =
    if (data.isBreak && data.status != FocusStatus.PAUSED) WidgetColors.Break else WidgetColors.Secondary

/** "Focus · 1 of 4", "Short break", or either after "Paused · ". */
private fun roundLine(context: Context, data: FocusWidgetData): String {
    val base = if (data.isBreak) modeName(context, data.mode)
    else context.getString(R.string.widget_focus_round, modeName(context, data.mode), data.round, data.rounds)
    return if (data.status == FocusStatus.PAUSED) context.getString(R.string.focus_paused) + " · " + base else base
}

private fun title(context: Context, data: FocusWidgetData): String = data.label ?: context.getString(
    when (data.mode) {
        FocusMode.FOCUS -> R.string.widget_focus_pick
        FocusMode.SHORT_BREAK -> R.string.widget_focus_short_hint
        FocusMode.LONG_BREAK -> R.string.widget_focus_long_hint
    },
)

/** Under the clock: when it ends while running; in a break, which focus round comes next; else today's count. */
private fun subLine(context: Context, data: FocusWidgetData): String = when {
    data.status == FocusStatus.RUNNING && data.endsAt != null -> context.getString(R.string.focus_ends_at, clockTime(data.endsAt, data.zone))
    data.isBreak -> context.getString(R.string.widget_focus_then, data.round, data.rounds)
    else -> context.getString(R.string.widget_focus_today, data.doneToday, data.goal)
}

private fun modeName(context: Context, mode: FocusMode): String = context.getString(
    when (mode) {
        FocusMode.FOCUS -> R.string.focus_mode_focus
        FocusMode.SHORT_BREAK -> R.string.focus_mode_short
        FocusMode.LONG_BREAK -> R.string.focus_mode_long
    },
)

private fun hoursMinutes(context: Context, ms: Long): String {
    val minutes = (ms / 60_000).toInt()
    return if (minutes >= 60) context.getString(R.string.widget_focus_hours_minutes, minutes / 60, minutes % 60)
    else context.getString(R.string.widget_focus_minutes, minutes)
}

private const val MAX_DOTS = 8

enum class FocusOp { START, PAUSE, RESUME, SKIP, RESET }

private fun focusAction(op: FocusOp): Action = actionRunCallback<FocusWidgetAction>(actionParametersOf(FocusWidgetAction.OP to op.name))

/** The widget's buttons run the same controller as the Pomodoro screen and the timer notification. */
class FocusWidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val controller = entry(context).focusController()
        when (parameters[OP]?.let { runCatching { FocusOp.valueOf(it) }.getOrNull() }) {
            FocusOp.START -> controller.start(label = null)
            FocusOp.PAUSE -> controller.pause()
            FocusOp.RESUME -> controller.resume()
            FocusOp.SKIP -> controller.skip()
            FocusOp.RESET -> controller.reset()
            null -> Unit
        }
    }

    companion object {
        val OP = ActionParameters.Key<String>("op")
    }
}

class FocusWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FocusWidget()

    override fun onUpdate(context: Context, appWidgetManager: android.appwidget.AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WidgetTicker.schedule(context)
    }
}
