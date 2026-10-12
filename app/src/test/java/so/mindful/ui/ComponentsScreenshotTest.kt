package so.mindful.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import so.mindful.planner.Category
import so.mindful.ui.components.CategoryDot
import so.mindful.ui.components.MCard
import so.mindful.ui.components.OutlineButton
import so.mindful.ui.components.Pill
import so.mindful.ui.components.PrimaryButton
import so.mindful.ui.components.ScreenHeader
import so.mindful.ui.components.SectionLabel
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

@RunWith(AndroidJUnit4::class)
class ComponentsScreenshotTest : ScreenshotTestBase() {
    @Test
    fun components() = snap("components") {
        Column(Modifier.fillMaxSize().background(Tokens.Page)) {
            ScreenHeader(title = "Settings", subtitle = "account preferences")
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MCard {
                    Text("Location & prayer", style = Type.CardTitle)
                    SectionLabel("Method", Modifier.padding(top = 12.dp, bottom = 6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("MWL", selected = false, onClick = {})
                        Pill("ISNA", selected = true, onClick = {})
                        Pill("Egyptian", selected = false, onClick = {})
                    }
                }
                MCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Category.entries.forEach { CategoryDot(it) }
                    }
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlineButton("Cancel", onClick = {})
                        PrimaryButton("Save", onClick = {})
                        PrimaryButton("Log", onClick = {}, enabled = false)
                    }
                }
            }
        }
    }
}
