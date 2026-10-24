package uz.sakina.ui.today

import uz.sakina.ui.icons.Cupertino
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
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
import uz.sakina.prayer.DaySchedule
import uz.sakina.prayer.Prayer
import uz.sakina.ui.prayerShort
import uz.sakina.ui.theme.LocalMindfulColors
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

private const val DAY_SECONDS = 24 * 3600.0

/**
 * 24-hour clock ring for one calendar day: midnight at the top, noon at the bottom, running clockwise.
 * The ring colour follows the sky (night navy, pre-dawn slate, day cream, dusk brown).
 * Each prayer's marker is an empty ring until it is ticked [prayed], then a filled circle with a check, like the
 * tick circles in the list below. Sunrise isn't prayed, so it stays a small plain ring.
 */
@Composable
fun PrayerDial(
    schedule: DaySchedule,
    now: Instant?,
    nextLabel: String,
    countdown: String,
    atLabel: String,
    modifier: Modifier = Modifier,
    prayed: Set<Prayer> = emptySet(),
) {
    val labels = Prayer.entries.associateWith { prayerShort(it) }
    val painters = mapOf(
        Prayer.FAJR to rememberVectorPainter(Cupertino.SunHaze),
        Prayer.SUNRISE to rememberVectorPainter(Cupertino.Sunrise),
        Prayer.DHUHR to rememberVectorPainter(Cupertino.SunMax),
        Prayer.ASR to rememberVectorPainter(Cupertino.SunMin),
        Prayer.MAGHRIB to rememberVectorPainter(Cupertino.Sunset),
        Prayer.ISHA to rememberVectorPainter(Cupertino.Moon),
    )
    val sunPainter = rememberVectorPainter(Cupertino.SunMaxFill)
    val moonPainter = rememberVectorPainter(Cupertino.MoonFill)
    // Ink, not the theme's colour: the ring has its own sky colours, and a raspberry or blue marker fights them.
    val markerInk = Tokens.Ink
    val onMarkerInk = LocalMindfulColors.current.surface
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 12.sp, color = Tokens.TextSecondary)
    val c = LocalMindfulColors.current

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
                0f to c.dialIsha,
                f.getValue(Prayer.FAJR) * 0.7f to c.dialNight,
                f.getValue(Prayer.FAJR) to c.dialPreDawn,
                f.getValue(Prayer.SUNRISE) to c.dialDawn,
                f.getValue(Prayer.DHUHR) to c.dialDay,
                f.getValue(Prayer.ASR) to c.dialAfternoon,
                (f.getValue(Prayer.MAGHRIB) - 0.01f) to lerp(c.dialAfternoon, c.dialDusk, 0.6f),
                f.getValue(Prayer.MAGHRIB) to c.dialDusk,
                f.getValue(Prayer.ISHA) to c.dialIsha,
                1f to c.dialIsha,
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
                when {
                    p == Prayer.SUNRISE -> {
                        drawCircle(c.surface, 7.dp.toPx(), at)
                        drawCircle(c.onSurfaceVariant, 7.dp.toPx(), at, style = Stroke(1.5.dp.toPx()))
                    }
                    p in prayed -> {
                        drawCircle(markerInk, 12.dp.toPx(), at)
                        // A bold drawn tick: the font's checkmark is too thin at this size.
                        val u = 12.dp.toPx()
                        val tick = Path().apply {
                            moveTo(at.x - 0.38f * u, at.y + 0.02f * u)
                            lineTo(at.x - 0.1f * u, at.y + 0.3f * u)
                            lineTo(at.x + 0.4f * u, at.y - 0.28f * u)
                        }
                        drawPath(tick, onMarkerInk, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                    else -> {
                        drawCircle(c.surface, 12.dp.toPx(), at)
                        drawCircle(markerInk, 10.75.dp.toPx(), at, style = Stroke(2.5.dp.toPx()))
                    }
                }

                // The label's nearest edge sits a fixed gap outside the marker, whatever its length: the block is
                // pushed outward by half its own size, so long names ("Bomdod") don't spread back over the ring.
                val text = measurer.measure(labels.getValue(p), labelStyle)
                val iconSize = 15.dp.toPx()
                val blockWidth = maxOf(iconSize, text.size.width.toFloat())
                val blockHeight = iconSize + 2.dp.toPx() + text.size.height
                val angle = Math.toRadians(fr * 360.0 - 90.0)
                val base = point(fr, radius + 15.dp.toPx())
                val cx = base.x + blockWidth / 2 * cos(angle).toFloat()
                val cy = base.y + blockHeight / 2 * sin(angle).toFloat()
                val top = cy - blockHeight / 2
                drawIcon(painters.getValue(p), Offset(cx - iconSize / 2, top), iconSize, c.onSurfaceVariant)
                drawText(text, topLeft = Offset(cx - text.size.width / 2, top + iconSize + 2.dp.toPx()))
            }

            // "Now" marker: gold sun with a soft halo.
            if (now != null && now >= schedule.start && now < schedule.end) {
                val at = point(fraction(now), radius)
                // From Maghrib until sunrise the marker is a white moon on the night colour, by day a white sun on gold.
                val night = isNight(schedule, now)
                val disc = if (night) c.dialIsha else c.gold
                drawCircle(disc.copy(alpha = 0.16f), 24.dp.toPx(), at)
                drawCircle(c.surface, 17.dp.toPx(), at)
                drawCircle(disc, 13.dp.toPx(), at)
                val s = 15.dp.toPx()
                drawIcon(if (night) moonPainter else sunPainter, Offset(at.x - s / 2, at.y - s / 2), s, Color.White)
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
