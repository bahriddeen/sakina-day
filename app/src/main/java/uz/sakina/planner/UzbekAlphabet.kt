package uz.sakina.planner

private val NEW_LETTERS = listOf(
    Regex("O[ʻ‘]") to "Ö", Regex("o[ʻ‘]") to "ö", Regex("G[ʻ‘]") to "Ğ", Regex("g[ʻ‘]") to "ğ",
    Regex("S[Hh]") to "Ş", Regex("sh") to "ş", Regex("C[Hh]") to "Ç", Regex("ch") to "ç",
)

/**
 * Uzbek written the old way (sh, ch, oʻ, gʻ) in the 2026 alphabet (ş, ç, ö, ğ), for text the app doesn't write
 * itself, such as the weekday names Android supplies. "ng" and the tutuq belgisi stay. Only for Uzbek text.
 */
fun uzbekToNewAlphabet(text: String): String = NEW_LETTERS.fold(text) { s, (old, new) -> old.replace(s, new) }
