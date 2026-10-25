package uz.sakina.ui.today

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.data.settings.AppSettings
import uz.sakina.prayer.CalcMethod
import uz.sakina.ui.theme.MindfulTheme

/** A passed prayer folds its done tasks away; the current one shows them all. */
@RunWith(AndroidJUnit4::class)
class TodayFoldTest {
    @get:Rule val compose = createComposeRule()

    private val ui = TodayScreenshotTest().ui(
        AppSettings(city = "Andijon", latitude = 41.31, longitude = 69.28, timezone = "Asia/Tashkent", method = CalcMethod.ISNA),
    )

    @Test fun aPassedPrayersDoneTasksShowOnlyWhenAsked() {
        compose.setContent { MindfulTheme { TodayContent(ui, TodayActions()) } }
        val list = compose.onAllNodes(hasScrollAction()).onFirst()
        // Fajr: all done, folded into its header.
        list.performScrollToNode(hasText("2 of 2 done"))
        compose.onAllNodesWithText("Morning walk").assertCountEquals(0)
        compose.onAllNodesWithText("2 of 2 done").onFirst().performClick()
        compose.onAllNodesWithText("Morning walk").assertCountEquals(1)
        // Asr: the open task shows, the done one waits behind "1 done".
        list.performScrollToNode(hasText("Arabic vocabulary"))
        compose.onAllNodesWithText("Call parents").assertCountEquals(0)
        // Bring Asr's whole card into view (its "1 done" sits under the open task), then tap the "1 done" below that
        // task: Dhuhr may have one of its own still on screen.
        list.performScrollToNode(hasContentDescription("Maghrib"))
        val asrTop = compose.onAllNodesWithText("Arabic vocabulary").onFirst().getBoundsInRoot().top
        val folds = compose.onAllNodesWithText("1 done")
        folds[(0 until folds.fetchSemanticsNodes().size).first { folds[it].getBoundsInRoot().top > asrTop }].performClick()
        compose.onAllNodesWithText("Call parents").assertCountEquals(1)
    }

    @Test fun theCurrentPrayerFoldsOnceAllItsTasksAreDone() {
        val allDone = ui.copy(
            plan = ui.plan.copy(
                blocks = ui.plan.blocks.map { b ->
                    if (b.prayer == uz.sakina.prayer.Prayer.ISHA) b.copy(tasks = b.tasks.map { it.copy(status = uz.sakina.planner.OccurrenceStatus.DONE) }) else b
                },
            ),
        )
        compose.setContent { MindfulTheme { TodayContent(allDone, TodayActions()) } }
        val list = compose.onAllNodes(hasScrollAction()).onFirst()
        list.performScrollToNode(hasText("Isha"))
        compose.onAllNodesWithText("Night Dhikr").assertCountEquals(0)
        // Fajr reads "2 of 2 done" too; Isha's is the last one.
        compose.onAllNodesWithText("2 of 2 done").onLast().performClick()
        list.performScrollToNode(hasText("Night Dhikr"))
        compose.onAllNodesWithText("Night Dhikr").assertCountEquals(1)
    }

    @Test fun theCurrentPrayerShowsItsDoneTasks() {
        compose.setContent { MindfulTheme { TodayContent(ui, TodayActions()) } }
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Gym/Workout"))
        compose.onAllNodesWithText("Gym/Workout").assertCountEquals(1)
    }
}
