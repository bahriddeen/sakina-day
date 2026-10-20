package uz.sakina.focus.ui

import com.google.common.truth.Truth.assertThat
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Test
import uz.sakina.focus.FocusMode
import uz.sakina.focus.FocusSettings
import uz.sakina.focus.FocusTimer

class FocusUiTest {
    private val start = Instant.parse("2026-10-15T05:47:00Z")

    private fun ui(timer: FocusTimer, now: Instant) =
        FocusUi(timer, FocusSettings(), now, ZoneId.of("Asia/Tashkent"), LocalDate.of(2026, 10, 15), emptyList(), emptyList(), emptyList())

    @Test fun aJustStartedTimerNeverShowsMoreThanItsLength() {
        val planned = Duration.ofMinutes(25)
        val running = FocusTimer.Running(FocusMode.FOCUS, 0, start, start.plus(planned), planned.toMillis(), null)
        // The screen's last tick can be from a moment before the timer started: it must still read 25:00, not 25:01.
        assertThat(ui(running, start.minusMillis(600)).remaining).isEqualTo(planned)
        assertThat(ui(running, start.plusSeconds(1)).remaining).isEqualTo(planned.minusSeconds(1))
    }

    @Test fun theScreenRedrawsTheMomentTheShownSecondChanges() {
        // 25:00 exactly: the next change (to 24:59) is one second away.
        assertThat(msUntilShownSecondChanges(1_500_000)).isEqualTo(1_000 + TICK_SLACK_MS)
        // 24:59.4 shows as 25:00 (rounded up); it turns to 24:59 in 0.4 s, not at the clock's next whole second.
        assertThat(msUntilShownSecondChanges(1_499_400)).isEqualTo(400 + TICK_SLACK_MS)
        assertThat(msUntilShownSecondChanges(1)).isEqualTo(1 + TICK_SLACK_MS)
    }
}
