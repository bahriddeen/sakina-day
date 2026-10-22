package uz.sakina.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.annotation.StringRes
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.flow.Flow
import uz.sakina.data.settings.AppSettings
import uz.sakina.data.settings.Appearance
import uz.sakina.ui.theme.MindfulColors
import uz.sakina.ui.theme.ThemeCatalog
import androidx.glance.action.Action
import androidx.glance.color.ColorProvider
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.updateAll
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import uz.sakina.MainActivity
import uz.sakina.R
import uz.sakina.data.PlannerRepository
import uz.sakina.data.settings.SettingsRepository
import uz.sakina.prayer.Prayer
import uz.sakina.ui.state.DayState
import uz.sakina.ui.state.DayStateSource

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun planner(): PlannerRepository
    fun settings(): SettingsRepository
    fun clock(): Clock
    fun dayState(): DayStateSource
    fun focus(): uz.sakina.focus.data.FocusRepository
    fun focusController(): uz.sakina.focus.platform.FocusController
}

internal fun entry(context: Context) = EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)

/** [MainActivity.EXTRA_OPEN] values the widgets send; the navigation root handles them. */
const val TODAY_PATH = "today"
const val QUICK_ADD_PATH = "quickadd"

/** Opens the app at [path]. The data URI keeps the widget's two intents apart, as extras alone don't. */
internal fun openApp(context: Context, path: String): Action = actionStartActivity(
    Intent(context, MainActivity::class.java)
        .setData(Uri.parse("sakina-widget:$path"))
        .putExtra(MainActivity.EXTRA_OPEN, path)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
)

/**
 * The widgets' colours for the app's theme and Appearance setting. Each is a day/night pair the launcher picks
 * between by the phone's dark mode, so "System" switches with the phone; "Light" and "Dark" pair a colour with
 * itself. The theme sets the accent (the + button, ticked boxes, Pomodoro); the prayer badges keep their sky colours.
 */
class WidgetPalette(val light: MindfulColors, val dark: MindfulColors) {
    private fun pair(pick: (MindfulColors) -> Color) = ColorProvider(day = pick(light), night = pick(dark))

    /** The card: the app's paper by day, its raised surface by night (the page colour is near-black there). */
    val card = pair { if (it.isDark) it.surface else it.background }
    val ink = pair { it.onSurface }
    val secondary = pair { it.onSurfaceVariant }
    val line = pair { it.hairline }
    val box = pair { it.label }
    val outline = pair { it.outline }
    val track = pair { it.surfaceVariant }
    val button = pair { it.primary }
    val onButton = pair { it.onPrimary }
    val checked = pair { it.checkboxChecked }
    val breakTime = pair { it.streakGreen }
    val paused = pair { it.disabled }

    companion object {
        fun of(settings: AppSettings): WidgetPalette {
            val theme = ThemeCatalog.byKey(settings.theme)
            val light = ThemeCatalog.colors(theme, dark = false)
            val dark = ThemeCatalog.colors(theme, dark = true)
            return when (settings.appearance) {
                Appearance.SYSTEM -> WidgetPalette(light, dark)
                Appearance.LIGHT -> WidgetPalette(light, light)
                Appearance.DARK -> WidgetPalette(dark, dark)
            }
        }

        /** The colours the app shows right now (Settings › Widgets draws its previews in them). */
        fun fixed(colors: MindfulColors) = WidgetPalette(colors, colors)

        /** The default theme, by day and night: the widget picker's previews, which can't know the user's theme. */
        val Default = of(AppSettings())
    }
}

val LocalWidgetPalette = staticCompositionLocalOf { WidgetPalette.Default }

/** Provides the palette for the user's theme, following settings changes while the widget's session lives. */
@Composable
internal fun ThemedWidget(settings: Flow<AppSettings>, initial: AppSettings, content: @Composable () -> Unit) {
    val s by remember { settings }.collectAsState(initial)
    val palette = remember(s.theme, s.appearance) { WidgetPalette.of(s) }
    CompositionLocalProvider(LocalWidgetPalette provides palette, content = content)
}

/** The active palette's colours, read like the app's Tokens. */
internal object WidgetColors {
    val Card: ColorProvider @Composable get() = LocalWidgetPalette.current.card
    val Ink: ColorProvider @Composable get() = LocalWidgetPalette.current.ink
    val Secondary: ColorProvider @Composable get() = LocalWidgetPalette.current.secondary
    val Line: ColorProvider @Composable get() = LocalWidgetPalette.current.line
    val Box: ColorProvider @Composable get() = LocalWidgetPalette.current.box
    val Outline: ColorProvider @Composable get() = LocalWidgetPalette.current.outline
    val Track: ColorProvider @Composable get() = LocalWidgetPalette.current.track
    val Button: ColorProvider @Composable get() = LocalWidgetPalette.current.button
    val OnButton: ColorProvider @Composable get() = LocalWidgetPalette.current.onButton
    val Checked: ColorProvider @Composable get() = LocalWidgetPalette.current.checked
    val Break: ColorProvider @Composable get() = LocalWidgetPalette.current.breakTime
    val Paused: ColorProvider @Composable get() = LocalWidgetPalette.current.paused

    /** The prayer badge in the Today widget's header: a disc in the prayer's sky colour, in every theme. */
    private fun fixed(c: Long) = ColorProvider(day = Color(c), night = Color(c))
    val BadgeGlyph = fixed(0xFFF2EFE8)
    val BadgeFajr = fixed(0xFF8A6B86)
    val BadgeMorning = fixed(0xFFC08544)
    val BadgeDhuhr = fixed(0xFFBE8C31)
    val BadgeAsr = fixed(0xFFB5733A)
    val BadgeMaghrib = fixed(0xFFA45A49)
    val BadgeIsha = fixed(0xFF2B3B6B)
}

/**
 * Colours a TextView inside RemoteViews from [palette]: as a day/night pair on Android 12 and later, and before
 * that as the one [context]'s dark mode picks (as Glance itself does for its own text there).
 */
internal fun RemoteViews.setTextColor(id: Int, palette: WidgetPalette, context: Context, pick: (MindfulColors) -> Color) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        fun csl(c: Color) = android.content.res.ColorStateList.valueOf(c.toArgb())
        setColorStateList(id, "setTextColor", csl(pick(palette.light)), csl(pick(palette.dark)))
    } else {
        val night = (context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        setTextColor(id, pick(if (night) palette.dark else palette.light).toArgb())
    }
}

/**
 * Tints a ring's ProgressBar (Android 12 and later; older versions keep the drawable's neutral colours): [track]
 * for the pale ring and, when given, [progress] for the arc. Day and night as the palette pairs them.
 */
internal fun RemoteViews.tintRing(id: Int, palette: WidgetPalette, track: (MindfulColors) -> Color, progress: ((MindfulColors) -> Color)? = null) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    fun csl(c: Color) = android.content.res.ColorStateList.valueOf(c.toArgb())
    setColorStateList(id, "setProgressBackgroundTintList", csl(track(palette.light)), csl(track(palette.dark)))
    progress?.let { setColorStateList(id, "setProgressTintList", csl(it(palette.light)), csl(it(palette.dark))) }
}

internal fun DayState.prayerClock(): PrayerClock? =
    if (hasLocation) PrayerClock.of(now, today) { schedule(it)!! } else null

@StringRes
internal fun prayerName(p: Prayer): Int = when (p) {
    Prayer.FAJR -> R.string.prayer_fajr
    Prayer.SUNRISE -> R.string.prayer_sunrise
    Prayer.DHUHR -> R.string.prayer_dhuhr
    Prayer.ASR -> R.string.prayer_asr
    Prayer.MAGHRIB -> R.string.prayer_maghrib
    Prayer.ISHA -> R.string.prayer_isha
}

/** "8h 36m", or "36m" in the last hour. */
internal fun countdown(context: Context, minutes: Long): String =
    if (minutes >= 60) context.getString(R.string.widget_hours_minutes, (minutes / 60).toInt(), (minutes % 60).toInt())
    else context.getString(R.string.widget_minutes, minutes.toInt())

private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")

internal fun clockTime(instant: Instant, zone: ZoneId): String = CLOCK.format(instant.atZone(zone))

internal fun clockTime(time: LocalTime): String = CLOCK.format(time)

/**
 * Redraws the widgets at the start of every minute so the countdowns stay current, while any is placed. The
 * alarm doesn't wake the phone: with the screen off it waits, and fires as soon as the screen comes on.
 */
object WidgetTicker {
    private const val CODE = 0x77646774

    fun schedule(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            context, CODE, Intent(context, WidgetTickReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (!anyPlaced(context)) return alarms.cancel(pi)
        val now = System.currentTimeMillis()
        val next = now - now % 60_000 + 60_000
        val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        try {
            if (exactAllowed) alarms.setExact(AlarmManager.RTC, next, pi) else alarms.set(AlarmManager.RTC, next, pi)
        } catch (_: SecurityException) {
            alarms.set(AlarmManager.RTC, next, pi)
        }
    }

    private fun anyPlaced(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        return listOf(HabitsWidgetReceiver::class.java, PrayerWidgetReceiver::class.java, FocusWidgetReceiver::class.java)
            .any { manager.getAppWidgetIds(ComponentName(context, it)).isNotEmpty() }
    }
}

class WidgetTickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        scope.launch {
            try { refreshWidgets(context) } finally { pending.finish() }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}

private suspend fun refreshWidgets(context: Context) {
    runCatching { TodayWidget().updateAll(context) }
    runCatching { PrayerWidget().updateAll(context) }
    runCatching { FocusWidget().updateAll(context) }
    WidgetTicker.schedule(context)
}

/** The Pomodoro timer changed (from the screen, a notification button, the alarm or the widget itself). */
suspend fun refreshFocusWidget(context: Context) {
    runCatching { FocusWidget().updateAll(context) }
}

/** Refreshes every placed widget; called when data changes, at midnight, after reboot, and every minute. */
@Singleton
class WidgetUpdater @Inject constructor(@ApplicationContext private val context: Context) {
    suspend fun refresh() {
        refreshWidgets(context)
        runCatching { publishPreviews() }
    }

    /**
     * The widget picker's previews (Android 15 and later) are drawn from sample data, each widget published on its
     * own after an update or a language change. The system allows only a few publishes an hour, so a refused one
     * waits an hour before trying again (retrying on every refresh would keep it refused). Until one lands, and on
     * older Android, the picker shows the widget's preview image instead.
     */
    private suspend fun publishPreviews() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        val prefs = context.getSharedPreferences("widgets", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - prefs.getLong(PREVIEWS_REFUSED_AT, 0) < RETRY_MS) return
        val version = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
        val key = "$version|${context.resources.configuration.locales[0].toLanguageTag()}|$PREVIEW_REVISION"
        val manager = GlanceAppWidgetManager(context)
        for (receiver in listOf(HabitsWidgetReceiver::class, PrayerWidgetReceiver::class, FocusWidgetReceiver::class)) {
            val done = "$PREVIEW_PREFIX${receiver.simpleName}"
            if (prefs.getString(done, null) == key) continue
            val result = runCatching { manager.setWidgetPreviews(receiver) }
                .onFailure { android.util.Log.w(TAG, "Couldn't publish the ${receiver.simpleName} preview", it) }
                .getOrNull()
            if (result == GlanceAppWidgetManager.SET_WIDGET_PREVIEWS_RESULT_SUCCESS) {
                prefs.edit().putString(done, key).apply()
            } else {
                android.util.Log.i(TAG, "The ${receiver.simpleName} preview wasn't published ($result); trying again in an hour")
                prefs.edit().putLong(PREVIEWS_REFUSED_AT, now).apply()
                return
            }
        }
    }

    private companion object {
        const val TAG = "SakinaWidgets"
        const val PREVIEW_PREFIX = "preview_for_"
        const val PREVIEWS_REFUSED_AT = "previews_refused_at"
        const val RETRY_MS = 60 * 60_000L

        /** Raise when a widget's preview changes, so phones with this version publish the new one. */
        const val PREVIEW_REVISION = 2
    }
}

/** What the widget picker shows: the evening of the design mock-ups. */
internal object WidgetSamples {
    private val zone: ZoneId = ZoneOffset.UTC
    private val now: Instant = Instant.parse("2026-10-13T20:31:00Z")

    private val clock = PrayerClock(
        current = Prayer.ISHA,
        since = Prayer.ISHA,
        sinceAt = Instant.parse("2026-10-13T19:40:00Z"),
        next = Prayer.FAJR,
        nextAt = Instant.parse("2026-10-14T05:07:00Z"),
        minutesLeft = 8 * 60 + 36,
        progress = 51f / 567f,
    )

    fun today(context: Context) = TodayWidgetData(
        day = now.atZone(zone).toLocalDate(),
        zone = zone,
        clock = clock,
        tasks = listOf(
            WidgetTask(1, context.getString(R.string.widget_sample_dhikr), LocalTime.of(20, 56), done = false),
            WidgetTask(2, context.getString(R.string.widget_sample_book), LocalTime.of(20, 16), done = true),
            WidgetTask(3, context.getString(R.string.widget_sample_gym), LocalTime.of(19, 6), done = true),
        ),
        done = 8,
        total = 10,
    )

    fun prayer() = PrayerWidgetData(clock, zone)

    fun focus(context: Context) = FocusWidgetData(
        status = FocusStatus.RUNNING,
        mode = uz.sakina.focus.FocusMode.FOCUS,
        remainingMs = (21 * 60 + 37) * 1000L,
        plannedMs = 25 * 60_000L,
        endsAt = now.plusSeconds(21 * 60 + 37),
        label = context.getString(R.string.widget_sample_focus),
        round = 1,
        rounds = 4,
        filledRounds = 1,
        doneToday = 3,
        goal = 8,
        focusedTodayMs = 75 * 60_000L,
        zone = zone,
    )
}
