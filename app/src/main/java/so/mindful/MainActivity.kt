package so.mindful

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import dagger.hilt.android.AndroidEntryPoint
import so.mindful.ui.MindfulAppRoot
import so.mindful.ui.theme.MindfulTheme

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    /** A mini-app id to open (from a notification), consumed by the navigation root. */
    private val openRequest = androidx.compose.runtime.mutableStateOf<String?>(null)

    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { askBackgroundOnce() }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.WHITE, android.graphics.Color.WHITE),
        )
        super.onCreate(savedInstanceState)
        openRequest.value = requestOf(intent)
        setContent { MindfulTheme { MindfulAppRoot(openRequest = openRequest.value, onOpened = { openRequest.value = null }) } }
        requestNotificationsOnce()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        requestOf(intent)?.let { openRequest.value = it }
    }

    /** A mini-app screen to open: from a notification or tile ([EXTRA_OPEN]), or text shared into Notes. */
    private fun requestOf(intent: android.content.Intent?): String? {
        intent ?: return null
        if (intent.action == android.content.Intent.ACTION_SEND && intent.type?.startsWith("text/") == true) {
            val text = intent.getStringExtra(android.content.Intent.EXTRA_TEXT)?.take(20_000)?.takeIf { it.isNotBlank() } ?: return null
            intent.action = null // handled once, not again on recreation
            return "notes/share/$text"
        }
        return intent.getStringExtra(EXTRA_OPEN)
    }

    companion object {
        const val EXTRA_OPEN = "so.mindful.OPEN"
    }

    /** Asks once, on first launch; afterwards Settings › Permissions offers a fix button. */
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
