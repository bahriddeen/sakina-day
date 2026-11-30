package uz.sakina.ui

import kotlin.math.roundToInt
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.AnimatedVisibility
import androidx.activity.compose.BackHandler
import uz.sakina.ui.icons.Cupertino
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import java.time.LocalDate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import uz.sakina.R
import uz.sakina.prayer.Prayer
import uz.sakina.ui.books.BooksScreen
import uz.sakina.ui.entry.EntryScreen
import uz.sakina.ui.habits.HabitDetailScreen
import uz.sakina.ui.habits.HabitsScreen
import uz.sakina.ui.nav.HabitDetailRoute
import uz.sakina.ui.nav.BooksRoute
import uz.sakina.ui.nav.EntryRoute
import uz.sakina.ui.nav.HabitsRoute
import uz.sakina.ui.nav.NaflRemindersRoute
import uz.sakina.ui.nav.PrayerRemindersRoute
import uz.sakina.ui.nav.MoreRoute
import uz.sakina.ui.nav.SettingsRoute
import uz.sakina.more.MiniAppsEntryPoint
import uz.sakina.more.MoreScreen
import uz.sakina.ui.nav.StatsRoute
import uz.sakina.ui.nav.TodayRoute
import uz.sakina.ui.quickadd.QuickAddContent
import uz.sakina.ui.quickadd.QuickAddViewModel
import uz.sakina.ui.settings.NaflRemindersScreen
import uz.sakina.ui.settings.PrayerRemindersScreen
import uz.sakina.ui.settings.SettingsScreen
import uz.sakina.ui.stats.StatsScreen
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.today.TodayScreen

private data class Tab(val route: Any, val label: Int, val icon: ImageVector)

private val TABS = listOf(
    Tab(TodayRoute, R.string.nav_today, Cupertino.Calendar),
    Tab(HabitsRoute, R.string.nav_habits, Cupertino.Flame),
    Tab(StatsRoute, R.string.nav_stats, Cupertino.ChartBar),
    Tab(BooksRoute, R.string.nav_books, Cupertino.Book),
    // Settings now lives inside More, the hub for mini-apps.
    Tab(MoreRoute, R.string.nav_more, Cupertino.SquareGrid2x2),
)

/** [date] is set only when the user is viewing a day other than today. */
/** Upcoming hands Today the day to show under this key. */
private const val OPEN_DAY = "openDay"

private data class QuickAddRequest(val prayer: Prayer?, val date: LocalDate?)

private const val SLIDE_MS = 320
private const val TAB_FADE_MS = 160

private fun <T> slideSpec() = tween<T>(SLIDE_MS, easing = FastOutSlowInEasing)

/** Both ends of the transition are bottom-bar tabs. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabSwitch(): Boolean =
    TABS.any { initialState.destination.hasRoute(it.route::class) } && TABS.any { targetState.destination.hasRoute(it.route::class) }

/** [openRequest]: a mini-app id to open (from a notification); [onOpened] marks it handled. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MindfulAppRoot(openRequest: String? = null, onOpened: () -> Unit = {}) {
    val nav = rememberNavController()
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val miniApps = remember {
        dagger.hilt.android.EntryPointAccessors.fromApplication(appContext, MiniAppsEntryPoint::class.java).miniApps().sortedBy { it.order }
    }
    val weekStartFlow = remember {
        dagger.hilt.android.EntryPointAccessors.fromApplication(appContext, MiniAppsEntryPoint::class.java).settings()
            .settings.map { it.weekStart.day }
    }
    val weekStart by weekStartFlow.collectAsStateWithLifecycle(java.time.DayOfWeek.MONDAY)
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    val onTab = TABS.any { t -> destination?.hasRoute(t.route::class) == true }
    var quickAdd by remember { mutableStateOf<QuickAddRequest?>(null) }

    fun goTab(route: Any) = nav.navigate(route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    LaunchedEffect(openRequest) {
        // "<mini-app id>" opens the mini-app; "<id>/<path>" opens one of its screens on top of it.
        val request = openRequest ?: return@LaunchedEffect
        // From the home-screen widgets: Today, or Quick Add after a prayer ("quickadd/ISHA").
        if (request == uz.sakina.widget.TODAY_PATH || request.substringBefore('/') == uz.sakina.widget.QUICK_ADD_PATH) {
            // Today itself, not the tab's last screen: switching tabs would restore whatever was open above Today
            // (Settings › Widgets, say), and the widget asked for Today.
            nav.navigate(TodayRoute) {
                popUpTo(nav.graph.findStartDestination().id)
                launchSingleTop = true
            }
            if (request != uz.sakina.widget.TODAY_PATH) {
                quickAdd = QuickAddRequest(Prayer.entries.firstOrNull { it.name == request.substringAfter('/', "") }, null)
            }
            onOpened()
            return@LaunchedEffect
        }
        val app = miniApps.firstOrNull { request == it.id || request.startsWith(it.id + "/") } ?: return@LaunchedEffect
        goTab(MoreRoute)
        nav.navigate(app.route) { launchSingleTop = true }
        request.substringAfter('/', "").takeIf { it.isNotEmpty() }?.let(app::deepLink)?.let { nav.navigate(it) }
        onOpened()
    }

    androidx.compose.runtime.CompositionLocalProvider(uz.sakina.ui.LocalWeekStart provides weekStart) {
        Scaffold(
            containerColor = Tokens.Page,
            contentWindowInsets = WindowInsets(0),
            bottomBar = { if (onTab) BottomBar(TABS.indexOfFirst { destination?.hasRoute(it.route::class) == true }) { goTab(TABS[it].route) } },
        ) { padding ->
            NavHost(
                nav, startDestination = TodayRoute, modifier = Modifier.padding(padding).fillMaxSize(),
                // Pushed screens slide in from the right over the one behind, which drifts left; back reverses it
                // (and follows the back gesture as it's dragged). Switching tabs just cross-fades.
                enterTransition = { if (isTabSwitch()) fadeIn(tween(TAB_FADE_MS)) else slideInHorizontally(slideSpec()) { it } },
                exitTransition = { if (isTabSwitch()) fadeOut(tween(TAB_FADE_MS)) else slideOutHorizontally(slideSpec()) { -it / 4 } + fadeOut(tween(SLIDE_MS), targetAlpha = 0.6f) },
                popEnterTransition = { if (isTabSwitch()) fadeIn(tween(TAB_FADE_MS)) else slideInHorizontally(slideSpec()) { -it / 4 } + fadeIn(tween(SLIDE_MS), initialAlpha = 0.6f) },
                popExitTransition = { if (isTabSwitch()) fadeOut(tween(TAB_FADE_MS)) else slideOutHorizontally(slideSpec()) { it } },
                // The back gesture (and, on newer Android, the Back button) runs these instead of the pop ones;
                // without them it falls back to the library's shrink-and-fade.
                predictivePopEnterTransition = { _ -> if (isTabSwitch()) fadeIn(tween(TAB_FADE_MS)) else slideInHorizontally(slideSpec()) { -it / 4 } + fadeIn(tween(SLIDE_MS), initialAlpha = 0.6f) },
                predictivePopExitTransition = { _ -> if (isTabSwitch()) fadeOut(tween(TAB_FADE_MS)) else slideOutHorizontally(slideSpec()) { it } },
            ) {
                composable<TodayRoute> { back ->
                    // A day picked in Upcoming comes back as "openDay" and is shown here.
                    val openDay by back.savedStateHandle.getStateFlow<String?>(OPEN_DAY, null).collectAsStateWithLifecycle()
                    TodayScreen(
                        onAdd = { prayer, date -> quickAdd = QuickAddRequest(prayer, date) },
                        onOpenTask = { nav.navigate(EntryRoute(activityId = it.activity.id, date = it.date.toString())) },
                        onOpenSettings = { nav.navigate(SettingsRoute) { launchSingleTop = true } },
                        onOpenUpcoming = { nav.navigate(uz.sakina.ui.upcoming.UpcomingRoute) { launchSingleTop = true } },
                        openDay = openDay?.let(LocalDate::parse),
                        onDayShown = { back.savedStateHandle[OPEN_DAY] = null },
                        // Pushed over Today, so Back comes straight back here.
                        onOpenQazo = { miniApps.firstOrNull { it.id == uz.sakina.qazo.notify.QazoReminders.QAZO_ID }?.let { nav.navigate(it.route) } },
                        onOpenNotes = { miniApps.firstOrNull { it.id == uz.sakina.notes.NotesMiniApp.NOTES_ID }?.let { nav.navigate(it.route) } },
                    )
                }
                composable<uz.sakina.ui.upcoming.UpcomingRoute> {
                    uz.sakina.ui.upcoming.UpcomingScreen(
                        onBack = { nav.popBackStack() },
                        onOpenTask = { nav.navigate(EntryRoute(activityId = it.activity.id, date = it.date.toString())) },
                        onOpenDay = { day ->
                            nav.previousBackStackEntry?.savedStateHandle?.set(OPEN_DAY, day.toString())
                            nav.popBackStack()
                        },
                        onAdd = { day -> quickAdd = QuickAddRequest(null, day) },
                    )
                }
                composable<HabitsRoute> {
                    HabitsScreen(
                        onOpenToday = { goTab(TodayRoute) },
                        onOpenHabit = { nav.navigate(HabitDetailRoute(it)) },
                        onReorder = { nav.navigate(uz.sakina.ui.habits.HabitsReorderRoute) },
                        onNewHabit = { nav.navigate(EntryRoute(habit = true)) },
                    )
                }
                composable<uz.sakina.ui.habits.HabitsReorderRoute> { uz.sakina.ui.habits.HabitsReorderScreen(onBack = { nav.popBackStack() }) }
                composable<HabitDetailRoute> { back ->
                    HabitDetailScreen(
                        back.toRoute<HabitDetailRoute>().activityId,
                        onBack = { nav.popBackStack() },
                        onEdit = { nav.navigate(EntryRoute(activityId = it)) },
                    )
                }
                composable<StatsRoute> { StatsScreen() }
                composable<BooksRoute> { BooksScreen(onOpenBook = { nav.navigate(uz.sakina.ui.books.BookDetailRoute(it)) }) }
                composable<uz.sakina.ui.books.BookDetailRoute> { back ->
                    uz.sakina.ui.books.BookDetailScreen(
                        back.toRoute<uz.sakina.ui.books.BookDetailRoute>().bookId,
                        onBack = { nav.popBackStack() },
                        onEdit = { nav.navigate(uz.sakina.ui.books.BookEditorRoute(it)) },
                    )
                }
                composable<uz.sakina.ui.books.BookEditorRoute> { back ->
                    uz.sakina.ui.books.BookEditorScreen(
                        back.toRoute<uz.sakina.ui.books.BookEditorRoute>().bookId,
                        onClose = { nav.popBackStack() },
                        // Back past the book's page too: it's gone.
                        onDeleted = { nav.popBackStack<uz.sakina.ui.books.BookDetailRoute>(inclusive = true) },
                    )
                }
                composable<MoreRoute> {
                    MoreScreen(onOpen = { nav.navigate(it.route) { launchSingleTop = true } }, onOpenSettings = { nav.navigate(SettingsRoute) { launchSingleTop = true } })
                }
                composable<SettingsRoute> {
                    SettingsScreen(
                        onOpenReminders = { nav.navigate(PrayerRemindersRoute) },
                        onOpenNafl = { nav.navigate(NaflRemindersRoute) },
                        onOpenTheme = { nav.navigate(uz.sakina.ui.settings.ThemeRoute) { launchSingleTop = true } },
                        onOpenAppIcon = { nav.navigate(uz.sakina.ui.settings.AppIconRoute) { launchSingleTop = true } },
                        onOpenWidgets = { nav.navigate(uz.sakina.ui.settings.WidgetsRoute) { launchSingleTop = true } },
                        onOpenBackground = { nav.navigate(uz.sakina.alarm.ui.AlarmHealthRoute) { launchSingleTop = true } },
                        onBack = { nav.popBackStack() },
                    )
                }
                composable<uz.sakina.ui.settings.ThemeRoute> { uz.sakina.ui.settings.ThemeScreen(onBack = { nav.popBackStack() }) }
                composable<uz.sakina.ui.settings.AppIconRoute> { uz.sakina.ui.settings.AppIconScreen(onBack = { nav.popBackStack() }) }
                composable<uz.sakina.ui.settings.WidgetsRoute> { uz.sakina.ui.settings.WidgetsScreen(onBack = { nav.popBackStack() }) }
                // Each mini-app adds its own screens; nothing here changes when one is added.
                miniApps.forEach { app -> with(app) { screens(nav) } }
                composable<PrayerRemindersRoute> { PrayerRemindersScreen(onBack = { nav.popBackStack() }) }
                composable<NaflRemindersRoute> { NaflRemindersScreen(onBack = { nav.popBackStack() }) }
                composable<EntryRoute> { back ->
                    val r = back.toRoute<EntryRoute>()
                    EntryScreen(
                        r.activityId, r.date, r.prefillText,
                        onClose = { nav.popBackStack() },
                        asHabit = r.habit,
                        // A habit deleted from its own page has no page to go back to.
                        onDeleted = {
                            nav.popBackStack()
                            if (nav.currentDestination?.hasRoute<HabitDetailRoute>() == true) nav.popBackStack()
                        },
                    )
                }
            }
        }

        quickAdd?.let { req ->
            val vm: QuickAddViewModel = hiltViewModel()
            val state by vm.state.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()
            val haptics = LocalHapticFeedback.current
            LaunchedEffect(req) { vm.open(req.prayer, req.date) }
            // Drawn in the app's own window (not a dialog), so the panel rides up with the keyboard frame by frame.
            val shown = remember(req) { MutableTransitionState(false).apply { targetState = true } }
            LaunchedEffect(shown.isIdle, shown.currentState) { if (shown.isIdle && !shown.currentState) quickAdd = null }
            BackHandler { shown.targetState = false }
            Box(Modifier.fillMaxSize()) {
                AnimatedVisibility(shown, enter = fadeIn(tween(220)), exit = fadeOut(tween(180))) {
                    Box(
                        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f))
                            .pointerInput(Unit) { detectTapGestures { shown.targetState = false } },
                    )
                }
                AnimatedVisibility(
                    shown, Modifier.align(Alignment.BottomCenter),
                    enter = slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it },
                    exit = slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { it },
                ) {
                    // Drag it down by the grab bar (or anywhere on it) to close; a short pull springs back.
                    val dragScope = rememberCoroutineScope()
                    val drag = remember(req) { androidx.compose.animation.core.Animatable(0f) }
                    val closeDistance = with(androidx.compose.ui.platform.LocalDensity.current) { 96.dp.toPx() }
                    Column(
                        Modifier.fillMaxWidth()
                            .offset { androidx.compose.ui.unit.IntOffset(0, drag.value.roundToInt()) }
                            .draggable(
                                orientation = Orientation.Vertical,
                                state = rememberDraggableState { delta -> dragScope.launch { drag.snapTo((drag.value + delta).coerceAtLeast(0f)) } },
                                onDragStopped = { velocity ->
                                    if (drag.value > closeDistance || velocity > 1800f) shown.targetState = false
                                    else dragScope.launch { drag.animateTo(0f) }
                                },
                            )
                            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(Tokens.Card)
                            .pointerInput(Unit) { detectTapGestures { } },
                    ) {
                        Box(
                            Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp, bottom = 14.dp)
                                .size(36.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(Tokens.Hairline),
                        )
                        QuickAddContent(
                            state = state,
                            onText = vm::onTextChange,
                            onToggleToken = vm::toggleToken,
                            onClearPreset = vm::clearPresetPrayer,
                            onLog = {
                                scope.launch {
                                    if (vm.log()) {
                                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                        shown.targetState = false
                                    }
                                }
                            },
                            onEditDetails = {
                                val text = state.text
                                quickAdd = null
                                nav.navigate(EntryRoute(date = req.date?.toString(), prefillText = text))
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun BottomBar(selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.background(Tokens.Card).navigationBarsPadding()) {
        HorizontalDivider(color = Tokens.Hairline)
        Row(Modifier.fillMaxWidth().selectableGroup().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceAround) {
            TABS.forEachIndexed { i, tab ->
                val color = if (i == selected) Tokens.NavSelected else Tokens.TextSecondary
                Column(
                    // TalkBack: "Habits, tab, selected, 2 of 5".
                    Modifier.weight(1f).selectable(selected = i == selected, role = Role.Tab) { onSelect(i) }.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(tab.icon, null, tint = color, modifier = Modifier.size(26.dp))
                    Text(stringResource(tab.label), color = color, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}
