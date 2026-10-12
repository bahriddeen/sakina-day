package so.mindful.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val colors = lightColorScheme(
    primary = Tokens.Selected,
    onPrimary = Tokens.Card,
    secondary = Tokens.Selected,
    onSecondary = Tokens.Card,
    background = Tokens.Page,
    onBackground = Tokens.Ink,
    surface = Tokens.Card,
    onSurface = Tokens.Ink,
    surfaceVariant = Tokens.Inset,
    onSurfaceVariant = Tokens.TextSecondary,
    surfaceContainer = Tokens.Card,
    surfaceContainerHigh = Tokens.Card,
    surfaceContainerLow = Tokens.Page,
    outline = Tokens.PillBorder,
    outlineVariant = Tokens.Border,
    error = Tokens.Now,
)

@Composable
fun MindfulTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = colors,
        typography = Typography(bodyLarge = Type.Body, bodyMedium = Type.Body),
        content = content,
    )
}
