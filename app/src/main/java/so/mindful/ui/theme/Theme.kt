package so.mindful.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import so.mindful.data.settings.Appearance

/** Whether this appearance means dark surfaces, given whether the phone is in dark theme. */
fun Appearance.isDark(systemDark: Boolean): Boolean = when (this) {
    Appearance.SYSTEM -> systemDark
    Appearance.LIGHT -> false
    Appearance.DARK -> true
}

/** Whether this appearance means dark surfaces right now (follows the phone live for SYSTEM). */
@Composable
fun Appearance.isDark(): Boolean = isDark(isSystemInDarkTheme())

/** Material's roles from ours, so dialogs, menus, sheets, pickers and switches follow the theme by default. */
fun MindfulColors.toColorScheme(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = secondary,
        secondary = primary,
        onSecondary = onPrimary,
        secondaryContainer = primaryContainer,
        onSecondaryContainer = onPrimaryContainer,
        tertiary = primary,
        onTertiary = onPrimary,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceTint = primary,
        surfaceBright = surface,
        surfaceDim = background,
        surfaceContainerLowest = surface,
        surfaceContainerLow = background,
        surfaceContainer = surface,
        surfaceContainerHigh = surface,
        surfaceContainerHighest = surfaceVariant,
        inverseSurface = onSurface,
        inverseOnSurface = surface,
        outline = outline,
        outlineVariant = outlineVariant,
        error = error,
        onError = onError,
        errorContainer = error.copy(alpha = 0.12f),
        onErrorContainer = error,
    )
}

/** Wraps the whole app (and each screenshot). [colors] defaults to Ink, light: the app's original look. */
@Composable
fun MindfulTheme(colors: MindfulColors = ThemeCatalog.colors(ThemeCatalog.Ink, dark = false), content: @Composable () -> Unit) {
    val scheme = remember(colors) { colors.toColorScheme() }
    CompositionLocalProvider(LocalMindfulColors provides colors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = Typography(bodyLarge = Type.Body, bodyMedium = Type.Body),
            content = content,
        )
    }
}

/** The theme from settings: [themeKey] from [ThemeCatalog], light or dark per [appearance]. */
@Composable
fun MindfulTheme(themeKey: String, appearance: Appearance, content: @Composable () -> Unit) {
    val dark = appearance.isDark()
    val colors = remember(themeKey, dark) { ThemeCatalog.colors(ThemeCatalog.byKey(themeKey), dark) }
    MindfulTheme(colors, content)
}
