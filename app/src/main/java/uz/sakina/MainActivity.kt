package uz.sakina

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toDrawable
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import uz.sakina.data.settings.SettingsRepository
import uz.sakina.ui.MindfulAppRoot
import uz.sakina.ui.theme.MindfulColors
import uz.sakina.ui.theme.MindfulTheme
import uz.sakina.ui.theme.ThemeCatalog
import uz.sakina.ui.theme.isDark

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    /** A mini-app id to open (from a notification), consumed by the navigation root. */
    private val openRequest = androidx.compose.runtime.mutableStateOf<String?>(null)

    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { askBackgroundOnce() }

    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var alarmClock: uz.sakina.alarm.platform.RingFile
    @Inject lateinit var alarms: uz.sakina.alarm.platform.AlarmController

    private var setupAtLaunch = false

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(SETUP_KEY, setupAtLaunch)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // One small read before the first frame, so the app opens in its theme instead of flashing the default.
        val initial = runBlocking { settings.current() }
        val systemDark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        applySystemBars(ThemeCatalog.colors(ThemeCatalog.byKey(initial.theme), initial.appearance.isDark(systemDark)))
        openRequest.value = openRequestAtCreate(intent, restored = savedInstanceState != null)
        // Decided once per launch (and kept across rotation), so picking a city mid-setup doesn't end it.
        val setupAtLaunch = savedInstanceState?.getBoolean(SETUP_KEY) ?: uz.sakina.ui.onboarding.needsOnboarding(initial)
        this.setupAtLaunch = setupAtLaunch
        setContent {
            // Settings › Theme writes here; every screen recolours at once, no restart.
            val s by settings.settings.collectAsStateWithLifecycle(initial)
            val dark = s.appearance.isDark()
            val colors = remember(s.theme, dark) { ThemeCatalog.colors(ThemeCatalog.byKey(s.theme), dark) }
            LaunchedEffect(colors) { applySystemBars(colors) }
            MindfulTheme(colors) {
                // New installs see the first-run setup; it fades into the app once finished or skipped.
                androidx.compose.animation.Crossfade(uz.sakina.ui.onboarding.showSetup(setupAtLaunch, s), label = "onboarding") { setup ->
                    if (setup) uz.sakina.ui.onboarding.OnboardingScreen()
                    else MindfulAppRoot(openRequest = openRequest.value, onOpened = { openRequest.value = null })
                }
            }
        }
        // An alarm that rings (or asks "Are you up?") while the app is open, or when it is opened, shows its page: so it
        // can always be reached, even with notifications or full-screen alarms turned off.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                alarmClock.data.map { it.state.front != null }.distinctUntilChanged().collect { ringing ->
                    if (ringing) startActivity(android.content.Intent(this@MainActivity, uz.sakina.alarm.ui.ring.RingActivity::class.java))
                }
            }
        }
        // Also after a language change, so the copy the alarms ring from speaks it before the next unlock too.
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) { runCatching { alarms.sync() } }
        // The setup asks for notifications and battery itself.
        if (!setupAtLaunch) requestNotificationsOnce()
    }

    /** Edge to edge: transparent status bar, navigation bar on the card colour, icons dark or light to match. */
    private fun applySystemBars(colors: MindfulColors) {
        val clear = android.graphics.Color.TRANSPARENT
        val nav = colors.surface.toArgb()
        enableEdgeToEdge(
            statusBarStyle = if (colors.isDark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear),
            navigationBarStyle = if (colors.isDark) SystemBarStyle.dark(nav) else SystemBarStyle.light(nav, nav),
        )
        window.setBackgroundDrawable(colors.background.toArgb().toDrawable())
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        requestOf(intent)?.let { openRequest.value = it }
    }

    companion object {
        const val EXTRA_OPEN = "uz.sakina.OPEN"
    }

    /** Asks once, on first launch; afterwards Settings › Reminders and the Alarm page say what is still missing. */
    private fun requestNotificationsOnce() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) { askBackgroundOnce(); return }
        val prefs = getSharedPreferences("first_run", MODE_PRIVATE)
        if (prefs.getBoolean("asked_notifications", false)) return
        prefs.edit().putBoolean("asked_notifications", true).apply()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            askBackgroundOnce()
        }
    }

    /** Once, right after the notification prompt: let reminders run when the phone saves battery. */
    @android.annotation.SuppressLint("BatteryLife")
    private fun askBackgroundOnce() {
        val prefs = getSharedPreferences("first_run", MODE_PRIVATE)
        if (prefs.getBoolean("asked_battery", false)) return
        prefs.edit().putBoolean("asked_battery", true).apply()
        val power = getSystemService(android.os.PowerManager::class.java)
        if (power.isIgnoringBatteryOptimizations(packageName)) return
        runCatching {
            startActivity(
                android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(android.net.Uri.parse("package:$packageName")),
            )
        }
    }
}

private const val SETUP_KEY = "setup_at_launch"

/** A mini-app screen to open: from a notification or tile ([MainActivity.EXTRA_OPEN]), or text shared into Notes. */
internal fun requestOf(intent: android.content.Intent?): String? {
    intent ?: return null
    if (intent.action == android.content.Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
        val text = intent.getStringExtra(android.content.Intent.EXTRA_TEXT)?.take(20_000)?.takeIf { it.isNotBlank() } ?: return null
        intent.action = null // handled once, not again on recreation
        return "notes/share/$text"
    }
    return intent.getStringExtra(MainActivity.EXTRA_OPEN)
}

/**
 * The screen to open as the activity is created. A [restored] activity (after a rotation, a dark-mode or language
 * switch, or Android freeing the app) gets its screens back from saved state, with the same launch intent, which
 * was handled when it first came; opening it again stacked another copy of the screen.
 */
internal fun openRequestAtCreate(intent: android.content.Intent?, restored: Boolean): String? =
    if (restored) null else requestOf(intent)
