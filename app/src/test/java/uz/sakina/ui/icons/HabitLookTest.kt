package uz.sakina.ui.icons

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Habits and books draw icons only, from twelve calm colours; what was picked before still shows. */
class HabitLookTest {
    @Test fun anEmojiPickedBeforeDrawsItsNearestIcon() {
        assertThat(IconCatalog.iconKey("emoji:🏃")).isEqualTo("material:run")
        assertThat(IconCatalog.iconKey("emoji:📖")).isEqualTo("material:quran")
        assertThat(IconCatalog.iconKey("material:walk")).isEqualTo("material:walk")
        // No counterpart: the area's icon is drawn instead.
        assertThat(IconCatalog.iconKey("emoji:✅")).isNull()
        assertThat(IconCatalog.iconKey(null)).isNull()
    }

    @Test fun everyEmojiMapsToAnIconThatExists() {
        for ((e, _) in IconCatalog.emoji) {
            val key = IconCatalog.iconKey("emoji:$e") ?: continue
            assertThat(IconCatalog.icon(key)).isNotNull()
        }
    }

    @Test fun twelveCalmColoursAreOfferedAndAnOlderPickStillShows() {
        assertThat(HabitPalette.calm).hasSize(12)
        assertThat(HabitPalette.calm.all { k -> HabitPalette.colors.any { it.first == k } }).isTrue()
        assertThat(HabitPalette.offered("teal")).isEqualTo(HabitPalette.calm)
        assertThat(HabitPalette.offered(null)).isEqualTo(HabitPalette.calm)
        assertThat(HabitPalette.offered("orange")).isEqualTo(listOf("orange") + HabitPalette.calm)
    }

    @Test fun everyPickerIconHasItsOwnKey() {
        val keys = IconCatalog.icons.map { it.key }
        assertThat(keys).containsNoDuplicates()
        assertThat(keys.size).isAtLeast(150)
    }
}
