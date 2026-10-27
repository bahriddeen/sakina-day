package uz.sakina.ui.settings

import android.database.sqlite.SQLiteException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uz.sakina.data.backup.BackupFile
import uz.sakina.data.backup.BackupManager
import uz.sakina.data.backup.BackupParseResult
import uz.sakina.data.settings.AppSettings
import uz.sakina.data.settings.LocationMode
import uz.sakina.data.settings.ReminderMode
import uz.sakina.data.settings.ReminderPref
import uz.sakina.data.settings.SettingsRepository
import uz.sakina.prayer.Prayer

data class SettingsUi(val settings: AppSettings, val prayersOn: Int, val canUndo: Boolean)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val backup: BackupManager,
    private val location: LocationProvider,
    private val phoneZone: ZoneSource,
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

    suspend fun pickPlace(place: Place) = settings.update { it.withPlace(place, phoneZone) }

    suspend fun useCurrentLocation(): Boolean {
        val place = location.current() ?: return false
        pickPlace(place)
        settings.update { it.copy(locationMode = LocationMode.GPS) }
        return true
    }

    suspend fun exportJson(): String = backup.exportJson()

    suspend fun parseBackup(json: String): BackupParseResult = withContext(Dispatchers.Default) { backup.parse(json) }

    /** False when the database refuses the file (say, an id used twice); the import's transaction then changed nothing. */
    suspend fun import(file: BackupFile): Boolean = try {
        backup.import(file)
        true
    } catch (e: SQLiteException) {
        false
    }

    suspend fun reset() = backup.resetAll()

    suspend fun undo(): Boolean = backup.undoLast()
}
