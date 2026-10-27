package uz.sakina.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.common.truth.Truth.assertThat
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import uz.sakina.prayer.CalcMethod
import uz.sakina.prayer.Prayer

class SettingsRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val store by lazy {
        PreferenceDataStoreFactory.create(scope = scope) { File(tmp.root, "settings.preferences_pb") }
    }
    private val repo by lazy { SettingsRepository(store) }

    @After fun tearDown() = scope.cancel()

    @Test fun defaultsWhenEmpty() = runBlocking {
        val s = repo.current()
        assertThat(s.taskRemindersEnabled).isTrue()
        assertThat(s.hijriOffset).isEqualTo(0)
        assertThat(s.prayerSettings()).isNull()
        assertThat(s.reminders.keys).containsExactly(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)
        assertThat(s.reminders.values.all { it.mode == ReminderMode.ON_TIME }).isTrue()
    }

    // One value this build doesn't know (a newer version's method or sound) falls back alone; the city stays (AUD-009).
    @Test fun anUnknownValueFallsBackWithoutWipingTheOtherSettings() = runBlocking {
        store.edit {
            it[stringPreferencesKey("app_settings")] = """{"city":"Andijon","latitude":40.78,"longitude":72.34,"timezone":"Asia/Tashkent",""" +
                """"method":"TEHRAN","onboardingDone":true,"reminders":{"FAJR":{"mode":"LEAD","leadMin":15,"sound":"NEW_SOUND"}}}"""
        }
        val s = repo.current()
        assertThat(s.city).isEqualTo("Andijon")
        assertThat(s.onboardingDone).isTrue()
        assertThat(s.method).isEqualTo(CalcMethod.MWL)
        assertThat(s.reminders.getValue(Prayer.FAJR)).isEqualTo(ReminderPref(mode = ReminderMode.LEAD, leadMin = 15))
    }

    @Test fun updatePersistsAndBuildsPrayerSettings() = runBlocking {
        repo.update { it.copy(city = "Andijon", latitude = 40.78, longitude = 72.34, timezone = "Asia/Tashkent", method = CalcMethod.ISNA) }
        val s = repo.current()
        assertThat(s.city).isEqualTo("Andijon")
        assertThat(s.prayerSettings()!!.method).isEqualTo(CalcMethod.ISNA)
        assertThat(s.prayerSettings()!!.zone.id).isEqualTo("Asia/Tashkent")
    }

    @Test fun themeDefaultsToInkLightAndPersistsAcrossRestarts() = runBlocking {
        assertThat(repo.current().theme).isEqualTo("ink")
        assertThat(repo.current().appearance).isEqualTo(Appearance.LIGHT)
        repo.update { it.copy(theme = "kale", appearance = Appearance.DARK) }
        // A new repository over the same file, as after the app restarts.
        val reopened = SettingsRepository(store)
        assertThat(reopened.current().theme).isEqualTo("kale")
        assertThat(reopened.current().appearance).isEqualTo(Appearance.DARK)
    }

    /** Settings saved before themes existed, or by a newer build with a theme this one doesn't know. */
    @Test fun olderOrUnknownThemeKeepsTheOtherSettings() = runBlocking {
        store.edit { it[stringPreferencesKey("app_settings")] = """{"city":"Andijon"}""" }
        assertThat(repo.current().city).isEqualTo("Andijon")
        assertThat(repo.current().theme).isEqualTo("ink")
        store.edit { it[stringPreferencesKey("app_settings")] = """{"city":"Andijon","theme":"aurora"}""" }
        assertThat(repo.current().city).isEqualTo("Andijon")
        assertThat(uz.sakina.ui.theme.ThemeCatalog.byKey(repo.current().theme)).isEqualTo(uz.sakina.ui.theme.ThemeCatalog.Ink)
    }

    @Test fun corruptStoredValueFallsBackToDefaults() = runBlocking {
        store.edit { it[stringPreferencesKey("app_settings")] = "{not json" }
        assertThat(repo.current().city).isEmpty()
    }
}
