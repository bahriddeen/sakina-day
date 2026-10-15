package uz.sakina.ui.today

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.data.settings.AppSettings
import uz.sakina.prayer.CalcMethod
import uz.sakina.ui.theme.MindfulTheme

/** What TalkBack hears on Today: each tick box says what it ticks and whether it is ticked; Skip works without swiping. */
@RunWith(AndroidJUnit4::class)
class TodayAccessibilityTest {
    @get:Rule val compose = createComposeRule()

    private val settings = AppSettings(city = "Andijon", latitude = 41.31, longitude = 69.28, timezone = "Asia/Tashkent", method = CalcMethod.ISNA)
    private val ui = TodayScreenshotTest().ui(settings)

    private fun checkbox(label: String, state: ToggleableState) =
        hasContentDescription(label) and
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox) and
            SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, state)

    private val hasSkipAction = SemanticsMatcher("has a Skip today action") { node ->
        node.config.getOrNull(SemanticsActions.CustomActions).orEmpty().any { it.label == "Skip today" }
    }

    @Test fun tickBoxesNameTheirTaskOrPrayerAndSayWhetherTheyAreTicked() {
        compose.setContent { MindfulTheme { TodayContent(ui, TodayActions()) } }
        val list = compose.onAllNodes(hasScrollAction()).onFirst()
        list.performScrollToNode(hasContentDescription("Maghrib"))
        compose.onAllNodes(checkbox("Maghrib", ToggleableState.On)).assertCountEquals(1)
        list.performScrollToNode(hasContentDescription("Night Dhikr"))
        compose.onAllNodes(checkbox("Night Dhikr", ToggleableState.Off)).assertCountEquals(1)
    }

    @Test fun skipTodayIsAnAccessibilityActionNotOnlyASwipe() {
        var skipped: Long? = null
        compose.setContent { MindfulTheme { TodayContent(ui, TodayActions(onSkip = { skipped = it.activity.id })) } }
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasSkipAction)
        val node = compose.onAllNodes(hasSkipAction).fetchSemanticsNodes().first()
        compose.runOnUiThread { node.config[SemanticsActions.CustomActions].first { it.label == "Skip today" }.action() }
        compose.waitForIdle()
        assertThat(skipped).isNotNull()
    }
}
