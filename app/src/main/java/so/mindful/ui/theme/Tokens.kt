package so.mindful.ui.theme

import androidx.compose.ui.graphics.Color
import so.mindful.planner.Category

/** Colours sampled from the original mindful.so screenshots in docs/reference. */
object Tokens {
    val Page = Color(0xFFFAFBF6)
    val Card = Color(0xFFFFFFFF)
    val Border = Color(0xFFEDEEE9)
    val Hairline = Color(0xFFE5E6E1)
    val Inset = Color(0xFFF5F4EF)
    val Ink = Color(0xFF161614)
    val Selected = Color(0xFF1F1E1B)
    val TextSecondary = Color(0xFF9B9C97)
    val Label = Color(0xFFAFB0AB)
    val PillBorder = Color(0xFFDCDCD6)
    val Disabled = Color(0xFFA8A8A6)

    val StripDone = Color(0xFF2A2722)
    val StripMid = Color(0xFFDCD8CC)
    val StripFaint = Color(0xFFF4F0EF)
    val StreakGreen = Color(0xFF6E7A5C)

    val BookPurple = Color(0xFF6B4B7C)
    val BookTrack = Color(0xFFE4DFDC)
    val Danger = Color(0xFF83573C)
    val Now = Color(0xFFB3483A)
    val Gold = Color(0xFFF0AE4E)
    val Positive = Color(0xFF5E7A55)
    val NewBadgeBg = Color(0xFFE6EBDF)

    // Prayer dial ring, by time of day.
    val DialDusk = Color(0xFF9A6A50)
    val DialIsha = Color(0xFF273A62)
    val DialNight = Color(0xFF3C4F6F)
    val DialPreDawn = Color(0xFFA9B3C2)
    val DialDawn = Color(0xFFD8D3CD)
    val DialDay = Color(0xFFF2F1EC)
    val DialAfternoon = Color(0xFFF1E3C8)
}

val Category.color: Color
    get() = when (this) {
        Category.PHYSICAL -> Color(0xFF7F8E6C)
        Category.SOCIAL -> Color(0xFF5F6E84)
        Category.FINANCIAL -> Color(0xFF8C7660)
        Category.EDUCATIONAL -> Color(0xFF76688A)
        Category.SPIRITUAL -> Color(0xFF878668)
    }
