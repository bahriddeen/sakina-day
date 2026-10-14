package so.mindful.notes.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import so.mindful.ui.theme.ThemeCatalog

class NotesPaletteTest {
    private fun notes(key: String, dark: Boolean) = notesPalette(ThemeCatalog.colors(ThemeCatalog.byKey(key), dark))

    @Test fun inkKeepsTheYellowAccentInBothAppearances() {
        assertThat(notes("ink", dark = false).accent).isEqualTo(androidx.compose.ui.graphics.Color(0xFFDD9F00))
        assertThat(notes("ink", dark = true).accent).isEqualTo(androidx.compose.ui.graphics.Color(0xFFE8B21A))
    }

    @Test fun colourThemesLendNotesTheirAccent() {
        val kale = ThemeCatalog.colors(ThemeCatalog.byKey("kale"), dark = false)
        assertThat(notes("kale", dark = false).accent).isEqualTo(kale.secondary)
        assertThat(notes("kale", dark = false).onAccent).isEqualTo(kale.onPrimary)
        val blueberryDark = ThemeCatalog.colors(ThemeCatalog.byKey("blueberry"), dark = true)
        assertThat(notes("blueberry", dark = true).accent).isEqualTo(blueberryDark.secondary)
    }

    @Test fun darkAppearanceUsesDarkNeutrals() {
        val dark = notes("lavender", dark = true)
        assertThat(dark.isDark).isTrue()
        assertThat(dark.page).isEqualTo(androidx.compose.ui.graphics.Color(0xFF000000))
        assertThat(notes("lavender", dark = false).card).isEqualTo(androidx.compose.ui.graphics.Color.White)
    }
}
