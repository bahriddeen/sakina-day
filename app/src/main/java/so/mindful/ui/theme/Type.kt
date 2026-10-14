package so.mindful.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** The original app used the phone's system sans and system monospace; so do we. Colours come from the theme. */
object Type {
    val ScreenTitle: TextStyle @Composable @ReadOnlyComposable get() = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Medium, color = Tokens.Ink)
    val ScreenSubtitle: TextStyle @Composable @ReadOnlyComposable get() = TextStyle(fontSize = 14.sp, color = Tokens.TextSecondary)
    val CardTitle: TextStyle @Composable @ReadOnlyComposable get() = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Medium, color = Tokens.Ink)
    val Body: TextStyle @Composable @ReadOnlyComposable get() = TextStyle(fontSize = 16.sp, color = Tokens.Ink)
    val BodyStrong: TextStyle @Composable @ReadOnlyComposable get() = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Medium, color = Tokens.Ink)
    val TaskTitle: TextStyle @Composable @ReadOnlyComposable get() = TextStyle(fontSize = 17.sp, color = Tokens.Ink)
    val Secondary: TextStyle @Composable @ReadOnlyComposable get() = TextStyle(fontSize = 14.sp, color = Tokens.TextSecondary)
    val Label: TextStyle @Composable @ReadOnlyComposable get() = TextStyle(fontSize = 12.sp, letterSpacing = 1.sp, color = Tokens.Label)
    val Mono: TextStyle @Composable @ReadOnlyComposable get() = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp, color = Tokens.TextSecondary)
    val MonoStrong: TextStyle @Composable @ReadOnlyComposable get() = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 16.sp, color = Tokens.Ink)
    val Big: TextStyle @Composable @ReadOnlyComposable get() = TextStyle(fontSize = 34.sp, color = Tokens.Ink)
    val Number: TextStyle @Composable @ReadOnlyComposable get() = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Medium, color = Tokens.Ink)
    /** Counts and times in the system sans with tabular digits, so "1,604" and "16:04" don't jump or spread out. */
    val Figures: TextStyle @Composable @ReadOnlyComposable get() = TextStyle(fontSize = 16.sp, color = Tokens.Ink, fontFeatureSettings = "tnum")
    val FiguresStrong: TextStyle @Composable @ReadOnlyComposable get() = Figures.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium)
}
