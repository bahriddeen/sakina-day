package uz.sakina.alarm.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import uz.sakina.ui.theme.ThemeCatalog

/** Words in the Alarm can be read in every theme, light and dark (WCAG AA). */
class AlarmLookTest {
    private fun ratio(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    @Test fun textReadsInEveryTheme() {
        for (spec in ThemeCatalog.all) for (dark in listOf(false, true)) {
            val p = alarmPalette(ThemeCatalog.colors(spec, dark))
            val where = "${spec.key} ${if (dark) "dark" else "light"}"
            for ((name, fg, bg) in listOf(
                Triple("ink on page", p.ink, p.page), Triple("ink on card", p.ink, p.card), Triple("ink on fill", p.ink, p.fill),
                Triple("secondary on page", p.secondary, p.page), Triple("secondary on card", p.secondary, p.card),
                Triple("accent on page", p.accent, p.page), Triple("accent on card", p.accent, p.card),
                Triple("danger on card", p.danger, p.card), Triple("on accent", p.onAccent, p.accentFill),
            )) assertWithMessage("$name, $where").that(ratio(fg, bg)).isAtLeast(4.5)
        }
    }

    @Test fun theRingingPageReads() {
        for ((name, fg, bg) in listOf(
            Triple("ink", RingColors.Ink, RingColors.Page), Triple("ink on fill", RingColors.Ink, RingColors.Fill), Triple("secondary", RingColors.Secondary, RingColors.Page),
            Triple("secondary on fill", RingColors.Secondary, RingColors.Fill), Triple("accent", RingColors.Accent, RingColors.Page),
            Triple("on accent", RingColors.OnAccent, RingColors.Accent), Triple("wrong", RingColors.Wrong, RingColors.Page),
        )) assertWithMessage(name).that(ratio(fg, bg)).isAtLeast(4.5)
    }
}
