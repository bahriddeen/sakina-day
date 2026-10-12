package so.mindful.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import so.mindful.data.backup.BackupFile
import so.mindful.data.backup.BackupManager
import so.mindful.data.backup.BackupParseResult
import so.mindful.data.settings.AppSettings
import so.mindful.data.settings.LocationMode
import so.mindful.data.settings.ReminderMode
import so.mindful.data.settings.ReminderPref
import so.mindful.data.settings.SettingsRepository
import so.mindful.prayer.Prayer

data class SettingsUi(val settings: AppSettings, val prayersOn: Int, val canUndo: Boolean)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val backup: BackupManager,
    private val location: LocationProvider,
) : ViewModel() {

    val ui: StateFlow<SettingsUi?> = settings.settings
        .map { s -> SettingsUi(s, s.reminders.values.count { it.mode != ReminderMode.OFF }, backup.hasUndo()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    suspend fun update(transform: (AppSettings) -> AppSettings) = settings.update(transform)

    fun launchUpdate(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settings.update(transform) }
    }

    suspend fun setReminder(prayer: Prayer, transform: (ReminderPref) -> ReminderPref) = settings.update { s ->
        s.copy(reminders = s.reminders + (prayer to transform(s.reminders[prayer] ?: ReminderPref())))
    }

    /** Offline list first, then the platform geocoder for anything else. */
    suspend fun search(query: String): List<Place> {
        val offline = Cities.search(query)
        if (offline.isNotEmpty() || query.trim().length < 3) return offline
        return location.search(query)
    }

    suspend fun pickPlace(place: Place) = settings.update {
        it.copy(
            city = place.city,
            country = place.country,
            latitude = place.lat,
            longitude = place.lng,
            timezone = place.timezone ?: it.timezone,
            locationMode = LocationMode.MANUAL,
        )
    }

    suspend fun useCurrentLocation(): Boolean {
        val place = location.current() ?: return false
        pickPlace(place)
        settings.update { it.copy(locationMode = LocationMode.GPS) }
        return true
    }

    suspend fun exportJson(): String = backup.exportJson()

    fun parseBackup(json: String): BackupParseResult = backup.parse(json)

    suspend fun import(file: BackupFile) = backup.import(file)

    suspend fun reset() = backup.resetAll()

    suspend fun undo(): Boolean = backup.undoLast()
}
