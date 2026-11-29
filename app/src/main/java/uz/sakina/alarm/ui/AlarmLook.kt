package uz.sakina.alarm.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import uz.sakina.notes.ui.NotesFont
import uz.sakina.notes.ui.notesPalette
import uz.sakina.ui.theme.LocalMindfulColors
import uz.sakina.ui.theme.MindfulColors
import uz.sakina.ui.theme.ThemeCatalog

/**
 * The Alarm's own look, after the iPhone's clock: grouped grey page, large thin times and an orange accent, in light
 * and dark. The orange stays with the Ink theme; a colour theme lends its accent instead, as in Notes.
 */
@Immutable
data class AlarmPalette(
    val page: Color,
    val card: Color,
    val ink: Color,
    /** Second lines, and the time of an alarm that is off. */
    val secondary: Color,
    /** Marks and chevrons, never words. */
    val tertiary: Color,
    val separator: Color,
    val fill: Color,
    /** The accent as text or a thin mark on [page] and [card]. */
    val accent: Color,
    /** The accent as a filled shape, with [onAccent] on it: the iPhone's own orange, too light for words. */
    val accentFill: Color,
    val onAccent: Color,
    /** A switch that is on: the iPhone's green, in every theme. */
    val on: Color,
    val danger: Color,
    val isDark: Boolean,
)

fun alarmPalette(app: MindfulColors): AlarmPalette {
    val notes = notesPalette(app)
    val orange = app.themeKey == ThemeCatalog.Ink.key
    return AlarmPalette(
        page = notes.page, card = notes.card, ink = notes.ink,
        secondary = if (app.isDark) Color(0xFF9C9CA3) else Color(0xFF66666B),
        tertiary = notes.tertiary, separator = notes.separator, fill = notes.fill,
        accent = when { !orange -> readable(app.secondary, notes.page, app.isDark); app.isDark -> Color(0xFFFF9F0A); else -> Color(0xFFB05000) },
        accentFill = when { !orange -> app.primary; app.isDark -> Color(0xFFFF9F0A); else -> Color(0xFFFF9500) },
        onAccent = if (orange) Color(0xFF1C1500) else app.onPrimary,
        on = Color(0xFF34C759),
        danger = if (app.isDark) Color(0xFFFF6961) else Color(0xFFC5281C),
        isDark = app.isDark,
    )
}

/** [color] nudged darker (lighter in the dark) until it reads as text on [page]: themes choose it for white cards. */
private fun readable(color: Color, page: Color, dark: Boolean): Color =
    generateSequence(color) { lerp(it, if (dark) Color.White else Color.Black, 0.04f) }.take(20).first { c ->
        val (hi, lo) = listOf(c.luminance(), page.luminance()).sortedDescending()
        (hi + 0.05f) / (lo + 0.05f) >= 4.5f
    }

private val palettes: Map<Pair<String, Boolean>, AlarmPalette> =
    ThemeCatalog.all.flatMap { spec -> listOf(false, true).map { dark -> (spec.key to dark) to alarmPalette(ThemeCatalog.colors(spec, dark)) } }.toMap()

object AlarmColors {
    private val p: AlarmPalette
        @Composable @ReadOnlyComposable get() = LocalMindfulColors.current.let { palettes[it.themeKey to it.isDark] ?: alarmPalette(it) }

    val Page: Color @Composable @ReadOnlyComposable get() = p.page
    val Card: Color @Composable @ReadOnlyComposable get() = p.card
    val Ink: Color @Composable @ReadOnlyComposable get() = p.ink
    val Secondary: Color @Composable @ReadOnlyComposable get() = p.secondary
    val Tertiary: Color @Composable @ReadOnlyComposable get() = p.tertiary
    val Separator: Color @Composable @ReadOnlyComposable get() = p.separator
    val Fill: Color @Composable @ReadOnlyComposable get() = p.fill
    val Accent: Color @Composable @ReadOnlyComposable get() = p.accent
    val AccentFill: Color @Composable @ReadOnlyComposable get() = p.accentFill
    val OnAccent: Color @Composable @ReadOnlyComposable get() = p.onAccent
    val On: Color @Composable @ReadOnlyComposable get() = p.on
    val Danger: Color @Composable @ReadOnlyComposable get() = p.danger
}

/** The ringing page is always black, whatever the theme: it opens in the dark, before the settings can be read. */
object RingColors {
    val Page = Color.Black
    val Ink = Color.White
    val Secondary = Color(0xFFAEAEB2)
    val Accent = Color(0xFFFF9F0A)
    val OnAccent = Color(0xFF1C1500)
    val Fill = Color(0xFF2C2C2E)
    val Right = Color(0xFF30D158)
    val Wrong = Color(0xFFFF6961)
}

object AlarmType {
    private fun t(size: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(fontFamily = NotesFont, fontSize = size.sp, fontWeight = weight, letterSpacing = 0.sp)

    /** Figures that keep their width, so a running clock doesn't wobble. */
    private fun figures(size: Int, weight: FontWeight) = t(size, weight).copy(fontFeatureSettings = "tnum")

    val LargeTitle = t(34, FontWeight.Bold)
    val Section = t(20, FontWeight.Bold)
    val Headline = t(17, FontWeight.SemiBold)
    val Body = t(17)
    val Subhead = t(15)
    val Footnote = t(13)
    val RowTime = figures(52, FontWeight.Normal)
    val RingTime = figures(88, FontWeight.Normal)
    val Wheel = figures(23, FontWeight.Normal)
    val WheelSmall = figures(17, FontWeight.Normal)
    val Count = figures(80, FontWeight.Medium)
    val Problem = figures(44, FontWeight.Medium)
    val Key = figures(30, FontWeight.Normal)
}
