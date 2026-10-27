package uz.sakina.ui.settings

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
import uz.sakina.data.backup.BackupError
import uz.sakina.data.backup.BackupManager
import uz.sakina.data.backup.BackupParseResult
import uz.sakina.data.settings.AdhanSound
import uz.sakina.data.settings.ReminderMode
import uz.sakina.planner.Activity
import uz.sakina.planner.Anchor
import uz.sakina.planner.Category
import uz.sakina.planner.RecurrenceRule
import uz.sakina.prayer.CalcMethod
import uz.sakina.prayer.HighLatRule
import uz.sakina.prayer.Madhhab
import uz.sakina.prayer.Prayer
import uz.sakina.testing.TestEnv
import uz.sakina.testing.await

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
    private var phoneZone = java.time.ZoneId.of("Asia/Tashkent")
    private val vm = env.vm { SettingsViewModel(env.settings, backup, FakeLocation(andijon), ZoneSource { phoneZone }) }

    @After fun tearDown() = env.close()

    @Test fun prayerChoicesPersist() = runBlocking {
        vm.update { it.copy(method = CalcMethod.KARACHI, highLatRule = HighLatRule.ANGLE_BASED, madhhab = Madhhab.SHAFII, hijriOffset = -1, language = "uz") }
        val s = env.settings.settings.first { it.method == CalcMethod.KARACHI }
        assertThat(s.highLatRule).isEqualTo(HighLatRule.ANGLE_BASED)
        assertThat(s.madhhab).isEqualTo(Madhhab.SHAFII)
        assertThat(s.hijriOffset).isEqualTo(-1)
        assertThat(s.language).isEqualTo("uz")
    }

    @Test fun aCityFoundOnlineWithoutATimezoneTakesThePhonesNotTheOldOne() = runBlocking {
        // Travelling: the saved city is Tashkent, the phone is on Paris time, and the geocoder knows no timezone.
        phoneZone = java.time.ZoneId.of("Europe/Paris")
        vm.pickPlace(Place("Paris", "France", 48.8566, 2.3522, null))
        val s = env.settings.settings.first { it.city == "Paris" }
        assertThat(s.timezone).isEqualTo("Europe/Paris")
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

    @Test fun aFileTheDatabaseRefusesIsReportedAndChangesNothing() = runBlocking {
        env.planner.saveActivity(Activity(0, "Gym", Category.PHYSICAL, Anchor.AfterPrayer(Prayer.ISHA), 90, RecurrenceRule.Daily, LocalDate.of(2026, 10, 1), null, 0, env.now))
        val file = (vm.parseBackup(vm.exportJson()) as BackupParseResult.Valid).file
        // The same activity twice: the check accepts it, the database's primary key doesn't.
        val twice = file.copy(activities = file.activities + file.activities.map { it.copy(title = "Run") })
        assertThat(vm.import(twice)).isFalse()
        assertThat(env.planner.observeActivities().first().map { it.title }).containsExactly("Gym")
        assertThat(vm.import(file)).isTrue()
    }

    @Test fun backupJsonIsBuiltAndCheckedOffTheMainThread() = runBlocking {
        // Robolectric runs the test on the main thread, where the screen's coroutines start.
        val main = Thread.currentThread()
        assertThat(android.os.Looper.getMainLooper().thread).isSameInstanceAs(main)
        val seen = mutableListOf<Thread>()
        val probe = object : uz.sakina.more.MiniAppBackup {
            override val key = "probe"
            override suspend fun export(): kotlinx.serialization.json.JsonElement {
                seen += Thread.currentThread()
                return kotlinx.serialization.json.JsonObject(emptyMap())
            }
            override fun isValid(data: kotlinx.serialization.json.JsonElement): Boolean {
                seen += Thread.currentThread()
                return true
            }
            override suspend fun restore(data: kotlinx.serialization.json.JsonElement?) = Unit
        }
        val withProbe = env.vm {
            SettingsViewModel(env.settings, BackupManager(env.db, env.settings, File(snapshot.parentFile, "p.json"), env.clock, setOf(probe)), FakeLocation(andijon), ZoneSource { phoneZone })
        }
        assertThat(withProbe.parseBackup(withProbe.exportJson())).isInstanceOf(BackupParseResult.Valid::class.java)
        assertThat(seen).hasSize(2)
        assertThat(seen).doesNotContain(main)
    }
}
