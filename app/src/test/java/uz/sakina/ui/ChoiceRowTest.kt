package uz.sakina.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.ui.components.ChoiceRow
import uz.sakina.ui.components.Option
import uz.sakina.ui.theme.MindfulTheme

@RunWith(AndroidJUnit4::class)
class ChoiceRowTest {
    @get:Rule val compose = createComposeRule()

    private var saved = "MWL"

    private fun showMethodRow() {
        compose.setContent {
            MindfulTheme {
                var value by remember { mutableStateOf("MWL") }
                ChoiceRow(
                    title = "Method",
                    selected = value,
                    options = listOf(Option("MWL", "Muslim World League (MWL)"), Option("ISNA", "ISNA (North America)", trailing = "05:06")),
                    display = { it },
                    onSelect = { value = it; saved = it },
                )
            }
        }
    }

    @Test fun pickingAnOptionSavesOnlyOnDone() {
        showMethodRow()
        compose.onNodeWithText("Method").performClick()
        compose.onNodeWithText("Muslim World League (MWL)").assertIsSelected()
        compose.onNodeWithText("ISNA (North America)").assertIsDisplayed().performClick()
        compose.onNodeWithText("ISNA (North America)").assertIsSelected()
        assertThat(saved).isEqualTo("MWL")

        compose.onNodeWithText("Done").performClick()
        compose.waitUntil { compose.onAllNodesWithText("Done").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("ISNA").assertIsDisplayed()
        assertThat(saved).isEqualTo("ISNA")
    }

    @Test fun cancelKeepsTheOldValue() {
        showMethodRow()
        compose.onNodeWithText("Method").performClick()
        compose.onNodeWithText("ISNA (North America)").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.waitUntil { compose.onAllNodesWithText("Cancel").fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("MWL").assertIsDisplayed()
        assertThat(saved).isEqualTo("MWL")
    }
}
