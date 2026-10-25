package uz.sakina.ui.icons

import uz.sakina.planner.uzbekToDigraphs
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsBike
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.BreakfastDining
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CastForEducation
import androidx.compose.material.icons.outlined.Chair
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Cottage
import androidx.compose.material.icons.outlined.Countertops
import androidx.compose.material.icons.outlined.DinnerDining
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Diversity3
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.EggAlt
import androidx.compose.material.icons.outlined.Elderly
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.Forest
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Grass
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.material.icons.outlined.Hotel
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Iron
import androidx.compose.material.icons.outlined.Kayaking
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.LocalGroceryStore
import androidx.compose.material.icons.outlined.LunchDining
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.MoneyOff
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.NoMeals
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Paid
import androidx.compose.material.icons.outlined.Piano
import androidx.compose.material.icons.outlined.Podcasts
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Recycling
import androidx.compose.material.icons.outlined.Rowing
import androidx.compose.material.icons.outlined.Skateboarding
import androidx.compose.material.icons.outlined.SoupKitchen
import androidx.compose.material.icons.outlined.Sports
import androidx.compose.material.icons.outlined.SportsGymnastics
import androidx.compose.material.icons.outlined.SportsMartialArts
import androidx.compose.material.icons.outlined.SportsVolleyball
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VideogameAssetOff
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material.icons.outlined.Water
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Bathtub
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.CleanHands
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Hiking
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocalDrink
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.LocalLaundryService
import androidx.compose.material.icons.outlined.MobileOff
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Mosque
import androidx.compose.material.icons.outlined.NoDrinks
import androidx.compose.material.icons.outlined.NoFood
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Pool
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Shower
import androidx.compose.material.icons.outlined.SmokeFree
import androidx.compose.material.icons.outlined.SmokingRooms
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.SportsBasketball
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.SportsTennis
import androidx.compose.material.icons.outlined.Terrain
import androidx.compose.material.icons.outlined.TvOff
import androidx.compose.material.icons.outlined.Yard
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import uz.sakina.planner.Category
import uz.sakina.ui.theme.Tokens

/** One picker icon: a stable [key] ("material:run"), its group and English, Uzbek and Russian search words. */
data class IconEntry(val key: String, val icon: ImageVector, val group: IconGroup, val words: String)

enum class IconGroup { FAITH, HEALTH, SPORT, LEARNING, WORK, HOME, MONEY, PEOPLE, NATURE, QUIT }

/** Picker icons and emoji. Keys are stored, so never rename one; add new ones instead. */
object IconCatalog {
    private fun m(name: String, icon: ImageVector, group: IconGroup, words: String) = IconEntry("material:$name", icon, group, "$name $words")

    val icons: List<IconEntry> = listOf(
        m("mosque", Icons.Outlined.Mosque, IconGroup.FAITH, "prayer namoz masjid salah намаз мечеть молитва"),
        m("quran", Cupertino.Book, IconGroup.FAITH, "quran read book qur'on kitob коран чтение книга"),
        m("stories", Cupertino.Bookmark, IconGroup.FAITH, "read book hadith kitob книга хадис чтение"),
        m("dawn", Cupertino.Sunrise, IconGroup.FAITH, "fajr dawn morning bomdod tong фаджр рассвет утро"),
        m("sun", Cupertino.SunMax, IconGroup.FAITH, "morning day sun quyosh утро день солнце"),
        m("night", Cupertino.MoonStars, IconGroup.FAITH, "tahajjud night isha tun тахаджуд ночь иша"),
        m("charity", Cupertino.HandRaised, IconGroup.FAITH, "sadaqah charity give xayr садака милостыня"),
        m("dhikr", Icons.Outlined.SelfImprovement, IconGroup.FAITH, "dhikr meditate calm zikr зикр медитация спокойствие"),
        m("run", Icons.AutoMirrored.Outlined.DirectionsRun, IconGroup.SPORT, "run jog yugurish бег пробежка"),
        m("walk", Icons.AutoMirrored.Outlined.DirectionsWalk, IconGroup.SPORT, "walk steps yurish прогулка шаги ходьба"),
        m("bike", Icons.AutoMirrored.Outlined.DirectionsBike, IconGroup.SPORT, "bike cycle velosiped велосипед"),
        m("gym", Icons.Outlined.FitnessCenter, IconGroup.SPORT, "gym workout weights sport спортзал тренировка спорт"),
        m("swim", Icons.Outlined.Pool, IconGroup.SPORT, "swim pool suzish плавание бассейн"),
        m("hike", Icons.Outlined.Hiking, IconGroup.SPORT, "hike mountain tog поход горы"),
        m("football", Icons.Outlined.SportsSoccer, IconGroup.SPORT, "football soccer futbol футбол"),
        m("basketball", Icons.Outlined.SportsBasketball, IconGroup.SPORT, "basketball баскетбол"),
        m("tennis", Icons.Outlined.SportsTennis, IconGroup.SPORT, "tennis теннис"),
        m("sleep", Cupertino.MoonZzz, IconGroup.HEALTH, "sleep bed uyqu сон кровать"),
        m("water", Cupertino.Drop, IconGroup.HEALTH, "water drink hydrate suv вода пить"),
        m("drink", Icons.Outlined.LocalDrink, IconGroup.HEALTH, "glass drink ichish стакан пить"),
        m("meal", Icons.Outlined.Restaurant, IconGroup.HEALTH, "eat meal food ovqat еда обед ужин"),
        m("tea", Icons.Outlined.LocalCafe, IconGroup.HEALTH, "tea coffee choy чай кофе"),
        m("medicine", Cupertino.Capsule, IconGroup.HEALTH, "pill medicine dori таблетки лекарство"),
        m("heart", Icons.Outlined.MonitorHeart, IconGroup.HEALTH, "heart health yurak сердце здоровье"),
        m("love", Cupertino.Heart, IconGroup.HEALTH, "love heart sevgi любовь сердце"),
        m("mind", Icons.Outlined.Psychology, IconGroup.HEALTH, "mind think brain aql ум мысли мозг"),
        m("health", Cupertino.Staroflife, IconGroup.HEALTH, "health safety sogliq здоровье"),
        m("spa", Icons.Outlined.Spa, IconGroup.HEALTH, "relax spa dam отдых расслабление"),
        m("shower", Icons.Outlined.Shower, IconGroup.HEALTH, "shower wash dush душ мыться"),
        m("bath", Icons.Outlined.Bathtub, IconGroup.HEALTH, "bath ghusl vanna ванна гусль"),
        m("wudu", Icons.Outlined.CleanHands, IconGroup.HEALTH, "wash hands wudu tahorat омовение руки"),
        m("school", Icons.Outlined.School, IconGroup.LEARNING, "study school learn oqish учёба учеба школа"),
        m("books", Cupertino.Book, IconGroup.LEARNING, "books library kitoblar книги библиотека"),
        m("language", Cupertino.Textformat, IconGroup.LEARNING, "language english arabic til язык английский арабский"),
        m("globe", Cupertino.Globe, IconGroup.LEARNING, "world web dunyo мир интернет"),
        m("idea", Cupertino.Lightbulb, IconGroup.LEARNING, "idea think goya идея мысль"),
        m("science", Cupertino.LabFlask, IconGroup.LEARNING, "science lab ilm наука"),
        m("math", Cupertino.Function, IconGroup.LEARNING, "math calculate matematika математика"),
        m("write", Cupertino.SquarePencil, IconGroup.LEARNING, "write journal yozish писать дневник"),
        m("draw", Cupertino.Scribble, IconGroup.LEARNING, "draw sketch chizish рисовать набросок"),
        m("paint", Cupertino.Paintbrush, IconGroup.LEARNING, "paint art rasm рисование искусство"),
        m("palette", Icons.Outlined.Palette, IconGroup.LEARNING, "art design искусство дизайн"),
        m("music", Cupertino.MusicNote, IconGroup.LEARNING, "music nasheed musiqa музыка нашид"),
        m("listen", Cupertino.Headphones, IconGroup.LEARNING, "listen podcast eshitish слушать подкаст"),
        m("speak", Cupertino.Mic, IconGroup.LEARNING, "speak voice gapirish говорить голос"),
        m("photo", Cupertino.Camera, IconGroup.LEARNING, "photo camera rasm фото камера"),
        m("code", Cupertino.ChevronLeftSlashChevronRight, IconGroup.WORK, "code program dastur код программирование"),
        m("laptop", Cupertino.DeviceLaptop, IconGroup.WORK, "computer laptop kompyuter компьютер ноутбук"),
        m("work", Cupertino.Briefcase, IconGroup.WORK, "work job ish работа"),
        m("timer", Cupertino.Timer, IconGroup.WORK, "timer focus taymer таймер фокус"),
        m("alarm", Cupertino.Alarm, IconGroup.WORK, "alarm wake budilnik будильник подъём подъем"),
        m("schedule", Cupertino.Clock, IconGroup.WORK, "time clock vaqt время часы"),
        m("event", Cupertino.Calendar, IconGroup.WORK, "calendar event kalendar календарь событие"),
        m("home", Cupertino.House, IconGroup.HOME, "home house uy дом"),
        m("clean", Icons.Outlined.CleaningServices, IconGroup.HOME, "clean tidy tozalash уборка"),
        m("laundry", Icons.Outlined.LocalLaundryService, IconGroup.HOME, "laundry wash kir стирка"),
        m("kitchen", Icons.Outlined.Kitchen, IconGroup.HOME, "cook kitchen oshxona готовить кухня"),
        m("garden", Icons.Outlined.Yard, IconGroup.HOME, "garden plants bog сад растения"),
        m("bed", Cupertino.BedDouble, IconGroup.HOME, "bed make karavot заправить кровать"),
        m("pets", Cupertino.Paw, IconGroup.HOME, "pet cat dog питомец кошка собака"),
        m("kids", Icons.Outlined.ChildCare, IconGroup.PEOPLE, "kids child bola дети ребёнок ребенок"),
        m("family", Icons.Outlined.FamilyRestroom, IconGroup.PEOPLE, "family parents oila семья родители"),
        m("friends", Cupertino.Person2, IconGroup.PEOPLE, "friends group dostlar друзья"),
        m("people", Cupertino.Person3, IconGroup.PEOPLE, "people odamlar люди"),
        m("call", Cupertino.Phone, IconGroup.PEOPLE, "call phone parents qongiroq звонок позвонить родителям"),
        m("chat", Cupertino.ChatBubble, IconGroup.PEOPLE, "message chat xabar сообщение чат"),
        m("email", Cupertino.Envelope, IconGroup.PEOPLE, "email mail pochta почта письмо"),
        m("kindness", Icons.Outlined.Handshake, IconGroup.PEOPLE, "kindness help yordam доброта помощь"),
        m("gift", Cupertino.Gift, IconGroup.PEOPLE, "gift sovga подарок"),
        m("celebrate", Cupertino.Sparkles, IconGroup.PEOPLE, "celebrate party bayram праздник"),
        m("save", Cupertino.MoneyDollarCircle, IconGroup.MONEY, "save money jamgarma копить деньги сбережения"),
        m("wallet", Icons.Outlined.AccountBalanceWallet, IconGroup.MONEY, "wallet budget hamyon кошелёк кошелек бюджет"),
        m("pay", Cupertino.MoneyDollar, IconGroup.MONEY, "pay bills tolov оплата счета"),
        m("card", Cupertino.Creditcard, IconGroup.MONEY, "card karta карта"),
        m("shop", Cupertino.Cart, IconGroup.MONEY, "shopping xarid покупки"),
        m("receipt", Cupertino.DocText, IconGroup.MONEY, "receipt expenses chek чек расходы"),
        m("invest", Cupertino.ChartBar, IconGroup.MONEY, "invest growth sarmoya инвестиции рост"),
        m("park", Cupertino.Tree, IconGroup.NATURE, "park tree daraxt парк дерево"),
        m("eco", Icons.Outlined.Eco, IconGroup.NATURE, "nature leaf tabiat природа лист"),
        m("flower", Icons.Outlined.LocalFlorist, IconGroup.NATURE, "flower gul цветок"),
        m("mountain", Icons.Outlined.Terrain, IconGroup.NATURE, "mountain tog гора"),
        m("beach", Cupertino.Umbrella, IconGroup.NATURE, "beach holiday dam olish пляж отдых"),
        m("no-smoking", Icons.Outlined.SmokeFree, IconGroup.QUIT, "smoke quit cigarette chekish бросить курить сигареты"),
        m("smoking", Icons.Outlined.SmokingRooms, IconGroup.QUIT, "smoke cigarette sigaret курение сигарета"),
        m("no-phone", Icons.Outlined.MobileOff, IconGroup.QUIT, "phone social media telefon телефон соцсети"),
        m("no-tv", Icons.Outlined.TvOff, IconGroup.QUIT, "tv series serial телевизор сериалы"),
        m("no-sugar", Icons.Outlined.NoFood, IconGroup.QUIT, "sugar junk food shirinlik сахар сладкое фастфуд"),
        m("no-drinks", Icons.Outlined.NoDrinks, IconGroup.QUIT, "soda drinks ichimlik газировка напитки"),
        m("block", Cupertino.Nosign, IconGroup.QUIT, "stop quit block toxtatish стоп бросить"),
        // More picks for faith, health, learning, home and family (added 25 Oct 2026).
        m("quran-open", Icons.Outlined.AutoStories, IconGroup.FAITH, "quran mushaf read open book qur'on mushaf o'qish коран мусхаф чтение"),
        m("dua", Icons.Outlined.VolunteerActivism, IconGroup.FAITH, "dua hands pray give duo qo'l дуа руки"),
        m("fasting", Icons.Outlined.NoMeals, IconGroup.FAITH, "fast fasting sawm ramadan ro'za ramazon пост ураза рамадан"),
        m("crescent", Icons.Outlined.NightsStay, IconGroup.FAITH, "crescent moon night hilol oy tun полумесяц луна ночь"),
        m("sunset", Icons.Outlined.WbTwilight, IconGroup.FAITH, "maghrib sunset evening shom kechqurun магриб закат вечер"),
        m("lesson", Icons.Outlined.CastForEducation, IconGroup.FAITH, "lesson lecture halaqa dars ma'ruza урок лекция"),
        m("hajj", Icons.Outlined.FlightTakeoff, IconGroup.FAITH, "hajj umrah travel haj umra sayohat хадж умра поездка"),
        m("star", Icons.Outlined.StarOutline, IconGroup.FAITH, "star goal yulduz maqsad звезда цель"),
        m("egg", Icons.Outlined.EggAlt, IconGroup.HEALTH, "breakfast egg nonushta tuxum завтрак яйцо"),
        m("breakfast", Icons.Outlined.BreakfastDining, IconGroup.HEALTH, "breakfast bread nonushta non завтрак хлеб"),
        m("lunch", Icons.Outlined.LunchDining, IconGroup.HEALTH, "lunch tushlik обед"),
        m("dinner", Icons.Outlined.DinnerDining, IconGroup.HEALTH, "dinner kechki ovqat ужин"),
        m("weight", Icons.Outlined.MonitorWeight, IconGroup.HEALTH, "weight scale vazn tarozi вес весы"),
        m("vitamins", Icons.Outlined.Medication, IconGroup.HEALTH, "vitamins medicine pills vitamin dori витамины лекарства"),
        m("doctor", Icons.Outlined.MedicalServices, IconGroup.HEALTH, "doctor checkup shifokor tekshiruv врач осмотр"),
        m("breathe", Icons.Outlined.Air, IconGroup.HEALTH, "breathe breathing air nafas havo дыхание воздух"),
        m("skincare", Icons.Outlined.Face, IconGroup.HEALTH, "skincare face yuz parvarish уход лицо"),
        m("rest", Icons.Outlined.Hotel, IconGroup.HEALTH, "rest nap dam uyqu отдых дневной сон"),
        m("stretch", Icons.Outlined.SportsGymnastics, IconGroup.SPORT, "stretch yoga cho'zilish yoga растяжка йога"),
        m("martial", Icons.Outlined.SportsMartialArts, IconGroup.SPORT, "martial arts karate kurash единоборства карате"),
        m("volleyball", Icons.Outlined.SportsVolleyball, IconGroup.SPORT, "volleyball voleybol волейбол"),
        m("rowing", Icons.Outlined.Rowing, IconGroup.SPORT, "rowing eshkak гребля"),
        m("skate", Icons.Outlined.Skateboarding, IconGroup.SPORT, "skate skeyt скейт"),
        m("sports", Icons.Outlined.Sports, IconGroup.SPORT, "sport whistle sport hushtak спорт свисток"),
        m("ride", Icons.Outlined.Kayaking, IconGroup.SPORT, "kayak boat qayiq байдарка лодка"),
        m("translate", Icons.Outlined.Translate, IconGroup.LEARNING, "translate language tarjima til перевод язык"),
        m("quiz", Icons.Outlined.Quiz, IconGroup.LEARNING, "quiz test revise savol takrorlash тест повторение"),
        m("history", Icons.Outlined.HistoryEdu, IconGroup.LEARNING, "history notes tarix tarixiy история"),
        m("library", Icons.Outlined.LibraryBooks, IconGroup.LEARNING, "library study kutubxona o'qish библиотека учёба учеба"),
        m("news", Icons.Outlined.Newspaper, IconGroup.LEARNING, "news article yangiliklar maqola новости статья"),
        m("podcast", Icons.Outlined.Podcasts, IconGroup.LEARNING, "podcast listen podkast eshitish подкаст слушать"),
        m("piano", Icons.Outlined.Piano, IconGroup.LEARNING, "piano music pianino musiqa пианино музыка"),
        m("calligraphy", Icons.Outlined.Draw, IconGroup.LEARNING, "calligraphy draw xattotlik chizish каллиграфия рисовать"),
        m("tasks", Icons.Outlined.TaskAlt, IconGroup.WORK, "task done vazifa bajarildi задача готово"),
        m("checklist", Icons.Outlined.Checklist, IconGroup.WORK, "checklist list ro'yxat чек-лист список"),
        m("plan", Icons.Outlined.EventNote, IconGroup.WORK, "plan week reja hafta план неделя"),
        m("hourglass", Icons.Outlined.HourglassEmpty, IconGroup.WORK, "hourglass time qum soat vaqt песочные часы время"),
        m("inbox", Icons.Outlined.Inbox, IconGroup.WORK, "inbox email pochta входящие почта"),
        m("commute", Icons.Outlined.DirectionsCar, IconGroup.WORK, "car drive commute mashina haydash машина поездка"),
        m("bus", Icons.Outlined.DirectionsBus, IconGroup.WORK, "bus transport avtobus автобус транспорт"),
        m("cook", Icons.Outlined.SoupKitchen, IconGroup.HOME, "cook soup ovqat pishirish sho'rva готовить суп"),
        m("dishes", Icons.Outlined.Countertops, IconGroup.HOME, "dishes kitchen idish oshxona посуда кухня"),
        m("iron", Icons.Outlined.Iron, IconGroup.HOME, "iron clothes dazmol kiyim глажка одежда"),
        m("repair", Icons.Outlined.Handyman, IconGroup.HOME, "repair fix ta'mir tuzatish ремонт починить"),
        m("plants", Icons.Outlined.Grass, IconGroup.HOME, "plants water garden o'simlik suv bog' растения полить сад"),
        m("recycle", Icons.Outlined.Recycling, IconGroup.HOME, "recycle trash qayta ishlash chiqindi переработка мусор"),
        m("chair", Icons.Outlined.Chair, IconGroup.HOME, "tidy room xona tartib комната порядок"),
        m("elders", Icons.Outlined.Elderly, IconGroup.PEOPLE, "elders grandparents keksalar buvi bobo пожилые бабушка дедушка"),
        m("visit", Icons.Outlined.Diversity3, IconGroup.PEOPLE, "visit relatives silai rahm qarindosh навестить родственники"),
        m("birthday", Icons.Outlined.Cake, IconGroup.PEOPLE, "birthday cake tug'ilgan kun tort день рождения торт"),
        m("talk", Icons.Outlined.Forum, IconGroup.PEOPLE, "talk conversation suhbat gaplashish разговор беседа"),
        m("care", Icons.Outlined.Favorite, IconGroup.PEOPLE, "care love g'amxo'rlik mehr забота любовь"),
        m("neighbour", Icons.Outlined.Cottage, IconGroup.PEOPLE, "neighbour house qo'shni uy сосед дом"),
        m("zakat", Icons.Outlined.Paid, IconGroup.MONEY, "zakat pay give zakot to'lov закят оплата"),
        m("bank", Icons.Outlined.AccountBalance, IconGroup.MONEY, "bank account bank hisob банк счёт счет"),
        m("budget", Icons.Outlined.Calculate, IconGroup.MONEY, "budget calculate byudjet hisoblash бюджет посчитать"),
        m("groceries", Icons.Outlined.LocalGroceryStore, IconGroup.MONEY, "groceries shopping oziq-ovqat xarid продукты покупки"),
        m("no-spend", Icons.Outlined.MoneyOff, IconGroup.MONEY, "no spend save tejash sarflamaslik без трат экономия"),
        m("forest", Icons.Outlined.Forest, IconGroup.NATURE, "forest trees o'rmon daraxtlar лес деревья"),
        m("sunny", Icons.Outlined.WbSunny, IconGroup.NATURE, "sun outside quyosh tashqari солнце улица"),
        m("water-nature", Icons.Outlined.Water, IconGroup.NATURE, "river lake sea daryo ko'l dengiz река озеро море"),
        m("landscape", Icons.Outlined.Landscape, IconGroup.NATURE, "landscape view manzara пейзаж вид"),
        m("no-games", Icons.Outlined.VideogameAssetOff, IconGroup.QUIT, "games gaming o'yin игры"),
        m("no-notifications", Icons.Outlined.NotificationsOff, IconGroup.QUIT, "notifications bildirishnoma уведомления"),
        m("quiet", Icons.Outlined.DoNotDisturbOn, IconGroup.QUIT, "gossip quiet anger g'iybat jim jahl сплетни тишина гнев"),
        m("no-late", Icons.Outlined.Bedtime, IconGroup.QUIT, "late night stay up kech yotish kechasi поздно ложиться ночь"),
    )

    /** Emoji with search words. */
    val emoji: List<Pair<String, String>> = listOf(
        "🕌" to "mosque masjid мечеть", "📿" to "dhikr beads tasbeh зикр тасбих", "📖" to "quran book kitob коран книга",
        "🤲" to "dua дуа", "🌙" to "night moon oy ночь луна", "☀️" to "sun morning солнце утро",
        "🌅" to "fajr dawn фаджр рассвет", "⭐" to "star звезда", "🕋" to "kaaba hajj кааба хадж",
        "💧" to "water wudu suv вода омовение", "🏃" to "run бег", "🚶" to "walk прогулка", "🚴" to "bike велосипед",
        "🏋️" to "gym weights спортзал", "🧘" to "meditate yoga медитация йога", "🏊" to "swim плавание",
        "⚽" to "football футбол", "🏀" to "basketball баскетбол", "🎾" to "tennis теннис", "🥾" to "hike поход",
        "🤸" to "stretch растяжка", "😴" to "sleep сон", "🛏️" to "bed кровать", "🥗" to "salad healthy салат здоровое",
        "🍎" to "apple fruit яблоко фрукты", "🥛" to "milk молоко", "🍵" to "tea чай", "☕" to "coffee кофе",
        "💊" to "pill medicine таблетки лекарство", "🦷" to "teeth brush зубы чистить", "🚿" to "shower душ",
        "❤️" to "heart love сердце любовь", "📚" to "books study книги учёба учеба",
        "✍️" to "write journal писать дневник", "🧠" to "brain learn мозг учиться", "💻" to "laptop code ноутбук код",
        "🗣️" to "language speak язык говорить", "🎧" to "listen podcast слушать подкаст", "🎨" to "art paint рисование",
        "🎵" to "music музыка", "📷" to "photo фото", "🔬" to "science наука", "💼" to "work работа",
        "⏰" to "alarm wake будильник", "📅" to "calendar календарь", "✅" to "done check готово",
        "🎯" to "goal target цель", "🏠" to "home дом", "🧹" to "clean уборка", "🧺" to "laundry стирка",
        "🍳" to "cook готовить", "🌱" to "plant grow растение рост", "🐈" to "cat pet кошка питомец",
        "👨‍👩‍👧" to "family семья", "👶" to "baby kids малыш дети", "📞" to "call parents звонок родителям",
        "💬" to "chat чат", "🤝" to "help kindness помощь доброта", "🎁" to "gift подарок",
        "💰" to "money save деньги копить", "💳" to "card карта", "🛒" to "shopping покупки", "📈" to "invest инвестиции",
        "🧾" to "bills счета", "🌳" to "tree nature дерево природа", "🌸" to "flower цветок", "⛰️" to "mountain гора",
        "🌊" to "sea море", "🚭" to "no smoking бросить курить", "📵" to "no phone без телефона",
        "🍬" to "sugar candy сахар конфеты", "🍔" to "junk food фастфуд", "🥤" to "soda газировка", "📺" to "tv телевизор",
        "🎮" to "games игры", "🛑" to "stop quit стоп бросить",
    )

    private val byKey = icons.associateBy { it.key }

    fun icon(key: String?): ImageVector? = key?.let { byKey[it]?.icon }

    /**
     * Habits and books offer icons only. One that picked an emoji before keeps its stored key, and shows the icon
     * closest to it ("emoji:🏃" draws "material:run"); one with no counterpart shows its area's icon.
     */
    private val fromEmoji = mapOf(
        "🕌" to "mosque", "📿" to "dhikr", "📖" to "quran", "🤲" to "charity", "🌙" to "night", "☀️" to "sun",
        "🌅" to "dawn", "⭐" to "celebrate", "🕋" to "mosque", "💧" to "water", "🏃" to "run", "🚶" to "walk",
        "🚴" to "bike", "🏋️" to "gym", "🧘" to "dhikr", "🏊" to "swim", "⚽" to "football", "🏀" to "basketball",
        "🎾" to "tennis", "🥾" to "hike", "🤸" to "gym", "😴" to "sleep", "🛏️" to "bed", "🥗" to "meal",
        "🍎" to "meal", "🥛" to "drink", "🍵" to "tea", "☕" to "tea", "💊" to "medicine", "🦷" to "health",
        "🚿" to "shower", "❤️" to "love", "📚" to "books", "✍️" to "write", "🧠" to "mind", "💻" to "laptop",
        "🗣️" to "speak", "🎧" to "listen", "🎨" to "paint", "🎵" to "music", "📷" to "photo", "🔬" to "science",
        "💼" to "work", "⏰" to "alarm", "📅" to "event", "🏠" to "home", "🧹" to "clean", "🧺" to "laundry",
        "🍳" to "kitchen", "🌱" to "eco", "🐈" to "pets", "👨‍👩‍👧" to "family", "👶" to "kids", "📞" to "call",
        "💬" to "chat", "🤝" to "kindness", "🎁" to "gift", "💰" to "save", "💳" to "card", "🛒" to "shop",
        "📈" to "invest", "🧾" to "receipt", "🌳" to "park", "🌸" to "flower", "⛰️" to "mountain", "🌊" to "beach",
        "🚭" to "no-smoking", "📵" to "no-phone", "🍬" to "no-sugar", "🍔" to "no-sugar", "🥤" to "no-drinks",
        "📺" to "no-tv", "🎮" to "block", "🛑" to "block",
    )

    /** [key] as habits and books draw it: an emoji key becomes its icon's key (null when it has none). */
    fun iconKey(key: String?): String? = emojiOf(key)?.let { e -> fromEmoji[e]?.let { "material:$it" } } ?: key?.takeUnless { it.startsWith("emoji:") }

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

    // Uzbek search words are written sh/ch/o'/g'; a query in the 2026 alphabet (ş, ç, ö, ğ) matches them too.
    fun search(query: String): List<IconEntry> {
        val q = uzbekToDigraphs(query.trim())
        return if (q.isEmpty()) icons else icons.filter { uzbekToDigraphs(it.words).contains(q) }
    }

    fun searchEmoji(query: String): List<Pair<String, String>> {
        val q = uzbekToDigraphs(query.trim())
        return if (q.isEmpty()) emoji else emoji.filter { uzbekToDigraphs(it.second).contains(q) }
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

    /**
     * The twelve calm colours habits and books offer. The others stay for what already uses them (and for Notes,
     * which offers them all); their keys are stored, so they keep drawing as before.
     */
    val calm: List<String> = listOf("ink", "rose", "coral", "amber", "olive", "sage", "green", "teal", "sky", "indigo", "plum", "stone")

    /** The colours to offer, with [selected] first when it is one of the older ones, so the pick still shows. */
    fun offered(selected: String?): List<String> = if (selected == null || selected in calm || selected !in byKey) calm else listOf(selected) + calm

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
