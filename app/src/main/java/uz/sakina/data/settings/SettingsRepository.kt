package uz.sakina.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import uz.sakina.util.MindfulJson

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
        raw?.let { runCatching { lenient.decodeFromString(AppSettings.serializer(), it) }.getOrNull() }?.inNewUzbek() ?: AppSettings()

    /** Saved before Uzbek moved to the 2026 alphabet: the language code and a built-in city's name. */
    private fun AppSettings.inNewUzbek() = copy(
        language = if (language == "uz-XN") "uz" else language,
        city = renamedCities[city] ?: city,
    )

    private companion object {
        /** Built-in cities' names in the old alphabet, exactly as the app saved them. */
        val renamedCities = mapOf(
            "Toshkent" to "Toşkent", "Fargʻona" to "Farğona", "Qoʻqon" to "Qöqon", "Margʻilon" to "Marğilon",
            "Qarshi" to "Qarşi", "Urganch" to "Urganç", "Chirchiq" to "Çirçiq",
        )

        /** A value this build doesn't know (a renamed choice, or one from a newer version) takes its default alone. */
        val lenient = Json(MindfulJson) { coerceInputValues = true }
    }
}
