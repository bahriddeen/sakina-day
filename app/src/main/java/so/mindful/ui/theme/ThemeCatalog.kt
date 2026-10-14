package so.mindful.ui.theme

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import so.mindful.R

/**
 * Every colour a screen may use, for one theme in one appearance. Screens read these through [Tokens]
 * (or `MaterialTheme.colorScheme`, which [MindfulTheme] builds from the same values), never as literals.
 */
@Immutable
data class MindfulColors(
    /** The [ThemeSpec.key] these colours came from. */
    val themeKey: String,
    val isDark: Boolean,
    /** Filled main actions: selected pills, primary buttons, add buttons, switches, ticked boxes. */
    val primary: Color,
    /** Text and icons on [primary]. */
    val onPrimary: Color,
    /** A soft tint of the accent behind selected rows and badges. */
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    /** The accent as text or a thin line on [surface] (links, selected tab); always ≥ 4.5:1 there. */
    val secondary: Color,
    val background: Color,
    val surface: Color,
    /** Insets inside cards: fields, unchecked tracks, the 0-progress track. */
    val surfaceVariant: Color,
    val onBackground: Color,
    val onSurface: Color,
    /** Secondary text: subtitles, times, hints (≥ 4.5:1 on [surface]). */
    val onSurfaceVariant: Color,
    /** Placeholders, chevrons and small uppercase labels (≥ 3:1 on [surface]). */
    val label: Color,
    /** Control borders (pills, outlined buttons). */
    val outline: Color,
    /** Card borders and row dividers. */
    val outlineVariant: Color,
    val hairline: Color,
    val disabled: Color,
    /** "Now", warnings and the "notifications are off" row. */
    val error: Color,
    val onError: Color,
    /** Done counts and positive deltas. */
    val success: Color,
    /** Destructive actions (delete, reset) and quit-habit slips. */
    val danger: Color,
    val onDanger: Color,
    val navigationSelected: Color,
    val checkboxChecked: Color,
    /** Habit strip and heatmap: done, partly done, empty. */
    val stripDone: Color,
    val stripMid: Color,
    val stripFaint: Color,
    // Colours with a fixed meaning; they follow light/dark but not the accent.
    val streakGreen: Color,
    val bookPurple: Color,
    val bookTrack: Color,
    val gold: Color,
    val newBadgeBg: Color,
    val dialDusk: Color,
    val dialIsha: Color,
    val dialNight: Color,
    val dialPreDawn: Color,
    val dialDawn: Color,
    val dialDay: Color,
    val dialAfternoon: Color,
)

/** The part of a theme that changes from one theme to the next. */
@Immutable
data class Accent(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val stripDone: Color,
    val stripMid: Color,
    val stripFaint: Color,
)

/** [key] is stored in settings and backups; never rename one. */
data class ThemeSpec(val key: String, @param:StringRes val name: Int, val light: Accent, val dark: Accent) {
    fun accent(dark: Boolean) = if (dark) this.dark else light
}

private val LightNeutral = Color(0xFFFFFFFF)
private val DarkSurface = Color(0xFF1C1C1A)

/** Mixes in sRGB, so the derived hex values match docs/THEMES.md. */
private fun mix(from: Color, to: Color, t: Float) = Color(
    red = from.red + (to.red - from.red) * t,
    green = from.green + (to.green - from.green) * t,
    blue = from.blue + (to.blue - from.blue) * t,
)

/** A light-mode accent from one colour: white text on it, soft tints for containers and the habit strip. */
fun lightAccent(primary: Color, secondary: Color = primary) = Accent(
    primary = primary,
    onPrimary = Color.White,
    primaryContainer = mix(LightNeutral, primary, 0.12f),
    onPrimaryContainer = mix(primary, Color.Black, 0.40f),
    secondary = secondary,
    stripDone = primary,
    stripMid = mix(LightNeutral, primary, 0.30f),
    stripFaint = mix(LightNeutral, primary, 0.08f),
)

/** A dark-mode accent from one light, desaturated colour: near-black text on it, deep tints behind. */
fun darkAccent(primary: Color) = Accent(
    primary = primary,
    onPrimary = mix(Color.Black, primary, 0.12f),
    primaryContainer = mix(DarkSurface, primary, 0.22f),
    onPrimaryContainer = mix(primary, Color.White, 0.55f),
    secondary = primary,
    stripDone = primary,
    stripMid = mix(DarkSurface, primary, 0.40f),
    stripFaint = mix(DarkSurface, primary, 0.14f),
)

/**
 * All themes. Ink is the app's original black-on-cream look; the others are accents named after Todoist's
 * themes (our own approximations, not Todoist's values) plus two of our own. To add a theme, add one line here
 * and a name in strings.xml.
 */
object ThemeCatalog {
    val Ink = ThemeSpec(
        "ink", R.string.theme_ink,
        light = Accent(
            primary = Color(0xFF1F1E1B), onPrimary = Color.White,
            primaryContainer = Color(0xFFEFEEEA), onPrimaryContainer = Color(0xFF161614),
            secondary = Color(0xFF161614),
            stripDone = Color(0xFF2A2722), stripMid = Color(0xFFDCD8CC), stripFaint = Color(0xFFF4F0EF),
        ),
        dark = Accent(
            primary = Color(0xFFECEBE6), onPrimary = Color(0xFF161614),
            primaryContainer = Color(0xFF2E2E2B), onPrimaryContainer = Color(0xFFECEBE6),
            secondary = Color(0xFFECEBE6),
            stripDone = Color(0xFFD9D7D0), stripMid = Color(0xFF5A5853), stripFaint = Color(0xFF2A2926),
        ),
    )

    val all: List<ThemeSpec> = listOf(
        Ink,
        ThemeSpec("raspberry", R.string.theme_raspberry, lightAccent(Color(0xFFB8285A)), darkAccent(Color(0xFFF2879F))),
        ThemeSpec("lavender", R.string.theme_lavender, lightAccent(Color(0xFF7656B8)), darkAccent(Color(0xFFC4B0F0))),
        ThemeSpec("blueberry", R.string.theme_blueberry, lightAccent(Color(0xFF2F5FC2)), darkAccent(Color(0xFF9BB8F5))),
        ThemeSpec("kale", R.string.theme_kale, lightAccent(Color(0xFF3E7D4A)), darkAccent(Color(0xFF8FCB97))),
        // Orange is the hardest hue to read white text on; the text accent is a shade darker than the fill.
        ThemeSpec("tangerine", R.string.theme_tangerine, lightAccent(Color(0xFFB85A0E), secondary = Color(0xFFA3500C)), darkAccent(Color(0xFFFFB26B))),
        ThemeSpec("moonstone", R.string.theme_moonstone, lightAccent(Color(0xFF4F6475)), darkAccent(Color(0xFFAFC2D0))),
        ThemeSpec("lagoon", R.string.theme_lagoon, lightAccent(Color(0xFF1F7A78)), darkAccent(Color(0xFF7DD3CC))),
        ThemeSpec("clay", R.string.theme_clay, lightAccent(Color(0xFFA2543A)), darkAccent(Color(0xFFEFA58A))),
    )

    private val byKey = all.associateBy { it.key }

    /** Unknown or missing keys (a newer backup, a removed theme) fall back to Ink. */
    fun byKey(key: String?): ThemeSpec = key?.let { byKey[it] } ?: Ink

    fun colors(theme: ThemeSpec, dark: Boolean): MindfulColors =
        (if (dark) DarkNeutrals else LightNeutrals).with(theme.accent(dark)).copy(themeKey = theme.key)
}

/** Neutrals shared by every theme; [with] adds a theme's accent. */
private class Neutrals(val base: MindfulColors) {
    fun with(a: Accent) = base.copy(
        primary = a.primary,
        onPrimary = a.onPrimary,
        primaryContainer = a.primaryContainer,
        onPrimaryContainer = a.onPrimaryContainer,
        secondary = a.secondary,
        navigationSelected = a.secondary,
        checkboxChecked = a.primary,
        stripDone = a.stripDone,
        stripMid = a.stripMid,
        stripFaint = a.stripFaint,
    )
}

/** Sampled from the original mindful.so screenshots (docs/reference), with grey text darkened to meet WCAG AA. */
private val LightNeutrals = Neutrals(
    MindfulColors(
        themeKey = "",
        isDark = false,
        primary = Color.Unspecified, onPrimary = Color.Unspecified,
        primaryContainer = Color.Unspecified, onPrimaryContainer = Color.Unspecified, secondary = Color.Unspecified,
        background = Color(0xFFFAFBF6),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFF5F4EF),
        onBackground = Color(0xFF161614),
        onSurface = Color(0xFF161614),
        onSurfaceVariant = Color(0xFF6F706A),
        label = Color(0xFF8A8B85),
        outline = Color(0xFFDCDCD6),
        outlineVariant = Color(0xFFEDEEE9),
        hairline = Color(0xFFE5E6E1),
        disabled = Color(0xFFA8A8A6),
        error = Color(0xFFB3483A),
        onError = Color.White,
        success = Color(0xFF5E7A55),
        danger = Color(0xFF83573C),
        onDanger = Color.White,
        navigationSelected = Color.Unspecified, checkboxChecked = Color.Unspecified,
        stripDone = Color.Unspecified, stripMid = Color.Unspecified, stripFaint = Color.Unspecified,
        streakGreen = Color(0xFF6E7A5C),
        bookPurple = Color(0xFF6B4B7C),
        bookTrack = Color(0xFFE4DFDC),
        gold = Color(0xFFF0AE4E),
        newBadgeBg = Color(0xFFE6EBDF),
        dialDusk = Color(0xFF9A6A50),
        dialIsha = Color(0xFF273A62),
        dialNight = Color(0xFF3C4F6F),
        dialPreDawn = Color(0xFFA9B3C2),
        dialDawn = Color(0xFFD8D3CD),
        dialDay = Color(0xFFF2F1EC),
        dialAfternoon = Color(0xFFF1E3C8),
    ),
)

/** Warm near-blacks, so dark mode keeps the paper-and-ink feel instead of Material's blue-grey. */
private val DarkNeutrals = Neutrals(
    LightNeutrals.base.copy(
        isDark = true,
        background = Color(0xFF121211),
        surface = DarkSurface,
        surfaceVariant = Color(0xFF272724),
        onBackground = Color(0xFFECEBE6),
        onSurface = Color(0xFFECEBE6),
        onSurfaceVariant = Color(0xFFA8A79F),
        label = Color(0xFF85847E),
        outline = Color(0xFF46453F),
        outlineVariant = Color(0xFF2E2E2B),
        hairline = Color(0xFF292926),
        disabled = Color(0xFF5A5954),
        error = Color(0xFFEF8E80),
        onError = Color(0xFF2B0B06),
        success = Color(0xFF9CC28F),
        danger = Color(0xFFD9A07E),
        onDanger = Color(0xFF2A160A),
        streakGreen = Color(0xFFA3B38D),
        bookPurple = Color(0xFFB79AC8),
        bookTrack = Color(0xFF3A3634),
        newBadgeBg = Color(0xFF2E3529),
        dialIsha = Color(0xFF3A5490),
        dialNight = Color(0xFF4A5F82),
        dialPreDawn = Color(0xFF5C6878),
        dialDawn = Color(0xFF4A4642),
        dialDay = Color(0xFF3B3A35),
        dialAfternoon = Color(0xFF5A4E39),
    ),
)

/** The active theme's colours, provided by [MindfulTheme]. Default: Ink, light (so previews work without a theme). */
val LocalMindfulColors = staticCompositionLocalOf { ThemeCatalog.colors(ThemeCatalog.Ink, dark = false) }
