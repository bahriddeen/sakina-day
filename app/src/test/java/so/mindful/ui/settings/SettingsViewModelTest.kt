package so.mindful.ui.settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import so.mindful.data.backup.BackupError
import so.mindful.data.backup.BackupManager
import so.mindful.data.backup.BackupParseResult
import so.mindful.data.settings.AdhanSound
import so.mindful.data.settings.ReminderMode
import so.mindful.planner.Activity
import so.mindful.planner.Anchor
import so.mindful.planner.Category
import so.mindful.planner.RecurrenceRule
import so.mindful.prayer.CalcMethod
import so.mindful.prayer.HighLatRule
import so.mindful.prayer.Madhhab
import so.mindful.prayer.Prayer
import so.mindful.testing.TestEnv
import so.mindful.testing.await

private class FakeLocation(private val here: Place?) : LocationProvider {
    override suspend fun current(): Place? = here
    override suspend fun search(query: String): List<Place> = emptyList()
}

@RunWith(AndroidJUnit4::class)
class SettingsViewModelTest {
    private val env = TestEnv()
    private val snapshot = File(Files.createTempDirectory("snap").toFile(), "s.json")
    private val backup = BackupManager(env.db, env.settings, snapshot, env.clock, emptySet())
    private val andijon = Place("Andijon", "Uzbekistan", 40.7821, 72.3442, "Asia/Tashkent")
    private val vm = env.vm { SettingsViewModel(env.settings, backup, FakeLocation(andijon)) }

    @After fun tearDown() = env.close()

    @Test fun prayerChoicesPersist() = runBlocking {
        vm.update { it.copy(method = CalcMethod.KARACHI, highLatRule = HighLatRule.ANGLE_BASED, madhhab = Madhhab.SHAFII, hijriOffset = -1, language = "uz") }
        val s = env.settings.settings.first { it.method == CalcMethod.KARACHI }
        assertThat(s.highLatRule).isEqualTo(HighLatRule.ANGLE_BASED)
        assertThat(s.madhhab).isEqualTo(Madhhab.SHAFII)
        assertThat(s.hijriOffset).isEqualTo(-1)
        assertThat(s.language).isEqualTo("uz")
    }

    @Test fun pickingACitySetsCoordinatesAndTimezone() = runBlocking {
        vm.pickPlace(andijon)
        val s = env.settings.settings.first { it.city == "Andijon" }
        assertThat(s.latitude).isEqualTo(40.7821)
        assertThat(s.longitude).isEqualTo(72.3442)
        assertThat(s.timezone).isEqualTo("Asia/Tashkent")
    }

    @Test fun offlineCityListMatchesUzbekAndEnglishSpellings() = runBlocking {
        assertThat(vm.search("andij").first().city).isEqualTo("Andijon")
        assertThat(vm.search("Tashkent").first().city).isEqualTo("Toshkent")
        assertThat(vm.search("samar").first().lat).isWithin(0.1).of(39.65)
    }

    @Test fun currentLocationFillsTheCity() = runBlocking {
        assertThat(vm.useCurrentLocation()).isTrue()
        assertThat(env.settings.settings.first { it.city.isNotEmpty() }.city).isEqualTo("Andijon")
    }

    @Test fun remindersPerPrayer() = runBlocking {
        vm.setReminder(Prayer.FAJR) { it.copy(mode = ReminderMode.LEAD, leadMin = 15, sound = AdhanSound.ADHAN2) }
        val r = env.settings.settings.first { it.reminders.getValue(Prayer.FAJR).mode == ReminderMode.LEAD }.reminders.getValue(Prayer.FAJR)
        assertThat(r.leadMin).isEqualTo(15)
        assertThat(r.sound).isEqualTo(AdhanSound.ADHAN2)
    }

    @Test fun resetUndoAndInvalidImport() = runBlocking {
        env.planner.saveActivity(Activity(0, "Gym", Category.PHYSICAL, Anchor.AfterPrayer(Prayer.ISHA), 90, RecurrenceRule.Daily, LocalDate.of(2026, 10, 1), null, 0, env.now))
        vm.reset()
        assertThat(env.planner.observeActivities().first()).isEmpty()
        assertThat(vm.undo()).isTrue()
        assertThat(env.planner.observeActivities().first()).hasSize(1)
        assertThat((vm.parseBackup("{}") as BackupParseResult.Invalid).error).isEqualTo(BackupError.NOT_A_BACKUP)
        val json = vm.exportJson()
        assertThat(vm.parseBackup(json)).isInstanceOf(BackupParseResult.Valid::class.java)
        assertThat(vm.ui.await { it != null }!!.prayersOn).isEqualTo(5)
    }
}
