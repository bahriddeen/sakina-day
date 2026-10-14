package so.mindful.ui.icons

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsBike
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Bathtub
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.CleanHands
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Hiking
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Laptop
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocalDrink
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.LocalLaundryService
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MobileOff
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Mosque
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.NoDrinks
import androidx.compose.material.icons.outlined.NoFood
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Park
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.Pool
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Shower
import androidx.compose.material.icons.outlined.SmokeFree
import androidx.compose.material.icons.outlined.SmokingRooms
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.SportsBasketball
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.SportsTennis
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.TvOff
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material.icons.outlined.Yard
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import so.mindful.planner.Category
import so.mindful.ui.theme.Tokens

/** One picker icon: a stable [key] ("material:run"), its group and English + Uzbek search words. */
data class IconEntry(val key: String, val icon: ImageVector, val group: IconGroup, val words: String)

enum class IconGroup { FAITH, HEALTH, SPORT, LEARNING, WORK, HOME, MONEY, PEOPLE, NATURE, QUIT }

/** Picker icons and emoji. Keys are stored, so never rename one; add new ones instead. */
object IconCatalog {
    private fun m(name: String, icon: ImageVector, group: IconGroup, words: String) = IconEntry("material:$name", icon, group, "$name $words")

    val icons: List<IconEntry> = listOf(
        m("mosque", Icons.Outlined.Mosque, IconGroup.FAITH, "prayer namoz masjid salah"),
        m("quran", Icons.AutoMirrored.Outlined.MenuBook, IconGroup.FAITH, "quran read book qur'on kitob"),
        m("stories", Icons.Outlined.AutoStories, IconGroup.FAITH, "read book hadith kitob"),
        m("dawn", Icons.Outlined.WbTwilight, IconGroup.FAITH, "fajr dawn morning bomdod tong"),
        m("sun", Icons.Outlined.WbSunny, IconGroup.FAITH, "morning day sun quyosh"),
        m("night", Icons.Outlined.NightsStay, IconGroup.FAITH, "tahajjud night isha tun"),
        m("charity", Icons.Outlined.VolunteerActivism, IconGroup.FAITH, "sadaqah charity give xayr"),
        m("dhikr", Icons.Outlined.SelfImprovement, IconGroup.FAITH, "dhikr meditate calm zikr"),
        m("run", Icons.AutoMirrored.Outlined.DirectionsRun, IconGroup.SPORT, "run jog yugurish"),
        m("walk", Icons.AutoMirrored.Outlined.DirectionsWalk, IconGroup.SPORT, "walk steps yurish"),
        m("bike", Icons.AutoMirrored.Outlined.DirectionsBike, IconGroup.SPORT, "bike cycle velosiped"),
        m("gym", Icons.Outlined.FitnessCenter, IconGroup.SPORT, "gym workout weights sport"),
        m("swim", Icons.Outlined.Pool, IconGroup.SPORT, "swim pool suzish"),
        m("hike", Icons.Outlined.Hiking, IconGroup.SPORT, "hike mountain tog"),
        m("football", Icons.Outlined.SportsSoccer, IconGroup.SPORT, "football soccer futbol"),
        m("basketball", Icons.Outlined.SportsBasketball, IconGroup.SPORT, "basketball"),
        m("tennis", Icons.Outlined.SportsTennis, IconGroup.SPORT, "tennis"),
        m("sleep", Icons.Outlined.Bedtime, IconGroup.HEALTH, "sleep bed uyqu"),
        m("water", Icons.Outlined.WaterDrop, IconGroup.HEALTH, "water drink hydrate suv"),
        m("drink", Icons.Outlined.LocalDrink, IconGroup.HEALTH, "glass drink ichish"),
        m("meal", Icons.Outlined.Restaurant, IconGroup.HEALTH, "eat meal food ovqat"),
        m("tea", Icons.Outlined.LocalCafe, IconGroup.HEALTH, "tea coffee choy"),
        m("medicine", Icons.Outlined.Medication, IconGroup.HEALTH, "pill medicine dori"),
        m("heart", Icons.Outlined.MonitorHeart, IconGroup.HEALTH, "heart health yurak"),
        m("love", Icons.Outlined.Favorite, IconGroup.HEALTH, "love heart sevgi"),
        m("mind", Icons.Outlined.Psychology, IconGroup.HEALTH, "mind think brain aql"),
        m("health", Icons.Outlined.HealthAndSafety, IconGroup.HEALTH, "health safety sogliq"),
        m("spa", Icons.Outlined.Spa, IconGroup.HEALTH, "relax spa dam"),
        m("shower", Icons.Outlined.Shower, IconGroup.HEALTH, "shower wash dush"),
        m("bath", Icons.Outlined.Bathtub, IconGroup.HEALTH, "bath ghusl vanna"),
        m("wudu", Icons.Outlined.CleanHands, IconGroup.HEALTH, "wash hands wudu tahorat"),
        m("school", Icons.Outlined.School, IconGroup.LEARNING, "study school learn oqish"),
        m("books", Icons.AutoMirrored.Outlined.LibraryBooks, IconGroup.LEARNING, "books library kitoblar"),
        m("language", Icons.Outlined.Translate, IconGroup.LEARNING, "language english arabic til"),
        m("globe", Icons.Outlined.Language, IconGroup.LEARNING, "world web dunyo"),
        m("idea", Icons.Outlined.Lightbulb, IconGroup.LEARNING, "idea think goya"),
        m("science", Icons.Outlined.Science, IconGroup.LEARNING, "science lab ilm"),
        m("math", Icons.Outlined.Calculate, IconGroup.LEARNING, "math calculate matematika"),
        m("write", Icons.Outlined.EditNote, IconGroup.LEARNING, "write journal yozish"),
        m("draw", Icons.Outlined.Draw, IconGroup.LEARNING, "draw sketch chizish"),
        m("paint", Icons.Outlined.Brush, IconGroup.LEARNING, "paint art rasm"),
        m("palette", Icons.Outlined.Palette, IconGroup.LEARNING, "art design"),
        m("music", Icons.Outlined.MusicNote, IconGroup.LEARNING, "music nasheed musiqa"),
        m("listen", Icons.Outlined.Headphones, IconGroup.LEARNING, "listen podcast eshitish"),
        m("speak", Icons.Outlined.Mic, IconGroup.LEARNING, "speak voice gapirish"),
        m("photo", Icons.Outlined.CameraAlt, IconGroup.LEARNING, "photo camera rasm"),
        m("code", Icons.Outlined.Code, IconGroup.WORK, "code program dastur"),
        m("laptop", Icons.Outlined.Laptop, IconGroup.WORK, "computer laptop kompyuter"),
        m("work", Icons.Outlined.Work, IconGroup.WORK, "work job ish"),
        m("timer", Icons.Outlined.Timer, IconGroup.WORK, "timer focus taymer"),
        m("alarm", Icons.Outlined.Alarm, IconGroup.WORK, "alarm wake budilnik"),
        m("schedule", Icons.Outlined.Schedule, IconGroup.WORK, "time clock vaqt"),
        m("event", Icons.Outlined.Event, IconGroup.WORK, "calendar event kalendar"),
        m("home", Icons.Outlined.Home, IconGroup.HOME, "home house uy"),
        m("clean", Icons.Outlined.CleaningServices, IconGroup.HOME, "clean tidy tozalash"),
        m("laundry", Icons.Outlined.LocalLaundryService, IconGroup.HOME, "laundry wash kir"),
        m("kitchen", Icons.Outlined.Kitchen, IconGroup.HOME, "cook kitchen oshxona"),
        m("garden", Icons.Outlined.Yard, IconGroup.HOME, "garden plants bog"),
        m("bed", Icons.Outlined.Bed, IconGroup.HOME, "bed make karavot"),
        m("pets", Icons.Outlined.Pets, IconGroup.HOME, "pet cat dog"),
        m("kids", Icons.Outlined.ChildCare, IconGroup.PEOPLE, "kids child bola"),
        m("family", Icons.Outlined.FamilyRestroom, IconGroup.PEOPLE, "family parents oila"),
        m("friends", Icons.Outlined.Groups, IconGroup.PEOPLE, "friends group dostlar"),
        m("people", Icons.Outlined.People, IconGroup.PEOPLE, "people odamlar"),
        m("call", Icons.Outlined.Call, IconGroup.PEOPLE, "call phone parents qongiroq"),
        m("chat", Icons.Outlined.Chat, IconGroup.PEOPLE, "message chat xabar"),
        m("email", Icons.Outlined.Email, IconGroup.PEOPLE, "email mail pochta"),
        m("kindness", Icons.Outlined.Handshake, IconGroup.PEOPLE, "kindness help yordam"),
        m("gift", Icons.Outlined.CardGiftcard, IconGroup.PEOPLE, "gift sovga"),
        m("celebrate", Icons.Outlined.Celebration, IconGroup.PEOPLE, "celebrate party bayram"),
        m("save", Icons.Outlined.Savings, IconGroup.MONEY, "save money jamgarma"),
        m("wallet", Icons.Outlined.AccountBalanceWallet, IconGroup.MONEY, "wallet budget hamyon"),
        m("pay", Icons.Outlined.Payments, IconGroup.MONEY, "pay bills tolov"),
        m("card", Icons.Outlined.CreditCard, IconGroup.MONEY, "card karta"),
        m("shop", Icons.Outlined.ShoppingCart, IconGroup.MONEY, "shopping xarid"),
        m("receipt", Icons.Outlined.Receipt, IconGroup.MONEY, "receipt expenses chek"),
        m("invest", Icons.AutoMirrored.Outlined.TrendingUp, IconGroup.MONEY, "invest growth sarmoya"),
        m("park", Icons.Outlined.Park, IconGroup.NATURE, "park tree daraxt"),
        m("eco", Icons.Outlined.Eco, IconGroup.NATURE, "nature leaf tabiat"),
        m("flower", Icons.Outlined.LocalFlorist, IconGroup.NATURE, "flower gul"),
        m("mountain", Icons.Outlined.Terrain, IconGroup.NATURE, "mountain tog"),
        m("beach", Icons.Outlined.BeachAccess, IconGroup.NATURE, "beach holiday dam olish"),
        m("no-smoking", Icons.Outlined.SmokeFree, IconGroup.QUIT, "smoke quit cigarette chekish"),
        m("smoking", Icons.Outlined.SmokingRooms, IconGroup.QUIT, "smoke cigarette sigaret"),
        m("no-phone", Icons.Outlined.MobileOff, IconGroup.QUIT, "phone social media telefon"),
        m("no-tv", Icons.Outlined.TvOff, IconGroup.QUIT, "tv series serial"),
        m("no-sugar", Icons.Outlined.NoFood, IconGroup.QUIT, "sugar junk food shirinlik"),
        m("no-drinks", Icons.Outlined.NoDrinks, IconGroup.QUIT, "soda drinks ichimlik"),
        m("block", Icons.Outlined.Block, IconGroup.QUIT, "stop quit block toxtatish"),
    )

    /** Emoji with search words. */
    val emoji: List<Pair<String, String>> = listOf(
        "🕌" to "mosque masjid", "📿" to "dhikr beads tasbeh", "📖" to "quran book kitob", "🤲" to "dua", "🌙" to "night moon oy",
        "☀️" to "sun morning", "🌅" to "fajr dawn", "⭐" to "star", "🕋" to "kaaba hajj", "💧" to "water wudu suv",
        "🏃" to "run", "🚶" to "walk", "🚴" to "bike", "🏋️" to "gym weights", "🧘" to "meditate yoga", "🏊" to "swim",
        "⚽" to "football", "🏀" to "basketball", "🎾" to "tennis", "🥾" to "hike", "🤸" to "stretch",
        "😴" to "sleep", "🛏️" to "bed", "🥗" to "salad healthy", "🍎" to "apple fruit", "🥛" to "milk", "🍵" to "tea",
        "☕" to "coffee", "💊" to "pill medicine", "🦷" to "teeth brush", "🚿" to "shower", "❤️" to "heart love",
        "📚" to "books study", "✍️" to "write journal", "🧠" to "brain learn", "💻" to "laptop code", "🗣️" to "language speak",
        "🎧" to "listen podcast", "🎨" to "art paint", "🎵" to "music", "📷" to "photo", "🔬" to "science",
        "💼" to "work", "⏰" to "alarm wake", "📅" to "calendar", "✅" to "done check", "🎯" to "goal target",
        "🏠" to "home", "🧹" to "clean", "🧺" to "laundry", "🍳" to "cook", "🌱" to "plant grow", "🐈" to "cat pet",
        "👨‍👩‍👧" to "family", "👶" to "baby kids", "📞" to "call parents", "💬" to "chat", "🤝" to "help kindness", "🎁" to "gift",
        "💰" to "money save", "💳" to "card", "🛒" to "shopping", "📈" to "invest", "🧾" to "bills",
        "🌳" to "tree nature", "🌸" to "flower", "⛰️" to "mountain", "🌊" to "sea",
        "🚭" to "no smoking", "📵" to "no phone", "🍬" to "sugar candy", "🍔" to "junk food", "🥤" to "soda", "📺" to "tv",
        "🎮" to "games", "🛑" to "stop quit",
    )

    private val byKey = icons.associateBy { it.key }

    fun icon(key: String?): ImageVector? = key?.let { byKey[it]?.icon }

    fun emojiOf(key: String?): String? = key?.takeIf { it.startsWith("emoji:") }?.removePrefix("emoji:")

    /** The icon shown when none was picked. */
    fun default(category: Category?): ImageVector = when (category) {
        Category.SPIRITUAL -> Icons.Outlined.Mosque
        Category.PHYSICAL -> Icons.Outlined.FitnessCenter
        Category.EDUCATIONAL -> Icons.Outlined.School
        Category.SOCIAL -> Icons.Outlined.Groups
        Category.FINANCIAL -> Icons.Outlined.Savings
        null -> Icons.AutoMirrored.Outlined.MenuBook
    }

    fun search(query: String): List<IconEntry> {
        val q = query.trim().lowercase()
        return if (q.isEmpty()) icons else icons.filter { it.words.contains(q) }
    }

    fun searchEmoji(query: String): List<Pair<String, String>> {
        val q = query.trim().lowercase()
        return if (q.isEmpty()) emoji else emoji.filter { it.second.contains(q) }
    }
}

/** Habit and book colours, tuned for the light theme. Keys are stored; never rename. */
object HabitPalette {
    val colors: List<Pair<String, Color>> = listOf(
        "ink" to Color(0xFF2A2722),
        "red" to Color(0xFFD65A50),
        "coral" to Color(0xFFE5795F),
        "orange" to Color(0xFFE08A35),
        "amber" to Color(0xFFD9A231),
        "olive" to Color(0xFFA3A03A),
        "lime" to Color(0xFF86A83A),
        "green" to Color(0xFF55985A),
        "sage" to Color(0xFF7F8E6C),
        "teal" to Color(0xFF3A958A),
        "cyan" to Color(0xFF3796AE),
        "sky" to Color(0xFF4A88CC),
        "blue" to Color(0xFF5570CF),
        "indigo" to Color(0xFF6A62C2),
        "violet" to Color(0xFF8A5FC2),
        "plum" to Color(0xFFA35AA8),
        "pink" to Color(0xFFCC5C9C),
        "rose" to Color(0xFFCF5F78),
        "brown" to Color(0xFF8C6A54),
        "slate" to Color(0xFF6B7889),
        "stone" to Color(0xFF9A948A),
    )
    private val byKey = colors.toMap()

    /** The picked colour, or the app's ink when none (light theme values; screens use [color]). */
    fun of(key: String?): Color = key?.let { byKey[it] } ?: Color(0xFF2A2722)

    /**
     * The colour to draw with in the current theme. "ink" follows the theme's text colour, so it stays visible
     * in dark mode; no colour at all follows the theme's accent (black in Ink, the accent elsewhere).
     */
    @Composable @ReadOnlyComposable
    fun color(key: String?): Color = when (key) {
        null -> Tokens.StripDone
        "ink" -> Tokens.Ink
        else -> byKey[key] ?: Tokens.StripDone
    }
}
