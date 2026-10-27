package uz.sakina.ui.settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.data.settings.LocationMode
import uz.sakina.testing.TestEnv

@RunWith(AndroidJUnit4::class)
class TravelUpdaterTest {
    private val env = TestEnv() // settings: Tashkent, Asia/Tashkent, GPS mode
    private val london = Place("London", "United Kingdom", 51.5074, -0.1278, "Europe/London")
    private fun updater(phone: String, here: Place?) = TravelUpdater(
        env.settings,
        object : LocationProvider {
            override suspend fun current() = here
            override suspend fun search(query: String) = emptyList<Place>()
        },
        ZoneSource { ZoneId.of(phone) },
    )

    @After fun tearDown() = env.close()

    @Test fun sameZoneChangesNothing() = runBlocking {
        assertThat(updater("Asia/Tashkent", london).refreshIfZoneChanged()).isEqualTo(TravelResult.NO_CHANGE)
        assertThat(env.settings.current().city).isEqualTo("Tashkent")
    }

    @Test fun gpsModeRelocatesWhenThePhoneZoneChanges() = runBlocking {
        assertThat(updater("Europe/London", london).refreshIfZoneChanged()).isEqualTo(TravelResult.UPDATED)
        val s = env.settings.current()
        assertThat(s.city).isEqualTo("London")
        assertThat(s.timezone).isEqualTo("Europe/London")
        assertThat(s.latitude).isEqualTo(51.5074)
        assertThat(s.locationMode).isEqualTo(LocationMode.GPS)
    }

    // Android puts every Uzbek phone on Asia/Tashkent; the city list keeps Asia/Samarkand for the west (AUD-006).
    @Test fun aSamarkandCityOnAnUzbekPhoneIsNotTravel() = runBlocking {
        env.settings.update { it.copy(city = "Buxoro", timezone = "Asia/Samarkand", locationMode = LocationMode.MANUAL) }
        assertThat(updater("Asia/Tashkent", london).refreshIfZoneChanged()).isEqualTo(TravelResult.NO_CHANGE)
    }

    @Test fun manualCityOrNoFixNeedsTheUser() = runBlocking {
        assertThat(updater("Europe/London", null).refreshIfZoneChanged()).isEqualTo(TravelResult.NEEDS_ATTENTION)
        env.settings.update { it.copy(locationMode = LocationMode.MANUAL) }
        assertThat(updater("Europe/London", london).refreshIfZoneChanged()).isEqualTo(TravelResult.NEEDS_ATTENTION)
        assertThat(env.settings.current().city).isEqualTo("Tashkent")
    }
}
