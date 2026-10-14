package so.mindful.ui.theme

import androidx.compose.ui.graphics.Color
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlin.math.pow
import org.junit.Test

/** Every theme, light and dark, against WCAG 2.1 AA: 4.5:1 for text, 3:1 for icons, chevrons and placeholders. */
class ThemeCatalogTest {
    private fun channel(c: Float) = if (c <= 0.03928f) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    private fun luminance(c: Color) = 0.2126 * channel(c.red) + 0.7152 * channel(c.green) + 0.0722 * channel(c.blue)
    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(luminance(a), luminance(b)).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    private val all = ThemeCatalog.all.flatMap { spec -> listOf(false, true).map { dark -> spec to ThemeCatalog.colors(spec, dark) } }

    private fun check(name: String, fg: (MindfulColors) -> Color, bg: (MindfulColors) -> Color, min: Double) {
        for ((spec, c) in all) {
            val ratio = contrast(fg(c), bg(c))
            assertWithMessage("${spec.key} ${if (c.isDark) "dark" else "light"}: $name = ${"%.2f".format(ratio)}").that(ratio).isAtLeast(min)
        }
    }

    @Test fun textOnAccentFills() {
        check("onPrimary on primary", { it.onPrimary }, { it.primary }, 4.5)
        check("onPrimaryContainer on primaryContainer", { it.onPrimaryContainer }, { it.primaryContainer }, 4.5)
        check("onError on error", { it.onError }, { it.error }, 4.5)
        check("onDanger on danger", { it.onDanger }, { it.danger }, 4.5)
    }

    @Test fun textOnSurfaces() {
        check("onSurface on surface", { it.onSurface }, { it.surface }, 7.0)
        check("onBackground on background", { it.onBackground }, { it.background }, 7.0)
        check("onSurfaceVariant on surface", { it.onSurfaceVariant }, { it.surface }, 4.5)
        check("onSurfaceVariant on background", { it.onSurfaceVariant }, { it.background }, 4.5)
        check("secondary (accent text) on surface", { it.secondary }, { it.surface }, 4.5)
        check("secondary (accent text) on background", { it.secondary }, { it.background }, 4.5)
        check("navigationSelected on surface", { it.navigationSelected }, { it.surface }, 4.5)
        check("error text on surface", { it.error }, { it.surface }, 4.5)
        check("danger text on surface", { it.danger }, { it.surface }, 4.5)
    }

    @Test fun nonTextElements() {
        check("label on surface", { it.label }, { it.surface }, 3.0)
        check("primary (ticks, switches, rings) on surface", { it.primary }, { it.surface }, 3.0)
        check("checkboxChecked on surface", { it.checkboxChecked }, { it.surface }, 3.0)
        check("habit strip done on surface", { it.stripDone }, { it.surface }, 3.0)
    }

    @Test fun keysAreUniqueAndUnknownKeysFallBackToInk() {
        assertThat(ThemeCatalog.all.map { it.key }).containsNoDuplicates()
        assertThat(ThemeCatalog.all.map { it.key }).containsAtLeast("ink", "raspberry", "lavender", "blueberry", "kale", "tangerine", "moonstone")
        assertThat(ThemeCatalog.byKey("no-such-theme")).isEqualTo(ThemeCatalog.Ink)
        assertThat(ThemeCatalog.byKey(null)).isEqualTo(ThemeCatalog.Ink)
        assertThat(ThemeCatalog.byKey("kale").key).isEqualTo("kale")
    }

    /** The default theme must keep the app's original look (apart from the darker grey text). */
    @Test fun inkLightKeepsTheOriginalColours() {
        val c = ThemeCatalog.colors(ThemeCatalog.Ink, dark = false)
        assertThat(c.background).isEqualTo(Color(0xFFFAFBF6))
        assertThat(c.surface).isEqualTo(Color(0xFFFFFFFF))
        assertThat(c.onSurface).isEqualTo(Color(0xFF161614))
        assertThat(c.primary).isEqualTo(Color(0xFF1F1E1B))
        assertThat(c.stripDone).isEqualTo(Color(0xFF2A2722))
        assertThat(c.isDark).isFalse()
        assertThat(ThemeCatalog.colors(ThemeCatalog.Ink, dark = true).isDark).isTrue()
    }

    /** Derived accents match the hex values listed in docs/THEMES.md. */
    @Test fun derivedAccentsMatchTheDocs() {
        val kale = ThemeCatalog.colors(ThemeCatalog.byKey("kale"), dark = false)
        assertThat(kale.primaryContainer).isEqualTo(Color(0xFFE8EFE9))
        assertThat(kale.onPrimaryContainer).isEqualTo(Color(0xFF254B2C))
        assertThat(kale.stripMid).isEqualTo(Color(0xFFC5D8C9))
        val lavenderDark = ThemeCatalog.colors(ThemeCatalog.byKey("lavender"), dark = true)
        assertThat(lavenderDark.onPrimary).isEqualTo(Color(0xFF18151D))
        assertThat(lavenderDark.primaryContainer).isEqualTo(Color(0xFF413D49))
    }
}
