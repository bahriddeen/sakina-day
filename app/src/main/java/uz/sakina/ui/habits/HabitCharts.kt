package uz.sakina.ui.habits

import uz.sakina.ui.icons.Cupertino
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
import uz.sakina.R
import uz.sakina.planner.HabitCell
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

val Flame = Color(0xFFE07B39)

/** 🔥 current streak, grey when nothing is running. */
@Composable
fun StreakFlame(days: Int, modifier: Modifier = Modifier, big: Boolean = false) {
    val active = days > 0
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Cupertino.Flame, null,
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
 * GitHub-style year: columns are weeks (the user's first day of the week at the top), darker = done.
 * Starts scrolled to the most recent weeks; tap a day to toggle it.
 */
@Composable
fun YearHeatmap(
    cells: List<HabitCell>,
    today: LocalDate,
    onTap: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Tokens.StripDone,
    slips: Set<LocalDate> = emptySet(),
) {
    val scroll = rememberScrollState()
    LaunchedEffect(cells.size) { scroll.scrollTo(scroll.maxValue) }
    val dayNames = stringArrayResource(R.array.weekdays_min)
    val months = stringArrayResource(R.array.months)
    val weeks = cells.chunked(7)
    Row(modifier) {
        Column(Modifier.padding(top = 18.dp, end = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val order = uz.sakina.planner.weekOrder(uz.sakina.ui.LocalWeekStart.current)
            for (i in 0 until 7) {
                Box(Modifier.height(13.dp), contentAlignment = Alignment.CenterStart) {
                    if (i % 2 == 0) Text(dayNames[order[i] - 1], style = Type.Label.copy(fontSize = 9.sp, letterSpacing = 0.sp))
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
                                        c.date in slips -> Tokens.Danger.copy(alpha = 0.55f)
                                        c.done -> color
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

/**
 * Strength 0..100% as a soft area curve, like the trends on Stats. Every day zigzags (up on a tick, down on a
 * miss), so the curve runs through about [STRENGTH_POINTS] evenly spaced days, the first and today always among them.
 */
@Composable
fun StrengthChart(points: List<Pair<LocalDate, Double>>, modifier: Modifier = Modifier, color: Color = Tokens.Ink) {
    val grid = Tokens.Border
    Canvas(modifier) {
        if (points.size < 2) return@Canvas
        fun y(v: Double) = (size.height - v * size.height).toFloat()
        for (level in listOf(0.25, 0.5, 0.75)) {
            drawLine(grid, Offset(0f, y(level)), Offset(size.width, y(level)), 1.dp.toPx())
        }
        val sampled = sampleEvenly(points.map { it.second }, STRENGTH_POINTS)
        val line = uz.sakina.ui.components.smoothPath(size.width / (sampled.size - 1), sampled.map(::y))
        val area = Path().apply {
            addPath(line)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.14f), Color.Transparent)))
        drawPath(line, color, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round))
        drawCircle(Flame, 4.dp.toPx(), Offset(size.width, y(points.last().second)))
    }
}

/** About [n] values spread evenly over [values], keeping the first and the last. */
internal fun sampleEvenly(values: List<Double>, n: Int): List<Double> {
    if (values.size <= n) return values
    return List(n) { i -> values[(i * (values.size - 1).toDouble() / (n - 1)).roundToInt()] }
}

private const val STRENGTH_POINTS = 16

/** Success rate per weekday, in the order of the user's week; empty bar for days the habit never falls on. */
@Composable
fun WeekdayBars(rates: Map<Int, Double?>, modifier: Modifier = Modifier, color: Color = Tokens.StripDone) {
    val names = stringArrayResource(R.array.weekdays_min)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        for (w in uz.sakina.planner.weekOrder(uz.sakina.ui.LocalWeekStart.current)) {
            val r = rates[w]
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Text(r?.let { "${(it * 100).roundToInt()}%" } ?: "—", style = Type.Label.copy(fontSize = 10.sp, letterSpacing = 0.sp), textAlign = TextAlign.Center)
                Box(
                    Modifier.padding(vertical = 4.dp).width(22.dp).height(90.dp).clip(RoundedCornerShape(6.dp)).background(Tokens.StripFaint),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (r != null && r > 0) {
                        Box(Modifier.fillMaxWidth().fillMaxHeight(r.toFloat()).clip(RoundedCornerShape(6.dp)).background(if (r >= 0.7) color else color.copy(alpha = 0.4f)))
                    }
                }
                Text(names[w - 1], style = Type.Secondary.copy(fontSize = 12.sp))
            }
        }
    }
}
