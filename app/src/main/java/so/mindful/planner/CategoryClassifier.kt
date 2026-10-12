package so.mindful.planner

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import so.mindful.util.MindfulJson

private val APOSTROPHES = charArrayOf('ʻ', 'ʼ', '’', '‘', '`')

/** Lowercases and maps Uzbek apostrophe variants to `'`, preserving length. */
fun normalizeApostrophes(text: String): String =
    buildString(text.length) { for (c in text) append(if (c in APOSTROPHES) '\'' else c.lowercaseChar()) }

class CategoryClassifier(private val keywords: Map<String, Category>) {
    private val prefixKeywords = keywords.keys.filter { it.length >= 4 }.sortedByDescending { it.length }

    fun classify(title: String): Category? {
        val words = normalizeApostrophes(title).split(WORD_SPLIT).filter { it.isNotBlank() }
        val votes = LinkedHashMap<Category, Int>()
        for (word in words) {
            val category = keywords[word]
                ?: prefixKeywords.firstOrNull { word.startsWith(it) }?.let { keywords.getValue(it) }
                ?: continue
            votes[category] = (votes[category] ?: 0) + 1
        }
        return votes.maxByOrNull { it.value }?.key
    }

    companion object {
        private val WORD_SPLIT = Regex("[^\\p{L}']+")

        fun load(): CategoryClassifier {
            val stream = requireNotNull(CategoryClassifier::class.java.getResourceAsStream("/category_keywords.json"))
            val table = MindfulJson.decodeFromString(
                MapSerializer(String.serializer(), ListSerializer(String.serializer())),
                stream.bufferedReader().use { it.readText() },
            )
            val map = HashMap<String, Category>()
            for ((name, words) in table) {
                val category = Category.valueOf(name.uppercase())
                words.forEach { map[normalizeApostrophes(it)] = category }
            }
            UZBEK_KEYWORDS.forEach { (word, category) -> map.putIfAbsent(word, category) }
            return CategoryClassifier(map)
        }

        private val UZBEK_KEYWORDS: Map<String, Category> = buildMap {
            listOf(
                "sport", "zal", "yugurish", "yurish", "sayr", "suzish", "futbol", "mashq", "trenirovka",
                "nonushta", "tushlik", "ovqat", "uxlash", "uyqu", "dush", "tozalash", "velosiped",
                "shifokor", "doktor", "dori", "tahorat", "g'usl", "kir",
            ).forEach { put(it, Category.PHYSICAL) }
            listOf(
                "oila", "ota", "ona", "onam", "otam", "aka", "uka", "opa", "singil", "do'st", "mehmon",
                "to'y", "qo'ng'iroq", "uchrashuv", "bolalar", "farzand", "qarindosh", "qo'shni", "ziyorat", "suhbat",
            ).forEach { put(it, Category.SOCIAL) }
            listOf(
                "ish", "pul", "to'lov", "savdo", "biznes", "hisob", "byudjet", "xarid", "bozor", "sadaqa", "zakot",
            ).forEach { put(it, Category.FINANCIAL) }
            listOf(
                "kitob", "o'qish", "dars", "kurs", "imtihon", "ingliz", "arab", "til", "maktab",
                "universitet", "o'rganish", "dasturlash", "tayyorgarlik",
            ).forEach { put(it, Category.EDUCATIONAL) }
            listOf(
                "namoz", "zikr", "duo", "qur'on", "quron", "tilovat", "ro'za", "tasbeh", "hadis", "tafsir",
                "istig'for", "tahajjud", "salovat",
            ).forEach { put(it, Category.SPIRITUAL) }
        }
    }
}
