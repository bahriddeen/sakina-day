package so.mindful.ui.habits

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlin.math.roundToInt
import so.mindful.R
import so.mindful.planner.HabitCell
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

val Flame = Color(0xFFE07B39)

/** Circular progress (0..1) with an optional label in the middle. */
@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    stroke: Dp = 5.dp,
    color: Color = Tokens.Ink,
    center: (@Composable () -> Unit)? = null,
) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(600), label = "ring")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx()
            val arc = Size(this.size.width - w, this.size.height - w)
            val topLeft = Offset(w / 2, w / 2)
            drawArc(Tokens.StripFaint, 0f, 360f, false, topLeft, arc, style = Stroke(w))
            if (animated > 0f) drawArc(color, -90f, 360f * animated, false, topLeft, arc, style = Stroke(w, cap = StrokeCap.Round))
        }
        center?.invoke()
    }
}

/** 🔥 current streak, grey when nothing is running. */
@Composable
fun StreakFlame(days: Int, modifier: Modifier = Modifier, big: Boolean = false) {
    val active = days > 0
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Outlined.LocalFireDepartment, null,
            tint = if (active) Flame else Tokens.Label,
            modifier = Modifier.size(if (big) 28.dp else 20.dp),
        )
        Text(
            "$days",
            style = (if (big) Type.Number else Type.BodyStrong.copy(fontSize = 20.sp)).copy(color = if (active) Tokens.Ink else Tokens.TextSecondary),
            modifier = Modifier.padding(start = 2.dp),
        )
    }
}

/**
 * GitHub-style year: columns are weeks (Monday at the top), darker = done.
 * Starts scrolled to the most recent weeks; tap a day to toggle it.
 */
@Composable
fun YearHeatmap(cells: List<HabitCell>, today: LocalDate, onTap: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    val scroll = rememberScrollState()
    LaunchedEffect(cells.size) { scroll.scrollTo(scroll.maxValue) }
    val dayNames = stringArrayResource(R.array.weekdays_min)
    val months = stringArrayResource(R.array.months)
    val weeks = cells.chunked(7)
    Row(modifier) {
        Column(Modifier.padding(top = 18.dp, end = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            for (i in 0 until 7) {
                Box(Modifier.height(13.dp), contentAlignment = Alignment.CenterStart) {
                    if (i % 2 == 0) Text(dayNames[i], style = Type.Label.copy(fontSize = 9.sp, letterSpacing = 0.sp))
                }
            }
        }
        Row(Modifier.horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            weeks.forEachIndexed { wi, week ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    val first = week.first().date
                    val showMonth = wi == 0 || first.dayOfMonth <= 7
                    Box(Modifier.height(15.dp).width(13.dp)) {
                        if (showMonth) {
                            Text(
                                months[first.monthValue - 1].take(3),
                                style = Type.Label.copy(fontSize = 9.sp, letterSpacing = 0.sp),
                                softWrap = false,
                                modifier = Modifier.wrapContentWidth(Alignment.Start, unbounded = true),
                            )
                        }
                    }
                    week.forEach { c ->
                        val shape = RoundedCornerShape(3.dp)
                        Box(
                            Modifier.size(13.dp).clip(shape)
                                .background(
                                    when {
                                        c.done -> Tokens.StripDone
                                        c.scheduled -> Tokens.StripMid
                                        else -> Tokens.StripFaint
                                    },
                                )
                                .then(if (c.date == today) Modifier.border(1.5.dp, Flame, shape) else Modifier)
                                .clickable { onTap(c.date) },
                        )
                    }
                }
            }
        }
    }
}

/** Strength 0..100% as a soft area line. */
@Composable
fun StrengthChart(points: List<Pair<LocalDate, Double>>, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (points.size < 2) return@Canvas
        val step = size.width / (points.size - 1)
        fun y(v: Double) = (size.height - v * size.height).toFloat()
        for (level in listOf(0.25, 0.5, 0.75)) {
            drawLine(Tokens.Border, Offset(0f, y(level)), Offset(size.width, y(level)), 1.dp.toPx())
        }
        val line = Path()
        points.forEachIndexed { i, (_, v) -> if (i == 0) line.moveTo(0f, y(v)) else line.lineTo(i * step, y(v)) }
        val area = Path().apply {
            addPath(line)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(area, Brush.verticalGradient(listOf(Tokens.Ink.copy(alpha = 0.14f), Color.Transparent)))
        drawPath(line, Tokens.Ink, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round))
        drawCircle(Flame, 4.dp.toPx(), Offset(size.width, y(points.last().second)))
    }
}

/** Success rate per weekday, Monday first; empty bar for days the habit never falls on. */
@Composable
fun WeekdayBars(rates: Map<Int, Double?>, modifier: Modifier = Modifier) {
    val names = stringArrayResource(R.array.weekdays_min)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        for (w in 1..7) {
            val r = rates[w]
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(r?.let { "${(it * 100).roundToInt()}%" } ?: "—", style = Type.Label.copy(fontSize = 10.sp, letterSpacing = 0.sp), textAlign = TextAlign.Center)
                Box(
                    Modifier.padding(vertical = 4.dp).width(22.dp).height(90.dp).clip(RoundedCornerShape(6.dp)).background(Tokens.StripFaint),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (r != null && r > 0) {
                        Box(Modifier.fillMaxWidth().fillMaxHeight(r.toFloat()).clip(RoundedCornerShape(6.dp)).background(if (r >= 0.7) Tokens.StripDone else Tokens.StripMid))
                    }
                }
                Text(names[w - 1], style = Type.Secondary.copy(fontSize = 12.sp))
            }
        }
    }
}
