package uz.sakina.alarm.ui

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit

/** What can keep an alarm from ringing or being heard, the most serious first. */
enum class AlarmBlock { NOTIFICATIONS, FULL_SCREEN, EXACT, BATTERY, SILENCE, XIAOMI, AUTOSTART }

data class HealthFacts(
    val notifications: Boolean,
    val fullScreen: Boolean,
    val exact: Boolean,
    val batteryFree: Boolean,
    val silence: Boolean,
    val xiaomi: Boolean,
    /** Someone said they allowed Xiaomi's own permissions; one of them can't be read. */
    val xiaomiDone: Boolean,
    /** A maker that keeps apps from starting by themselves until someone allows it, which can't be read either. */
    val autostart: Boolean,
    val autostartDone: Boolean,
)

object AlarmHealth {
    /** Kept with "already asked" of the first run: it describes this phone, so it stays out of backups. */
    private const val PREFS = "first_run"
    private const val XIAOMI_DONE = "alarm_xiaomi_done"
    private const val AUTOSTART_DONE = "alarm_autostart_done"

    fun blocks(f: HealthFacts): List<AlarmBlock> = listOfNotNull(
        AlarmBlock.NOTIFICATIONS.takeIf { !f.notifications },
        AlarmBlock.FULL_SCREEN.takeIf { !f.fullScreen },
        AlarmBlock.EXACT.takeIf { !f.exact },
        AlarmBlock.BATTERY.takeIf { !f.batteryFree },
        AlarmBlock.SILENCE.takeIf { f.silence },
        AlarmBlock.XIAOMI.takeIf { f.xiaomi && !f.xiaomiDone },
        AlarmBlock.AUTOSTART.takeIf { f.autostart && !f.autostartDone },
    )

    /** Whether prayer and task reminders may be held back too. Notifications that are off have a row of their own. */
    fun remindersBlocked(f: HealthFacts): Boolean = blocks(f).any { it == AlarmBlock.EXACT || it == AlarmBlock.BATTERY || it == AlarmBlock.AUTOSTART }

    fun read(context: Context): HealthFacts {
        val notifications = context.getSystemService(NotificationManager::class.java)
        return HealthFacts(
            notifications = NotificationManagerCompat.from(context).areNotificationsEnabled(),
            fullScreen = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE || notifications.canUseFullScreenIntent(),
            exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms(),
            batteryFree = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName),
            silence = notifications.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_NONE,
            xiaomi = listOf(Build.MANUFACTURER, Build.BRAND).any { it.equals("xiaomi", true) || it.equals("redmi", true) || it.equals("poco", true) },
            xiaomiDone = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(XIAOMI_DONE, false),
            autostart = Autostart.pages().isNotEmpty(),
            autostartDone = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(AUTOSTART_DONE, false),
        )
    }

    /** Someone says they allowed [block]. */
    fun done(context: Context, block: AlarmBlock) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
        putBoolean(if (block == AlarmBlock.AUTOSTART) AUTOSTART_DONE else XIAOMI_DONE, true)
    }

    /** The page where [block] can be put right, then Android's page for the app if the phone hasn't got that one. */
    @android.annotation.SuppressLint("BatteryLife") // an alarm clock is one of the uses Android allows this for
    fun fix(context: Context, block: AlarmBlock) {
        val app = Uri.fromParts("package", context.packageName, null)
        val pages = when (block) {
            AlarmBlock.NOTIFICATIONS -> Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            AlarmBlock.FULL_SCREEN -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, app) else null
            AlarmBlock.EXACT -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, app) else null
            AlarmBlock.BATTERY -> Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, app)
            AlarmBlock.SILENCE -> Intent(Settings.ACTION_SOUND_SETTINGS)
            AlarmBlock.XIAOMI -> Intent("miui.intent.action.APP_PERM_EDITOR")
                .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity").putExtra("extra_pkgname", context.packageName)
            AlarmBlock.AUTOSTART -> null
        }?.let(::listOf) ?: Autostart.pages().takeIf { block == AlarmBlock.AUTOSTART }.orEmpty().map { Intent().setComponent(it) }
        val opened = pages.any { runCatching { context.startActivity(it) }.isSuccess }
        if (!opened) runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app)) }
    }
}
