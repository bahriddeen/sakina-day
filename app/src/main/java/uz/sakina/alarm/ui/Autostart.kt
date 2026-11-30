package uz.sakina.alarm.ui

import android.content.ComponentName
import android.os.Build

/**
 * Some makers keep apps from starting by themselves, after a restart too, until someone allows it on a page of theirs.
 * There is no Android interface for it: the pages below are the ones those makers are known to use, and they move
 * between versions, so whoever opens one needs Android's own page for the app to fall back on. Samsung, Google and the
 * rest have no such page: there, "no battery limits" is enough.
 */
object Autostart {
    private val makers: Map<List<String>, List<ComponentName>> = mapOf(
        listOf("xiaomi", "redmi", "poco") to listOf(
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
        ),
        listOf("huawei") to listOf(
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
        ),
        listOf("honor") to listOf(
            ComponentName("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
        ),
        listOf("oppo", "realme", "oneplus") to listOf(
            ComponentName("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"),
            ComponentName("com.oplus.safecenter", "com.oplus.safecenter.startupapp.StartupAppListActivity"),
            ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            ComponentName("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
        ),
        listOf("vivo", "iqoo") to listOf(
            ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
        ),
        listOf("tecno", "infinix", "itel") to listOf(
            ComponentName("com.transsion.phonemaster", "com.cyin.himgr.autostart.AutoStartActivity"),
        ),
    )

    /** The pages to try on this phone, in turn; none when its maker has no such setting. */
    fun pages(): List<ComponentName> {
        val phone = listOf(Build.MANUFACTURER, Build.BRAND).map { it.orEmpty().lowercase(java.util.Locale.ROOT) }
        return makers.entries.firstOrNull { (names, _) -> names.any { name -> phone.any { it.startsWith(name) } } }?.value.orEmpty()
    }
}
