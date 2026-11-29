package uz.sakina.ui.settings

import android.location.Address
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.util.Locale
import org.junit.Test
import org.junit.runner.RunWith

/** Town names from the phone's geocoder move to the new alphabet only when they are Uzbek ones. */
@RunWith(AndroidJUnit4::class)
class PlaceNameTest {
    private val uzbek = Locale.forLanguageTag("uz")
    private fun address(code: String) = Address(uzbek).apply { countryCode = code }

    @Test fun aTownInUzbekistanIsRespeltWhicheverApostropheItComesWith() {
        for (name in listOf("Shofirkon Gʻijduvon", "Shofirkon G‘ijduvon", "Shofirkon G’ijduvon", "Shofirkon G'ijduvon")) {
            assertThat(address("UZ").shownName(name, uzbek)).isEqualTo("Şofirkon Ğijduvon")
        }
    }

    @Test fun aForeignTownKeepsItsOwnSpelling() {
        assertThat(address("US").shownName("Washington", uzbek)).isEqualTo("Washington")
        assertThat(address("DE").shownName("München", uzbek)).isEqualTo("München")
    }

    @Test fun outsideUzbekNothingChanges() {
        assertThat(address("UZ").shownName("Shofirkon", Locale.ENGLISH)).isEqualTo("Shofirkon")
        assertThat(address("UZ").shownName(null, uzbek)).isNull()
    }
}
