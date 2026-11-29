package uz.sakina.planner

/** The marks people and phones write after o and g: ʻ, ‘, ’ and the plain apostrophe. */
private const val MARK = "[ʻ‘’']"

private val NEW_LETTERS = listOf(
    Regex("O$MARK") to "Ö", Regex("o$MARK") to "ö", Regex("G$MARK") to "Ğ", Regex("g$MARK") to "ğ",
    Regex("S[Hh]") to "Ş", Regex("sh") to "ş", Regex("C[Hh]") to "Ç", Regex("ch") to "ç",
)

/**
 * Uzbek written the old way (sh, ch, oʻ, gʻ) in the 2026 alphabet (ş, ç, ö, ğ), for text the app doesn't write
 * itself, such as the weekday names Android supplies. "ng" and the tutuq belgisi stay. Only for Uzbek text.
 */
fun uzbekToNewAlphabet(text: String): String = NEW_LETTERS.fold(text) { s, (old, new) -> old.replace(s, new) }
