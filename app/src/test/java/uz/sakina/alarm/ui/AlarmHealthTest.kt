package uz.sakina.alarm.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AlarmHealthTest {
    private val fine = HealthFacts(notifications = true, fullScreen = true, exact = true, batteryFree = true, silence = false, xiaomi = false, xiaomiDone = false)

    @Test fun aPhoneThatIsFineHasNothingToShow() = assertThat(AlarmHealth.blocks(fine)).isEmpty()

    @Test fun eachThingThatBlocksIsShown() {
        assertThat(AlarmHealth.blocks(fine.copy(notifications = false))).containsExactly(AlarmBlock.NOTIFICATIONS)
        assertThat(AlarmHealth.blocks(fine.copy(fullScreen = false))).containsExactly(AlarmBlock.FULL_SCREEN)
        assertThat(AlarmHealth.blocks(fine.copy(exact = false))).containsExactly(AlarmBlock.EXACT)
        assertThat(AlarmHealth.blocks(fine.copy(batteryFree = false))).containsExactly(AlarmBlock.BATTERY)
        assertThat(AlarmHealth.blocks(fine.copy(silence = true))).containsExactly(AlarmBlock.SILENCE)
        assertThat(AlarmHealth.blocks(fine.copy(xiaomi = true))).containsExactly(AlarmBlock.XIAOMI)
    }

    /** Autostart can't be read, so once someone says it's done the page doesn't ask again. */
    @Test fun xiaomiIsAskedOnce() = assertThat(AlarmHealth.blocks(fine.copy(xiaomi = true, xiaomiDone = true))).isEmpty()

    @Test fun severalComeMostSeriousFirst() {
        val all = HealthFacts(notifications = false, fullScreen = false, exact = false, batteryFree = false, silence = true, xiaomi = true, xiaomiDone = false)
        assertThat(AlarmHealth.blocks(all)).containsExactlyElementsIn(AlarmBlock.entries).inOrder()
    }
}
