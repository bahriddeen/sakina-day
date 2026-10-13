package so.mindful.ui.today

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Duration
import java.time.Instant
import kotlin.math.cos
import kotlin.math.sin
import so.mindful.prayer.DaySchedule
import so.mindful.prayer.Prayer
import so.mindful.ui.prayerShort
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

private const val DAY_SECONDS = 24 * 3600.0

/**
 * 24-hour clock ring for one calendar day: midnight at the top, noon at the bottom, running clockwise.
 * The ring colour follows the sky (night navy, pre-dawn slate, day cream, dusk brown).
 */
@Composable
fun PrayerDial(
    schedule: DaySchedule,
    now: Instant?,
    nextLabel: String,
    countdown: String,
    atLabel: String,
    modifier: Modifier = Modifier,
) {
    val labels = Prayer.entries.associateWith { prayerShort(it) }
    val painters = mapOf(
        Prayer.FAJR to rememberVectorPainter(Icons.Outlined.WbTwilight),
        Prayer.SUNRISE to rememberVectorPainter(Icons.Outlined.WbSunny),
        Prayer.DHUHR to rememberVectorPainter(Icons.Outlined.LightMode),
        Prayer.ASR to rememberVectorPainter(Icons.Outlined.WbSunny),
        Prayer.MAGHRIB to rememberVectorPainter(Icons.Outlined.WbTwilight),
        Prayer.ISHA to rememberVectorPainter(Icons.Outlined.Bedtime),
    )
    val nowPainter = rememberVectorPainter(Icons.Outlined.LightMode)
    val measurer = rememberTextMeasurer()
    val labelStyle = remember { TextStyle(fontSize = 12.sp, color = Tokens.TextSecondary) }

    fun fraction(t: Instant) =
        (Duration.between(schedule.start, t).seconds / DAY_SECONDS).coerceIn(0.0, 1.0).toFloat()

    val f = Prayer.entries.associateWith { fraction(schedule.timeOf(it)) }

    Box(
        modifier.fillMaxWidth().aspectRatio(1.18f).semantics { contentDescription = "$nextLabel $countdown $atLabel" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxWidth().aspectRatio(1.18f)) {
            val stroke = 14.dp.toPx()
            val radius = size.height * 0.31f
            val center = Offset(size.width / 2, size.height / 2)

            // Ring, rotated so fraction 0 (midnight) sits at 12 o'clock.
            val stops = arrayOf(
                0f to Tokens.DialIsha,
                f.getValue(Prayer.FAJR) * 0.7f to Tokens.DialNight,
                f.getValue(Prayer.FAJR) to Tokens.DialPreDawn,
                f.getValue(Prayer.SUNRISE) to Tokens.DialDawn,
                f.getValue(Prayer.DHUHR) to Tokens.DialDay,
                f.getValue(Prayer.ASR) to Tokens.DialAfternoon,
                (f.getValue(Prayer.MAGHRIB) - 0.01f) to lerp(Tokens.DialAfternoon, Tokens.DialDusk, 0.6f),
                f.getValue(Prayer.MAGHRIB) to Tokens.DialDusk,
                f.getValue(Prayer.ISHA) to Tokens.DialIsha,
                1f to Tokens.DialIsha,
            ).sortedBy { it.first }.toTypedArray()
            rotate(-90f, center) {
                drawCircle(
                    brush = Brush.sweepGradient(*stops, center = center),
                    radius = radius,
                    center = center,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt),
                )
            }

            fun point(fr: Float, r: Float): Offset {
                val a = Math.toRadians(fr * 360.0 - 90.0)
                return Offset(center.x + (r * cos(a)).toFloat(), center.y + (r * sin(a)).toFloat())
            }

            // Prayer markers with icon + short name outside the ring.
            for (p in Prayer.entries) {
                val fr = f.getValue(p)
                val at = point(fr, radius)
                drawCircle(Color.White, 10.dp.toPx(), at)
                drawCircle(Color(0xFF6B6B66), 10.dp.toPx(), at, style = Stroke(1.5.dp.toPx()))
                drawCircle(Tokens.Gold, 3.6.dp.toPx(), at)

                val labelAt = point(fr, radius + 30.dp.toPx())
                val text = measurer.measure(labels.getValue(p), labelStyle)
                val iconSize = 15.dp.toPx()
                val blockHeight = iconSize + 2.dp.toPx() + text.size.height
                val top = labelAt.y - blockHeight / 2
                drawIcon(painters.getValue(p), Offset(labelAt.x - iconSize / 2, top), iconSize, Tokens.TextSecondary)
                drawText(text, topLeft = Offset(labelAt.x - text.size.width / 2, top + iconSize + 2.dp.toPx()))
            }

            // "Now" marker: gold sun with a soft halo.
            if (now != null && now >= schedule.start && now < schedule.end) {
                val at = point(fraction(now), radius)
                drawCircle(Tokens.Gold.copy(alpha = 0.16f), 24.dp.toPx(), at)
                drawCircle(Color.White, 17.dp.toPx(), at)
                drawCircle(Tokens.Gold, 13.dp.toPx(), at)
                val s = 13.dp.toPx()
                drawIcon(nowPainter, Offset(at.x - s / 2, at.y - s / 2), s, Color.White)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(nextLabel, style = Type.Label.copy(letterSpacing = 2.sp, color = Tokens.TextSecondary))
            Text(countdown, style = Type.Big)
            Text(atLabel, style = Type.Label.copy(letterSpacing = 2.sp, color = Tokens.TextSecondary))
        }
    }
}

private fun DrawScope.drawIcon(painter: Painter, topLeft: Offset, size: Float, tint: Color) {
    translate(topLeft.x, topLeft.y) {
        with(painter) { draw(Size(size, size), colorFilter = ColorFilter.tint(tint)) }
    }
}
