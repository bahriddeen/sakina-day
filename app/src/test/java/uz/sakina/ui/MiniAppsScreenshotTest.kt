package uz.sakina.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import uz.sakina.R
import uz.sakina.focus.FinishedSession
import uz.sakina.focus.FocusMiniApp
import uz.sakina.focus.FocusMode
import uz.sakina.focus.FocusSettings
import uz.sakina.focus.FocusTimer
import uz.sakina.focus.data.FocusSession
import uz.sakina.focus.ui.FocusContent
import uz.sakina.focus.ui.FocusSettingsContent
import uz.sakina.focus.ui.FocusUi
import uz.sakina.more.MiniAppStatus
import uz.sakina.more.MoreCard
import uz.sakina.more.MoreContent
import uz.sakina.more.SettingsMiniApp
import uz.sakina.qazo.Gender
import uz.sakina.qazo.PeriodKind
import uz.sakina.qazo.QazoMiniApp
import uz.sakina.qazo.QazoPeriod
import uz.sakina.qazo.QazoPrayer
import uz.sakina.qazo.QazoProfile
import uz.sakina.qazo.data.QazoCount
import uz.sakina.qazo.data.QazoEntry
import uz.sakina.qazo.data.QazoLogKind
import uz.sakina.qazo.data.QazoReminder
import uz.sakina.qazo.data.QazoState
import uz.sakina.qazo.ui.QazoContent
import uz.sakina.qazo.ui.QazoProfileContent
import uz.sakina.qazo.ui.QazoProfileDraft
import uz.sakina.qazo.ui.QazoSettingsContent
import uz.sakina.qazo.ui.QazoUi

/** The More hub and its mini-apps, tall enough to show whole screens. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1500dp-xxhdpi")
open class MiniAppsScreenshotTest : ScreenshotTestBase() {
    private val zone = ZoneId.of("Asia/Tashkent")
    private val now: Instant = LocalDateTime.parse("2026-10-13T14:10").atZone(zone).toInstant()
    private val today = LocalDate.of(2026, 10, 13)

    private val clock = java.time.Clock.fixed(now, zone)
    private val inMemoryDb by lazy {
        androidx.room.Room.inMemoryDatabaseBuilder(androidx.test.core.app.ApplicationProvider.getApplicationContext(), uz.sakina.data.db.MindfulDatabase::class.java).build()
    }
    private val dayState by lazy {
        val dir = java.nio.file.Files.createTempDirectory("more").toFile()
        uz.sakina.ui.state.DayStateSource(
            uz.sakina.data.settings.SettingsRepository(androidx.datastore.preferences.core.PreferenceDataStoreFactory.create { java.io.File(dir, "s.preferences_pb") }),
            clock,
        )
    }
    private val qazoApp by lazy { QazoMiniApp(stubQazoRepo(), dayState) }
    private val focusApp by lazy { FocusMiniApp(stubFocusRepo(), dayState) }

    // The cards only need the apps' static metadata; repositories are never queried here.
    private fun stubQazoRepo() = uz.sakina.qazo.data.QazoRepository(inMemoryDb)
    private fun stubFocusRepo() = uz.sakina.focus.data.FocusRepository(inMemoryDb)

    @Test fun more() = snap("more") { moreContent() }

    @androidx.compose.runtime.Composable
    fun moreContent() {
        MoreContent(
            listOf(
                MoreCard(qazoApp, MiniAppStatus(0.18f, R.string.qazo_status, listOf("8,964", 3, 5))),
                MoreCard(focusApp, MiniAppStatus(3f / 8, R.string.focus_status_running, listOf(3, 8, 75))),
                MoreCard(SettingsMiniApp(), null),
            ),
            onOpen = {},
        )
    }

    private fun session(h: Int, m: Int, min: Long, done: Boolean, label: String?, mode: FocusMode = FocusMode.FOCUS): FocusSession {
        val start = LocalDateTime.of(2026, 10, 13, h, m).atZone(zone).toInstant()
        return FocusSession(0, FinishedSession(mode, start, start.plus(Duration.ofMinutes(min)), 25 * 60_000, min * 60_000, done, label))
    }

    private fun focusUi(timer: FocusTimer) = FocusUi(
        timer = timer,
        settings = FocusSettings(),
        now = now,
        zone = zone,
        today = today,
        todaySessions = listOf(
            session(13, 30, 25, true, "Thesis chapter 2"),
            session(11, 0, 12, false, null),
            session(9, 0, 25, true, "Thesis chapter 2"),
            session(8, 30, 25, true, "Arabic vocabulary"),
        ),
        week = (6 downTo 0).map { today.minusDays(it.toLong()) }.zip(listOf(50, 100, 0, 75, 125, 25, 87)),
        recentLabels = listOf("Thesis chapter 2", "Arabic vocabulary", "Emails"),
    )

    @Test fun focusRunning() = snap("focus-running") { focusRunningContent() }

    @androidx.compose.runtime.Composable
    fun focusRunningContent() {
        val t = FocusTimer.Running(FocusMode.FOCUS, 3, now.minus(Duration.ofMinutes(9)), now.plus(Duration.ofMinutes(16)).plusSeconds(4), 25 * 60_000, "Thesis chapter 2")
        FocusContent(focusUi(t), "", {}, {}, {}, {}, {}, {}, {})
    }

    @Test fun focusIdle() = snap("focus-idle") {
        FocusContent(focusUi(FocusTimer.Idle(FocusMode.SHORT_BREAK, 2)).copy(todaySessions = emptyList()), "", {}, {}, {}, {}, {}, {}, {})
    }

    @Test fun focusSettings() = snap("focus-settings") { FocusSettingsContent(FocusSettings(), {}, {}) }

    private val counts = listOf(
        QazoCount(QazoPrayer.FAJR, 1_604, 222),
        QazoCount(QazoPrayer.DHUHR, 1_689, 137),
        QazoCount(QazoPrayer.ASR, 1_702, 124),
        QazoCount(QazoPrayer.MAGHRIB, 1_650, 176),
        QazoCount(QazoPrayer.ISHA, 1_711, 115),
        QazoCount(QazoPrayer.WITR, 1_740, 86),
    )
    private val profile = QazoProfile(LocalDate.of(1998, 4, 2), Gender.MALE, 15, 20, includeWitr = true, dailyGoal = 5)

    private fun qazoUi(started: Boolean) = QazoUi(
        state = QazoState(started, if (started) profile else QazoProfile(), if (started) counts else emptyList(), emptyList()),
        today = today,
        zone = zone,
        todayDone = 3,
        week = (6 downTo 0).map { today.minusDays(it.toLong()) }.zip(listOf(5, 6, 2, 5, 0, 7, 3)),
        monthDone = 61,
        recent = listOf(
            QazoEntry(5, QazoPrayer.ASR, QazoLogKind.MADE_UP, 1, now.minusSeconds(600)),
            QazoEntry(4, QazoPrayer.DHUHR, QazoLogKind.MADE_UP, 1, now.minusSeconds(3_600)),
            QazoEntry(3, QazoPrayer.FAJR, QazoLogKind.ADDED, 3, now.minusSeconds(7_200)),
            QazoEntry(2, QazoPrayer.ISHA, QazoLogKind.MADE_UP, 1, now.minus(Duration.ofDays(1))),
        ),
    )

    @Test fun qazo() = snap("qazo") { qazoContent() }

    @androidx.compose.runtime.Composable
    fun qazoContent() = QazoContent(qazoUi(true), {}, {}, {}, {}, {}, { _, _ -> }, { _, _ -> }, {})

    @Test fun qazoWelcome() = snap("qazo-welcome") { QazoContent(qazoUi(false), {}, {}, {}, {}, {}, { _, _ -> }, { _, _ -> }, {}) }

    @Test fun qazoProfileWoman() = snap("qazo-profile") {
        val p = QazoProfile(LocalDate.of(1996, 9, 1), Gender.FEMALE, 13, 19, avgHayzDays = 6)
        QazoProfileContent(
            QazoProfileDraft(
                p,
                listOf(
                    QazoPeriod(1, PeriodKind.NIFAS, LocalDate.of(2013, 3, 2), LocalDate.of(2013, 4, 20)),
                    QazoPeriod(2, PeriodKind.PRAYED, LocalDate.of(2011, 3, 1), LocalDate.of(2011, 6, 30)),
                ),
            ),
            today, {}, {}, { _, _, _ -> }, {}, {},
        )
    }

    @Test fun qazoProfileEmpty() = snap("qazo-profile-empty") {
        QazoProfileContent(QazoProfileDraft(QazoProfile(pubertyAge = 15, startAge = 15), emptyList()), today, {}, {}, { _, _, _ -> }, {}, {})
    }

    @Test fun qazoSettings() = snap("qazo-settings") {
        QazoSettingsContent(
            QazoState(true, profile, counts, emptyList()),
            listOf(QazoReminder(1, 6 * 60 + 30, true), QazoReminder(2, 21 * 60, false)),
            {}, {}, {}, {}, {}, { _, _ -> }, {}, {},
        )
    }

    @Test fun qazoCountSheet() = snap("qazo-count-sheet") {
        sheet { uz.sakina.qazo.ui.CountSheetContent(QazoPrayer.FAJR, 843, {}, {}, {}) }
    }

    @Test fun qazoRangeSheet() = snap("qazo-range-sheet") {
        sheet {
            uz.sakina.qazo.ui.QazoRangeContent(
                "Add a period you prayed", today, LocalDate.of(1996, 9, 1), {}, { _, _ -> },
                initialStart = LocalDate.of(2026, 9, 21), initialEnd = LocalDate.of(2026, 10, 6),
            )
        }
    }

    @Test fun qazoResetDialog() = snap("qazo-reset-dialog") {
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.background(uz.sakina.ui.theme.Tokens.Page).padding(24.dp)) {
            uz.sakina.ui.components.ConfirmCard(
                androidx.compose.ui.res.stringResource(R.string.qazo_reset_title),
                androidx.compose.ui.res.stringResource(R.string.qazo_reset_body),
                androidx.compose.ui.res.stringResource(R.string.delete), {}, {},
            )
        }
    }

    /** A bottom sheet's content on its card, as it sits on the phone. */
    @androidx.compose.runtime.Composable
    private fun sheet(content: @androidx.compose.runtime.Composable () -> Unit) {
        androidx.compose.foundation.layout.Column(
            androidx.compose.ui.Modifier.background(uz.sakina.ui.theme.Tokens.Card).padding(top = 28.dp),
        ) { content() }
    }
}
