package uz.sakina.ui.onboarding

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.data.settings.AppSettings
import uz.sakina.data.settings.LocationMode
import uz.sakina.ui.settings.Cities
import uz.sakina.ui.settings.LocationProvider
import uz.sakina.ui.settings.Place
import uz.sakina.ui.settings.ZoneSource
import uz.sakina.testing.TestEnv

private class FakeLocation(private val here: Place?) : LocationProvider {
    override suspend fun current(): Place? = here
    override suspend fun search(query: String): List<Place> = emptyList()
}

@RunWith(AndroidJUnit4::class)
class OnboardingTest {
    private val env = TestEnv()
    private val andijon = Place("Andijon", "Uzbekistan", 40.7821, 72.3442, "Asia/Tashkent")

    @After fun tearDown() = env.close()

    private fun vm(here: Place? = andijon) =
        env.vm { OnboardingViewModel(env.settings, FakeLocation(here), ZoneSource { ZoneId.of("Asia/Tashkent") }) }

    @Test fun onlyANewInstallWithoutACitySeesTheSetup() {
        assertThat(needsOnboarding(AppSettings())).isTrue()
        // Someone updating from an older version already has a city: no setup for them.
        assertThat(needsOnboarding(AppSettings(latitude = 41.3, longitude = 69.2, city = "Toshkent"))).isFalse()
        // Finished or skipped once: never again, even without a city.
        assertThat(needsOnboarding(AppSettings(onboardingDone = true))).isFalse()
    }

    @Test fun pickingACitySavesItLikeSettingsDoes(): Unit = runBlocking {
        vm().pick(andijon)
        val s = env.settings.current()
        assertThat(s.city).isEqualTo("Andijon")
        assertThat(s.latitude).isEqualTo(40.7821)
        assertThat(s.timezone).isEqualTo("Asia/Tashkent")
        assertThat(s.locationMode).isEqualTo(LocationMode.MANUAL)
    }

    @Test fun locatingSavesTheCurrentPlaceOrReportsThatItCouldNot(): Unit = runBlocking {
        assertThat(vm().locate()).isTrue()
        assertThat(env.settings.current().city).isEqualTo("Andijon")
        assertThat(env.settings.current().locationMode).isEqualTo(LocationMode.GPS)
        assertThat(vm(here = null).locate()).isFalse()
    }

    @Test fun finishingMarksTheSetupDone(): Unit = runBlocking {
        vm().finish()
        assertThat(needsOnboarding(env.settings.current())).isFalse()
    }

    @Test fun suggestedCitiesStartWithUzbekistan() {
        val names = Cities.suggested().map { it.city }
        assertThat(names).containsAtLeast("Toshkent", "Andijon", "Samarqand").inOrder()
        assertThat(names.size).isAtMost(10)
    }

    @Test fun choosingACityDuringTheSetupKeepsItOpenUntilItIsFinished() {
        val atLaunch = needsOnboarding(AppSettings())
        // City picked on step 3: the permissions step must still show.
        val withCity = AppSettings(latitude = 40.78, longitude = 72.34, city = "Andijon")
        assertThat(showSetup(atLaunch, withCity)).isTrue()
        assertThat(showSetup(atLaunch, withCity.copy(onboardingDone = true))).isFalse()
        // Someone who already had a city when the app opened never sees it.
        assertThat(showSetup(needsOnboarding(withCity), withCity)).isFalse()
    }
}
