package uz.sakina.alarm.task

import java.util.Locale
import uz.sakina.planner.uzbekToNewAlphabet

/** Whether the phrase was typed: the words and letters count; capitals, marks, spacing and Uzbek spelling don't. */
object TypingCheck {
    private val marks = Regex("""[^\p{L}\p{N} ]""")
    private val spaces = Regex("""\s+""")

    fun matches(phrase: String, typed: String): Boolean {
        val words = words(phrase)
        // A phrase of nothing but marks has no words to compare, so it has to be typed as it is.
        return if (words.isEmpty()) typed.trim().isNotEmpty() && typed.trim() == phrase.trim() else words == words(typed)
    }

    private fun words(text: String): String = text
        .replace('ʼ', '\'').replace('`', '\'')
        .let(::uzbekToNewAlphabet)
        .lowercase(Locale.ROOT)
        .replace('ё', 'е')
        .replace(spaces, " ")
        .replace(marks, "")
        .replace(spaces, " ")
        .trim()
}
