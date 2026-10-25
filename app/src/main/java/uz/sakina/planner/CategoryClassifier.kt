package uz.sakina.planner

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import uz.sakina.util.MindfulJson

private val APOSTROPHES = charArrayOf('ʻ', 'ʼ', '’', '‘', '`')

/** Lowercases and maps Uzbek apostrophe variants to `'`, preserving length. */
fun normalizeApostrophes(text: String): String =
    buildString(text.length) { for (c in text) append(if (c in APOSTROPHES) '\'' else c.lowercaseChar()) }

/**
 * Uzbek in the 2026 alphabet (ş, ç, ö, ğ) written the current way (sh, ch, o', g'), lowercased, so keyword
 * lookups match either spelling. Changes the length; don't use it where match positions matter.
 */
fun uzbekToDigraphs(text: String): String = buildString(text.length + 4) {
    for (c in normalizeApostrophes(text)) when (c) {
        'ş' -> append("sh"); 'ç' -> append("ch"); 'ö' -> append("o'"); 'ğ' -> append("g'")
        else -> append(c)
    }
}

class CategoryClassifier(private val keywords: Map<String, Category>) {
    private val prefixKeywords = keywords.keys.filter { it.length >= 4 }.sortedByDescending { it.length }

    fun classify(title: String): Category? {
        val words = uzbekToDigraphs(title).split(WORD_SPLIT).filter { it.isNotBlank() }
        val votes = LinkedHashMap<Category, Int>()
        for (word in words) {
            val category = keywords[word]
                ?: prefixKeywords.firstOrNull { word.startsWith(it) }?.let { keywords.getValue(it) }
                ?: continue
            votes[category] = (votes[category] ?: 0) + 1
        }
        // A tie goes to Spiritual: a faith word names what the task is about ("Read Quran", "Qur'on o'qish").
        val top = votes.values.maxOrNull() ?: return null
        val tied = votes.filterValues { it == top }.keys
        return if (Category.SPIRITUAL in tied) Category.SPIRITUAL else tied.first()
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
            RUSSIAN_KEYWORDS.forEach { (word, category) -> map.putIfAbsent(word, category) }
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

        // Russian words change their endings, so most of these are stems: four letters or more also match as a
        // prefix ("трениров" finds "тренировка", "тренировки"). Shorter words, and ones that would catch others
        // as a prefix ("брат" in "брать", "пост" in "поставить"), are listed in the forms people write.
        private val RUSSIAN_KEYWORDS: Map<String, Category> = buildMap {
            listOf(
                "спорт", "спортзал", "зал", "качалк", "трениров", "бег", "бегать", "пробежк", "прогулк", "погулять",
                "ходьб", "плаван", "бассейн", "футбол", "зарядк", "упражнен", "фитнес", "йога", "растяжк", "отжиман",
                "подтягиван", "завтрак", "обед", "ужин", "еда", "сон", "спать", "душ", "уборк", "убраться", "стирк",
                "велосипед", "врач", "доктор", "стоматолог", "лекарств", "таблетк", "омовени", "гусль",
            ).forEach { put(it, Category.PHYSICAL) }
            listOf(
                "семья", "семье", "семьей", "семьёй", "мама", "маме", "маму", "мамой", "папа", "папе", "папу", "папой",
                "родител", "брату", "брата", "братом", "сестр", "друзья", "друзей", "друзьями", "другу", "друга", "гости", "гостей",
                "свадьб", "звонок", "позвонить", "позвони", "встреч", "дети", "детьми", "детям", "ребёнк", "ребенк",
                "родствен", "сосед", "навестить", "общени",
            ).forEach { put(it, Category.SOCIAL) }
            listOf(
                "работ", "деньг", "денег", "оплат", "платёж", "платеж", "продаж", "бизнес", "бюджет", "покупк",
                "купить", "рынок", "садака", "закят", "счёт", "счет", "налог", "зарплат", "инвест",
            ).forEach { put(it, Category.FINANCIAL) }
            listOf(
                "книг", "чтени", "читать", "почитать", "прочитать", "урок", "курс", "экзамен", "английск", "арабск",
                "язык", "школ", "университет", "учёб", "учеб", "изуч", "программир", "подготовк", "лекци", "домашк",
                "конспект", "слова",
            ).forEach { put(it, Category.EDUCATIONAL) }
            listOf(
                "намаз", "зикр", "дуа", "молитв", "коран", "тилават", "поститься", "ураза", "тасбих",
                "хадис", "тафсир", "истигфар", "тахаджуд", "салават", "мечет",
            ).forEach { put(it, Category.SPIRITUAL) }
        }
    }
}
