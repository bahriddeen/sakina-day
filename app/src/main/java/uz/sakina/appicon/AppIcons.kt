package uz.sakina.appicon

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import uz.sakina.R
import uz.sakina.data.settings.SettingsRepository

/**
 * One launcher icon: the moon in one theme's colour, on a dark tile of that colour or, when [light], on a pale one;
 * drawn from its two adaptive-icon layers. [key] is stored in settings and [alias] names an `<activity-alias>` in
 * the manifest; never rename either (a renamed alias drops the icon from people's home screens).
 */
data class AppIcon(
    /** The [uz.sakina.ui.theme.ThemeCatalog] key whose colour and name this icon carries. */
    val theme: String,
    val light: Boolean,
    val alias: String,
    @DrawableRes val background: Int,
    @DrawableRes val foreground: Int,
) {
    val key: String get() = if (light) "${theme}_light" else theme
}

/** Eighteen icons, a dark and a light one per theme, picked separately from the theme. */
object AppIcons {
    val Ink = AppIcon("ink", false, "AppIconInk", R.mipmap.ic_launcher_background, R.mipmap.ic_launcher_foreground)

    val dark: List<AppIcon> = listOf(
        Ink,
        AppIcon("raspberry", false, "AppIconRaspberry", R.mipmap.ic_launcher_raspberry_background, R.mipmap.ic_launcher_raspberry_foreground),
        AppIcon("lavender", false, "AppIconLavender", R.mipmap.ic_launcher_lavender_background, R.mipmap.ic_launcher_lavender_foreground),
        AppIcon("blueberry", false, "AppIconBlueberry", R.mipmap.ic_launcher_blueberry_background, R.mipmap.ic_launcher_blueberry_foreground),
        AppIcon("kale", false, "AppIconKale", R.mipmap.ic_launcher_kale_background, R.mipmap.ic_launcher_kale_foreground),
        AppIcon("tangerine", false, "AppIconTangerine", R.mipmap.ic_launcher_tangerine_background, R.mipmap.ic_launcher_tangerine_foreground),
        AppIcon("moonstone", false, "AppIconMoonstone", R.mipmap.ic_launcher_moonstone_background, R.mipmap.ic_launcher_moonstone_foreground),
        AppIcon("lagoon", false, "AppIconLagoon", R.mipmap.ic_launcher_lagoon_background, R.mipmap.ic_launcher_lagoon_foreground),
        AppIcon("clay", false, "AppIconClay", R.mipmap.ic_launcher_clay_background, R.mipmap.ic_launcher_clay_foreground),
    )

    val light: List<AppIcon> = listOf(
        AppIcon("ink", true, "AppIconInkLight", R.mipmap.ic_launcher_ink_light_background, R.mipmap.ic_launcher_ink_light_foreground),
        AppIcon("raspberry", true, "AppIconRaspberryLight", R.mipmap.ic_launcher_raspberry_light_background, R.mipmap.ic_launcher_raspberry_light_foreground),
        AppIcon("lavender", true, "AppIconLavenderLight", R.mipmap.ic_launcher_lavender_light_background, R.mipmap.ic_launcher_lavender_light_foreground),
        AppIcon("blueberry", true, "AppIconBlueberryLight", R.mipmap.ic_launcher_blueberry_light_background, R.mipmap.ic_launcher_blueberry_light_foreground),
        AppIcon("kale", true, "AppIconKaleLight", R.mipmap.ic_launcher_kale_light_background, R.mipmap.ic_launcher_kale_light_foreground),
        AppIcon("tangerine", true, "AppIconTangerineLight", R.mipmap.ic_launcher_tangerine_light_background, R.mipmap.ic_launcher_tangerine_light_foreground),
        AppIcon("moonstone", true, "AppIconMoonstoneLight", R.mipmap.ic_launcher_moonstone_light_background, R.mipmap.ic_launcher_moonstone_light_foreground),
        AppIcon("lagoon", true, "AppIconLagoonLight", R.mipmap.ic_launcher_lagoon_light_background, R.mipmap.ic_launcher_lagoon_light_foreground),
        AppIcon("clay", true, "AppIconClayLight", R.mipmap.ic_launcher_clay_light_background, R.mipmap.ic_launcher_clay_light_foreground),
    )

    val all: List<AppIcon> = dark + light

    private val byKey = all.associateBy { it.key }

    /** Unknown or missing keys (a newer backup) fall back to Ink. */
    fun byKey(key: String?): AppIcon = key?.let { byKey[it] } ?: Ink
}

/**
 * Keeps the launcher on the icon chosen in settings. Each icon is an `<activity-alias>` of MainActivity carrying the
 * launcher and share entries; exactly one is enabled. Ink's is enabled in the manifest, so a fresh install shows Ink.
 */
@Singleton
class AppIconSwitcher @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** While the process lives, follows the setting: a pick in Settings, a restored backup, or a reset. */
    fun start() {
        scope.launch {
            settings.settings.map { it.appIcon }.distinctUntilChanged().collect { runCatching { apply(it) } }
        }
    }

    /** The icon the launcher shows now. */
    fun current(): AppIcon = AppIcons.all.firstOrNull { isEnabled(it) } ?: AppIcons.Ink

    /**
     * Enables [key]'s alias and disables the rest, touching only the ones that change, so an app start with nothing
     * to do leaves the launcher alone. The new one goes on first, so the app is never without a launcher entry.
     */
    fun apply(key: String) {
        val target = AppIcons.byKey(key)
        val pm = context.packageManager
        for (icon in AppIcons.all.sortedByDescending { it == target }) {
            val on = icon == target
            if (isEnabled(icon) == on) continue
            pm.setComponentEnabledSetting(
                component(icon),
                if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }

    private fun isEnabled(icon: AppIcon): Boolean = when (context.packageManager.getComponentEnabledSetting(component(icon))) {
        PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
        PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == AppIcons.Ink // as the manifest declares
        else -> false
    }

    // Aliases are named in the code's namespace (uz.sakina), not the application id (uz.sakina.app).
    private fun component(icon: AppIcon) = ComponentName(context, "uz.sakina.${icon.alias}")
}
