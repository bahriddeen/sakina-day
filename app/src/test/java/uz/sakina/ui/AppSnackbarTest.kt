package uz.sakina.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.ui.components.AppSnackbarHost
import uz.sakina.ui.theme.MindfulTheme

@RunWith(AndroidJUnit4::class)
class AppSnackbarTest {
    @get:Rule val compose = createComposeRule()

    @Test fun anUndoMessageGoesAwayAfterThreeSecondsEvenWhenAskedToStayLong() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            MindfulTheme {
                val state = remember { SnackbarHostState() }
                LaunchedEffect(Unit) { state.showSnackbar("Task deleted", "Undo", duration = SnackbarDuration.Long) }
                AppSnackbarHost(state)
            }
        }
        compose.mainClock.advanceTimeBy(2_800)
        compose.onNodeWithText("Task deleted").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.onNodeWithText("Task deleted").assertDoesNotExist()
    }
}
