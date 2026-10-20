package uz.sakina.ui.onboarding

import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import uz.sakina.data.settings.AppSettings
import uz.sakina.data.settings.LocationMode
import uz.sakina.data.settings.SettingsRepository
import uz.sakina.ui.settings.Cities
import uz.sakina.ui.settings.LocationProvider
import uz.sakina.ui.settings.Place
import uz.sakina.ui.settings.ZoneSource
import uz.sakina.ui.settings.withPlace

/**
 * The first-run setup is for new installs only: nobody has chosen a city yet and it was never finished or skipped.
 * People updating from an older version already have a city, so they go straight to Today.
 */
fun needsOnboarding(s: AppSettings): Boolean = !s.onboardingDone && s.latitude == null

/**
 * Whether the setup is on screen now. [atLaunch] is [needsOnboarding] when the app opened: choosing a city during
 * the setup must not close it before the permissions step, so only finishing it does.
 */
fun showSetup(atLaunch: Boolean, s: AppSettings): Boolean = atLaunch && !s.onboardingDone

/** Language, city and permissions for someone opening the app for the first time. */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val location: LocationProvider,
    private val phoneZone: ZoneSource,
) : ViewModel() {

    /** The city chosen so far (by search or by location), shown on the permissions step. */
    val city: StateFlow<String?> = settings.settings.map { it.city.takeIf { c -> it.latitude != null && c.isNotBlank() } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Offline list first, then the platform geocoder for anything else (as in Settings). */
    suspend fun search(query: String): List<Place> {
        if (query.isBlank()) return Cities.suggested()
        val offline = Cities.search(query)
        if (offline.isNotEmpty() || query.trim().length < 3) return offline
        return location.search(query)
    }

    suspend fun pick(place: Place) = settings.update { it.withPlace(place, phoneZone) }

    /** The phone's current place as the city; false when location is off, denied or unavailable. */
    suspend fun locate(): Boolean {
        val place = location.current() ?: return false
        settings.update { it.withPlace(place, phoneZone).copy(locationMode = LocationMode.GPS) }
        return true
    }

    suspend fun setLanguage(code: String) = settings.update { it.copy(language = code) }

    suspend fun finish() = settings.update { it.copy(onboardingDone = true) }
}
