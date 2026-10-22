package uz.sakina.widget

import android.app.AppOpsManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.widget.Toast
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import uz.sakina.R

/**
 * Putting a widget on the home screen from the app: the launcher's own Add window, a word once it is placed, and
 * the permission Xiaomi's launcher wants first.
 */
object WidgetPins {
    private val placed = MutableSharedFlow<WidgetKind>(extraBufferCapacity = 4)

    /** A widget the launcher has just placed (Settings › Widgets marks its card). */
    val added: SharedFlow<WidgetKind> = placed.asSharedFlow()

    /** Whether the launcher can place a widget for us (most do since Android 8; some third-party ones don't). */
    fun canPin(context: Context): Boolean = AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

    /** Opens the launcher's Add window for [kind]; once the widget is placed, [WidgetPinnedReceiver] says so. */
    fun pin(context: Context, kind: WidgetKind): Boolean {
        // Mutable: the launcher adds the new widget's id to it.
        val done = PendingIntent.getBroadcast(
            context, kind.ordinal,
            Intent(context, WidgetPinnedReceiver::class.java).putExtra(WidgetPinnedReceiver.EXTRA_KIND, kind.name),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
        return AppWidgetManager.getInstance(context).requestPinAppWidget(ComponentName(context, kind.receiver), null, done)
    }

    /** Whether at least one [kind] widget is on the home screen. */
    fun isPlaced(context: Context, kind: WidgetKind): Boolean =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, kind.receiver)).isNotEmpty()

    internal fun onPlaced(kind: WidgetKind) {
        placed.tryEmit(kind)
    }

    /** MIUI's "Home screen shortcuts" permission (an app op of its own); its launcher silently ignores us without it. */
    private const val OP_HOME_SCREEN_SHORTCUTS = 10017

    private fun isXiaomi(): Boolean =
        listOf(Build.MANUFACTURER, Build.BRAND).any { it.equals("xiaomi", true) || it.equals("redmi", true) || it.equals("poco", true) }

    /**
     * False when the phone is a Xiaomi (or Redmi, POCO) that hasn't let the app add home-screen shortcuts; true when
     * it has, or the phone has no such permission. Read through a MIUI-only app op, so any failure counts as allowed:
     * the Add window is then simply tried.
     */
    fun homeScreenAllowed(context: Context): Boolean {
        if (!isXiaomi()) return true
        return runCatching {
            val ops = context.getSystemService(AppOpsManager::class.java)
            val check = AppOpsManager::class.java.getMethod("checkOpNoThrow", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, String::class.java)
            check.invoke(ops, OP_HOME_SCREEN_SHORTCUTS, Process.myUid(), context.packageName) as Int == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(true)
    }

    /** MIUI's permission page for the app (where "Home screen shortcuts" is), else Android's app settings. */
    fun openHomeScreenPermission(context: Context) {
        val miui = Intent("miui.intent.action.APP_PERM_EDITOR")
            .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
            .putExtra("extra_pkgname", context.packageName)
        val android = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.fromParts("package", context.packageName, null))
        val opened = isXiaomi() && runCatching { context.startActivity(miui) }.isSuccess
        if (!opened) runCatching { context.startActivity(android) }
    }
}

/** The launcher placed a widget the app asked for: say so, even if the app is no longer in front. */
class WidgetPinnedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val kind = intent.getStringExtra(EXTRA_KIND)?.let { name -> WidgetKind.entries.firstOrNull { it.name == name } } ?: return
        Toast.makeText(context, context.getString(R.string.widgets_added, context.getString(kind.title)), Toast.LENGTH_SHORT).show()
        WidgetPins.onPlaced(kind)
    }

    companion object {
        const val EXTRA_KIND = "uz.sakina.widget.KIND"
    }
}
