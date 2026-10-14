package so.mindful.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import so.mindful.planner.Category

/**
 * The app's colour roles, read from the active theme ([LocalMindfulColors]). The names predate themes:
 * Page = background, Card = surface, Ink = onSurface, Selected = primary, and so on (see docs/THEMES.md).
 * Read them in composition; inside a Canvas or a remember block, read into a local first.
 */
object Tokens {
    private val c: MindfulColors @Composable @ReadOnlyComposable get() = LocalMindfulColors.current

    val Page: Color @Composable @ReadOnlyComposable get() = c.background
    val Card: Color @Composable @ReadOnlyComposable get() = c.surface
    val Border: Color @Composable @ReadOnlyComposable get() = c.outlineVariant
    val Hairline: Color @Composable @ReadOnlyComposable get() = c.hairline
    val Inset: Color @Composable @ReadOnlyComposable get() = c.surfaceVariant
    val Ink: Color @Composable @ReadOnlyComposable get() = c.onSurface
    val Selected: Color @Composable @ReadOnlyComposable get() = c.primary
    /** Text and icons on [Selected]. */
    val OnSelected: Color @Composable @ReadOnlyComposable get() = c.onPrimary
    val SelectedContainer: Color @Composable @ReadOnlyComposable get() = c.primaryContainer
    val OnSelectedContainer: Color @Composable @ReadOnlyComposable get() = c.onPrimaryContainer
    /** The accent as text on a card: links, "Turn on", the selected tab. */
    val Accent: Color @Composable @ReadOnlyComposable get() = c.secondary
    val NavSelected: Color @Composable @ReadOnlyComposable get() = c.navigationSelected
    val CheckboxChecked: Color @Composable @ReadOnlyComposable get() = c.checkboxChecked
    val TextSecondary: Color @Composable @ReadOnlyComposable get() = c.onSurfaceVariant
    val Label: Color @Composable @ReadOnlyComposable get() = c.label
    val PillBorder: Color @Composable @ReadOnlyComposable get() = c.outline
    val Disabled: Color @Composable @ReadOnlyComposable get() = c.disabled

    val StripDone: Color @Composable @ReadOnlyComposable get() = c.stripDone
    val StripMid: Color @Composable @ReadOnlyComposable get() = c.stripMid
    val StripFaint: Color @Composable @ReadOnlyComposable get() = c.stripFaint
    val StreakGreen: Color @Composable @ReadOnlyComposable get() = c.streakGreen

    val BookPurple: Color @Composable @ReadOnlyComposable get() = c.bookPurple
    val BookTrack: Color @Composable @ReadOnlyComposable get() = c.bookTrack
    val Danger: Color @Composable @ReadOnlyComposable get() = c.danger
    val OnDanger: Color @Composable @ReadOnlyComposable get() = c.onDanger
    val Now: Color @Composable @ReadOnlyComposable get() = c.error
    val OnNow: Color @Composable @ReadOnlyComposable get() = c.onError
    val Gold: Color @Composable @ReadOnlyComposable get() = c.gold
    val Positive: Color @Composable @ReadOnlyComposable get() = c.success
    val NewBadgeBg: Color @Composable @ReadOnlyComposable get() = c.newBadgeBg

    // Prayer dial ring, by time of day.
    val DialDusk: Color @Composable @ReadOnlyComposable get() = c.dialDusk
    val DialIsha: Color @Composable @ReadOnlyComposable get() = c.dialIsha
    val DialNight: Color @Composable @ReadOnlyComposable get() = c.dialNight
    val DialPreDawn: Color @Composable @ReadOnlyComposable get() = c.dialPreDawn
    val DialDawn: Color @Composable @ReadOnlyComposable get() = c.dialDawn
    val DialDay: Color @Composable @ReadOnlyComposable get() = c.dialDay
    val DialAfternoon: Color @Composable @ReadOnlyComposable get() = c.dialAfternoon
}

/** A fixed mid-tone (category, habit or token colour) lifted so it still reads as text on dark cards. */
val Color.readable: Color
    @Composable @ReadOnlyComposable get() = if (LocalMindfulColors.current.isDark) lerp(this, Color.White, 0.35f) else this

/** Mid-tone colours that read on both light and dark cards, so they don't change with the theme. */
val Category.color: Color
    get() = when (this) {
        Category.PHYSICAL -> Color(0xFF7F8E6C)
        Category.SOCIAL -> Color(0xFF5F6E84)
        Category.FINANCIAL -> Color(0xFF8C7660)
        Category.EDUCATIONAL -> Color(0xFF76688A)
        Category.SPIRITUAL -> Color(0xFF878668)
    }
