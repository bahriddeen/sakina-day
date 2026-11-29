package uz.sakina.alarm

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.Duration
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import uz.sakina.alarm.ui.AlarmText

@RunWith(AndroidJUnit4::class)
class AlarmTextTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val text = AlarmText(app)

    private fun prayer(anchor: AlarmAnchor, offset: Int, label: String = "") = Alarm(time = AlarmTime.AtPrayer(anchor, offset), label = label)
    private fun fixed(vararg days: Int, label: String = "") = Alarm(time = AlarmTime.Fixed(300), days = days.toSet(), label = label)
    private fun inTime(d: Duration) = text.ringsIn(d)

    @Test fun titles() {
        assertThat(text.title(prayer(AlarmAnchor.FAJR, -20))).isEqualTo("Fajr, 20 min before")
        assertThat(text.title(prayer(AlarmAnchor.ISHA, 5))).isEqualTo("Isha, 5 min after")
        assertThat(text.title(prayer(AlarmAnchor.SUNRISE, 0))).isEqualTo("Sunrise")
        assertThat(text.title(prayer(AlarmAnchor.LAST_THIRD, 0))).isEqualTo("Last third of the night")
        assertThat(text.title(prayer(AlarmAnchor.FAJR, -20, label = "Suhoor"))).isEqualTo("Suhoor")
        assertThat(text.title(prayer(AlarmAnchor.FAJR, -20, label = "  "))).isEqualTo("Fajr, 20 min before")
        assertThat(text.title(fixed())).isEqualTo("Alarm")
        assertThat(text.title(fixed(label = "Work"))).isEqualTo("Work")
    }

    @Test fun days() {
        assertThat(text.days(emptySet(), monday)).isNull()
        assertThat(text.days((1..7).toSet(), monday)).isEqualTo("every day")
        assertThat(text.days((1..5).toSet(), monday)).isEqualTo("weekdays")
        assertThat(text.days(setOf(6, 7), monday)).isEqualTo("weekends")
        assertThat(text.days(setOf(5, 1), monday)).isEqualTo("Mon Fri")
        assertThat(text.days(setOf(7, 1), java.time.DayOfWeek.SUNDAY)).isEqualTo("Sun Mon")
    }
    private val monday = java.time.DayOfWeek.MONDAY

    @Test fun howLongUntilItRings() {
        assertThat(inTime(Duration.ofSeconds(20))).isEqualTo("Rings in less than a minute")
        assertThat(inTime(Duration.ofMinutes(1))).isEqualTo("Rings in 1 min")
        assertThat(inTime(Duration.ofMinutes(60))).isEqualTo("Rings in 1 h")
        assertThat(inTime(Duration.ofMinutes(7 * 60 + 12))).isEqualTo("Rings in 7 h 12 min")
        assertThat(inTime(Duration.ofHours(24))).isEqualTo("Rings in 1 d")
        assertThat(inTime(Duration.ofHours(51).plusMinutes(40))).isEqualTo("Rings in 2 d 3 h")
        // Set at 05:00:20 for 05:10: nine minutes and forty seconds, which people call ten.
        assertThat(inTime(Duration.ofSeconds(580))).isEqualTo("Rings in 10 min")
        assertThat(inTime(Duration.ofSeconds(3_599))).isEqualTo("Rings in 1 h")
    }

    @Test fun tasks() {
        assertThat(text.task(AlarmTask.Math(MathLevel.EASY, 1))).isEqualTo("Easy · 1 problem")
        assertThat(text.task(AlarmTask.Shake(30))).isEqualTo("Normal · 30 shakes")
        assertThat(text.task(AlarmTask.Steps(20))).isEqualTo("20 steps")
        assertThat(text.task(AlarmTask.Memory(4, 1))).isEqualTo("4 × 4 · 1 round")
        assertThat(text.task(AlarmTask.Typing("Prayer is better than sleep", 2))).isEqualTo("Prayer is better than sleep · 2 times")
        assertThat(text.taskName(AlarmTask.Code())).isEqualTo("Barcode")
        assertThat(text.hardWith(listOf(AlarmTask.Shake(), AlarmTask.Code()))).isEqualTo("hard: shake, barcode")
    }

    @Config(qualifiers = "uz")
    @Test fun inUzbek() {
        assertThat(text.title(prayer(AlarmAnchor.FAJR, -20))).isEqualTo("Bomdoddan 20 daqiqa oldin")
        assertThat(text.title(prayer(AlarmAnchor.SUNRISE, 15))).isEqualTo("Quyoş çiqişidan 15 daqiqa keyin")
        assertThat(inTime(Duration.ofMinutes(432))).isEqualTo("7 soat 12 daqiqadan keyin jiringlaydi")
        assertThat(text.hardWith(listOf(AlarmTask.Shake(), AlarmTask.Code()))).isEqualTo("qiyin: silkitiş, ştrix-kod")
    }

    @Config(qualifiers = "ru")
    @Test fun inRussian() {
        assertThat(text.title(prayer(AlarmAnchor.DHUHR, -20))).isEqualTo("Зухр, за 20 мин")
        assertThat(text.title(prayer(AlarmAnchor.ISHA, 5))).isEqualTo("Иша, через 5 мин")
        assertThat(inTime(Duration.ofMinutes(432))).isEqualTo("Зазвонит через 7 ч 12 мин")
        assertThat(listOf(1, 3, 5, 21).map { text.task(AlarmTask.Steps(it)) }).containsExactly("1 шаг", "3 шага", "5 шагов", "21 шаг").inOrder()
        assertThat(text.hardWith(listOf(AlarmTask.Math()))).isEqualTo("сложный: примеры")
    }
}
