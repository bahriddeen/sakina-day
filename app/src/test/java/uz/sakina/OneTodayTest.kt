package uz.sakina

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import uz.sakina.focus.FocusEngine
import uz.sakina.focus.FocusMiniApp
import uz.sakina.focus.platform.FocusController
import uz.sakina.focus.ui.FocusViewModel
import uz.sakina.notes.data.NotesWelcome
import uz.sakina.notes.ui.FoldersViewModel
import uz.sakina.qazo.QazoMiniApp
import uz.sakina.qazo.QazoPrayer
import uz.sakina.qazo.notify.QazoReminders
import uz.sakina.qazo.ui.QazoProfileViewModel
import uz.sakina.qazo.ui.QazoViewModel
import uz.sakina.testing.TestEnv
import uz.sakina.testing.await
import uz.sakina.ui.books.BooksViewModel
import uz.sakina.ui.quickadd.QuickAddViewModel
import uz.sakina.ui.state.AppDay

/**
 * Every screen and card takes "today" from the app's saved timezone (through DayStateSource), not the phone's, and
 * follows it when it changes. The phone here is on Tashkent time, Tuesday 13 Oct 23:11; the saved city is on
 * Kiritimati (UTC+14), where it is already Wednesday 14 Oct, 08:11.
 */
@RunWith(AndroidJUnit4::class)
class OneTodayTest {
    private val env = TestEnv()
    private val kiritimati = ZoneId.of("Pacific/Kiritimati")
    private val appToday = LocalDate.of(2026, 10, 14)

    /** 00:30 Tuesday in Tashkent is 09:30 Tuesday in Kiritimati: today for the phone, yesterday for the app. */
    private val earlyTuesday = LocalDateTime.parse("2026-10-13T00:30").atZone(env.zone).toInstant()

    init {
        runBlocking { env.settings.update { it.copy(timezone = kiritimati.id) } }
    }

    @After fun tearDown() = env.close()

    private fun backHome() = runBlocking { env.settings.update { it.copy(timezone = env.zone.id) } }

    @Test fun dayStateSourceGivesTheAppsDayAndFollowsTheSavedZone() = runBlocking {
        assertThat(env.dayState.day.first()).isEqualTo(AppDay(appToday, kiritimati))
        backHome()
        assertThat(env.dayState.day.await { it.zone == env.zone }.today).isEqualTo(LocalDate.of(2026, 10, 13))
    }

    @Test fun theBooksListLogsPagesOnTheAppsDay() = runBlocking {
        val vm = env.vm { BooksViewModel(env.books, env.dayState, env.clock) }
        val id = env.books.addBook("Riyad as-Salihin", 500, env.now)
        vm.advance(vm.ui.await { it.reading.isNotEmpty() }.reading.single(), 10)
        assertThat(env.books.observeLog(id).await { it.isNotEmpty() }.single().date).isEqualTo(appToday)
    }

    @Test fun theQazoCardCountsTodayInTheAppsZoneAndFollowsIt() = runBlocking {
        env.qazo.startManual()
        env.qazo.setRemaining(QazoPrayer.FAJR, 5)
        env.qazo.madeUp(QazoPrayer.FAJR, earlyTuesday)
        env.qazo.madeUp(QazoPrayer.FAJR, env.now)
        val status = QazoMiniApp(env.qazo, env.dayState).status()
        status.await { it?.args == listOf("3", 1, 5) } // 3 left, 1 of 5 today: the early one was yesterday
        backHome()
        status.await { it?.args == listOf("3", 2, 5) }
        Unit
    }

    @Test fun thePomodoroCardCountsTodayInTheAppsZoneAndFollowsIt() = runBlocking {
        env.focus.update { t, s -> FocusEngine.start(t, s, earlyTuesday) }
        env.focus.update { t, s -> FocusEngine.finish(t, s, earlyTuesday.plus(Duration.ofMinutes(25))) }
        val status = FocusMiniApp(env.focus, env.dayState).status()
        status.await { it?.args == listOf(0, 8, 0) }
        backHome()
        status.await { it?.args == listOf(1, 8, 25) }
        Unit
    }

    @Test fun theQazoScreensUseTheAppsToday() = runBlocking {
        env.qazo.startManual()
        env.qazo.setRemaining(QazoPrayer.FAJR, 5)
        env.qazo.madeUp(QazoPrayer.FAJR, earlyTuesday)
        val ui = env.vm { QazoViewModel(env.qazo, env.dayState, env.clock) }.ui.await { it != null }!!
        assertThat(ui.today).isEqualTo(appToday)
        assertThat(ui.todayDone).isEqualTo(0)
        assertThat(env.vm { QazoProfileViewModel(env.qazo, env.dayState, env.clock) }.today.await { it == appToday }).isEqualTo(appToday)
    }

    @Test fun thePomodoroScreenUsesTheAppsToday() = runBlocking {
        env.focus.update { t, s -> FocusEngine.start(t, s, earlyTuesday) }
        env.focus.update { t, s -> FocusEngine.finish(t, s, earlyTuesday.plus(Duration.ofMinutes(25))) }
        val app = ApplicationProvider.getApplicationContext<Application>()
        val controller = FocusController(app, env.focus, env.clock, env.dayState, env.settings)
        val ui = env.vm { FocusViewModel(env.focus, controller, env.dayState, env.clock) }.ui.await { it != null }!!
        assertThat(ui.today).isEqualTo(appToday)
        assertThat(ui.completedToday).isEqualTo(0)
    }

    @Test fun notesDateSectionsUseTheAppsDay() {
        val welcome = NotesWelcome(env.notebook, env.store, ApplicationProvider.getApplicationContext())
        val vm = env.vm { FoldersViewModel(env.notebook, env.clock, env.dayState, welcome) }
        assertThat(vm.day.await { it.today == appToday }.zone).isEqualTo(kiritimati)
    }

    @Test fun quickAddShowsTimesOnTheAppsClock() {
        val vm = env.vm { QuickAddViewModel(env.planner, env.dayState, uz.sakina.planner.CategoryClassifier.load(), env.clock) }
        vm.open(null, null)
        vm.onTextChange("Read at 21:00")
        assertThat(vm.state.await { it.preview?.start != null }.preview!!.zone).isEqualTo(kiritimati)
    }

    @Test fun aQazoReminderCountsTodayInTheAppsZone() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val reminders = QazoReminders(app, env.qazo, env.clock, env.dayState, env.settings).apply { onCreate() }
        env.qazo.startManual()
        env.qazo.setRemaining(QazoPrayer.FAJR, 5)
        env.qazo.setDailyGoal(1)
        env.qazo.madeUp(QazoPrayer.FAJR, earlyTuesday) // yesterday in the app's zone, so today's goal is still open
        reminders.fire()
        assertThat(shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications).hasSize(1)
    }
}
