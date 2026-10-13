package so.mindful.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import so.mindful.ui.components.DropdownRow
import so.mindful.ui.theme.MindfulTheme

@RunWith(AndroidJUnit4::class)
class DropdownRowTest {
    @get:Rule val compose = createComposeRule()

    @Test fun tappingTheRowOpensOptionsAndSelectingUpdatesTheValue() {
        var saved = "MWL"
        compose.setContent {
            MindfulTheme {
                var value by remember { mutableStateOf("MWL") }
                DropdownRow(
                    label = "Method",
                    selected = value,
                    options = listOf("MWL" to "Muslim World League (MWL)", "ISNA" to "ISNA (North America)"),
                    display = { it },
                    onSelect = { value = it; saved = it },
                )
            }
        }
        compose.onNodeWithText("Method").performClick()
        compose.onNodeWithText("ISNA (North America)").assertIsDisplayed().performClick()
        compose.onNodeWithText("ISNA").assertIsDisplayed()
        assertThat(saved).isEqualTo("ISNA")
    }
}
