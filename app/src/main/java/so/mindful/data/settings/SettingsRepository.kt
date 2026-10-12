package so.mindful.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import so.mindful.util.MindfulJson

@Singleton
class SettingsRepository @Inject constructor(private val store: DataStore<Preferences>) {
    private val key = stringPreferencesKey("app_settings")

    val settings: Flow<AppSettings> = store.data.map { prefs -> decode(prefs[key]) }

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.edit { prefs ->
            prefs[key] = MindfulJson.encodeToString(AppSettings.serializer(), transform(decode(prefs[key])))
        }
    }

    suspend fun replace(settings: AppSettings) = update { settings }

    private fun decode(raw: String?): AppSettings =
        raw?.let { runCatching { MindfulJson.decodeFromString(AppSettings.serializer(), it) }.getOrNull() } ?: AppSettings()
}
