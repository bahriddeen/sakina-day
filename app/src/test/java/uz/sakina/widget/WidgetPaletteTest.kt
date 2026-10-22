package uz.sakina.widget

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import uz.sakina.data.settings.AppSettings
import uz.sakina.data.settings.Appearance
import uz.sakina.ui.theme.ThemeCatalog

class WidgetPaletteTest {
    private val kale = ThemeCatalog.byKey("kale")

    @Test fun followsTheChosenTheme() {
        val p = WidgetPalette.of(AppSettings(theme = "kale", appearance = Appearance.SYSTEM))
        assertThat(p.light).isEqualTo(ThemeCatalog.colors(kale, dark = false))
        assertThat(p.dark).isEqualTo(ThemeCatalog.colors(kale, dark = true))
        assertThat(p.light.primary).isNotEqualTo(ThemeCatalog.colors(ThemeCatalog.Ink, dark = false).primary)
    }

    @Test fun lightAndDarkAppearanceIgnoreThePhonesDarkMode() {
        val light = WidgetPalette.of(AppSettings(theme = "kale", appearance = Appearance.LIGHT))
        assertThat(light.dark).isEqualTo(light.light)
        assertThat(light.light.isDark).isFalse()
        val dark = WidgetPalette.of(AppSettings(theme = "kale", appearance = Appearance.DARK))
        assertThat(dark.light).isEqualTo(dark.dark)
        assertThat(dark.dark.isDark).isTrue()
    }

    @Test fun anUnknownThemeFallsBackToInk() {
        assertThat(WidgetPalette.of(AppSettings(theme = "gone")).light).isEqualTo(ThemeCatalog.colors(ThemeCatalog.Ink, dark = false))
    }
}
