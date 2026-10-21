package uz.sakina.appicon

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.R
import uz.sakina.testing.TestEnv
import uz.sakina.ui.theme.ThemeCatalog

@RunWith(AndroidJUnit4::class)
class AppIconsTest {
    private val env = TestEnv()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val pm = context.packageManager
    private val switcher = AppIconSwitcher(context, env.settings)

    @After fun tearDown() = env.close()

    private fun component(icon: AppIcon) = ComponentName(context, "uz.sakina.${icon.alias}")

    /** The launcher entries Android would list for the app: exactly the enabled aliases. */
    private fun launcherEntries(): List<String> = pm.queryIntentActivities(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(context.packageName), 0,
    ).map { it.activityInfo.name }

    private fun shareTargets(): List<String> = pm.queryIntentActivities(
        Intent(Intent.ACTION_SEND).setType("text/plain").setPackage(context.packageName), 0,
    ).map { it.activityInfo.name }

    @Test fun `a dark and a light icon per theme, in the theme order, with distinct keys and aliases`() {
        assertEquals(ThemeCatalog.all.map { it.key }, AppIcons.dark.map { it.key })
        assertEquals(ThemeCatalog.all.map { "${it.key}_light" }, AppIcons.light.map { it.key })
        assertEquals(ThemeCatalog.all.map { it.key }, AppIcons.light.map { it.theme })
        assertEquals(AppIcons.all.size, AppIcons.all.map { it.key }.toSet().size)
        assertEquals(AppIcons.all.size, AppIcons.all.map { it.alias }.toSet().size)
        assertEquals(AppIcons.byKey("kale_light"), AppIcons.light.single { it.theme == "kale" })
    }

    @Test fun `every icon is an alias of MainActivity in the manifest, showing its own icon`() {
        for (icon in AppIcons.all) {
            val info = pm.getActivityInfo(component(icon), PackageManager.MATCH_DISABLED_COMPONENTS)
            assertEquals(icon.key, "uz.sakina.MainActivity", info.targetActivity)
            val expected = if (icon == AppIcons.Ink) R.mipmap.ic_launcher else
                context.resources.getIdentifier("ic_launcher_${icon.key}", "mipmap", context.packageName)
            assertEquals(icon.key, expected, info.icon)
        }
    }

    @Test fun `a fresh install has the Ink icon in the launcher and the share sheet`() {
        assertEquals(AppIcons.Ink, switcher.current())
        assertEquals(listOf("uz.sakina.AppIconInk"), launcherEntries())
        assertEquals(listOf("uz.sakina.AppIconInk"), shareTargets())
    }

    @Test fun `picking an icon leaves exactly that one in the launcher and the share sheet`() {
        switcher.apply("kale")
        assertEquals(AppIcons.byKey("kale"), switcher.current())
        assertEquals(listOf("uz.sakina.AppIconKale"), launcherEntries())
        assertEquals(listOf("uz.sakina.AppIconKale"), shareTargets())

        switcher.apply("lagoon_light")
        assertEquals(AppIcons.byKey("lagoon_light"), switcher.current())
        assertEquals(listOf("uz.sakina.AppIconLagoonLight"), launcherEntries())
        assertEquals(listOf("uz.sakina.AppIconLagoonLight"), shareTargets())

        switcher.apply("ink")
        assertEquals(listOf("uz.sakina.AppIconInk"), launcherEntries())

        switcher.apply("from-a-newer-version")
        assertEquals(listOf("uz.sakina.AppIconInk"), launcherEntries())
    }

    @Test fun `the launcher follows the setting, as after a pick or a restored backup`() = runBlocking {
        switcher.start()
        env.settings.update { it.copy(appIcon = "lagoon") }
        withTimeoutUntil { switcher.current() == AppIcons.byKey("lagoon") }
        assertEquals(listOf("uz.sakina.AppIconLagoon"), launcherEntries())
    }

    private suspend fun withTimeoutUntil(done: () -> Boolean) = kotlinx.coroutines.withTimeout(5_000) {
        while (!done()) kotlinx.coroutines.delay(20)
    }
}
