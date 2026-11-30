package uz.sakina.alarm.ui

import android.app.Activity
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.util.ReflectionHelpers

@RunWith(AndroidJUnit4::class)
class AutostartTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val maker = android.os.Build.MANUFACTURER
    private val brand = android.os.Build.BRAND

    private fun phone(manufacturer: String, brand: String = manufacturer) {
        ReflectionHelpers.setStaticField(android.os.Build::class.java, "MANUFACTURER", manufacturer)
        ReflectionHelpers.setStaticField(android.os.Build::class.java, "BRAND", brand)
    }

    private val screen = Robolectric.buildActivity(Activity::class.java).get()

    @Before fun onlyWhatExists() = shadowOf(app).checkActivities(true)
    @After fun back() = phone(maker, brand)

    /** Makers whose phones keep apps from starting by themselves until someone allows it. */
    @Test fun makersWithAutostartAreAsked() {
        for (m in listOf("Xiaomi", "HUAWEI", "HONOR", "OPPO", "realme", "OnePlus", "vivo", "TECNO", "INFINIX", "itel")) {
            phone(m)
            assertWithMessage(m).that(AlarmHealth.read(app).autostart).isTrue()
        }
    }

    /** A POCO says its maker is Xiaomi, an iQOO that it is vivo, a Redmi only its brand. */
    @Test fun theBrandCountsAsMuchAsTheMaker() {
        for ((m, b) in listOf("Xiaomi" to "POCO", "vivo" to "iQOO", "unknown" to "Redmi", "unknown" to "iQOO", "INFINIX MOBILITY LIMITED" to "Infinix", "TECNO MOBILE LIMITED" to "TECNO")) {
            phone(m, b)
            assertWithMessage("$m $b").that(AlarmHealth.read(app).autostart).isTrue()
        }
    }

    @Test fun otherPhonesAreNotBothered() {
        for (m in listOf("samsung", "Google", "motorola", "Nokia", "Sony", "Nothing", "")) {
            phone(m)
            assertWithMessage(m).that(AlarmHealth.read(app).autostart).isFalse()
        }
    }

    @Test fun theMakersOwnPageOpensWhereThePhoneHasIt() {
        for (m in listOf("Xiaomi", "HUAWEI", "HONOR", "OPPO", "realme", "OnePlus", "vivo", "TECNO", "INFINIX", "itel")) {
            phone(m)
            val page = Autostart.pages().last()
            shadowOf(app.packageManager).addOrUpdateActivity(ActivityInfo().apply { packageName = page.packageName; name = page.className; exported = true; applicationInfo = android.content.pm.ApplicationInfo().also { it.packageName = page.packageName } })
            AlarmHealth.fix(screen, AlarmBlock.AUTOSTART)
            assertWithMessage(m).that(shadowOf(screen).nextStartedActivity.component).isEqualTo(ComponentName(page.packageName, page.className))
            shadowOf(app.packageManager).removeActivity(page)
        }
    }

    /** Makers move these pages between versions: Android's page for the app is always there. */
    @Test fun withoutThatPageAndroidsOwnOpens() {
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName("com.android.settings", "Details"))
        shadowOf(app.packageManager).addIntentFilterForActivity(
            ComponentName("com.android.settings", "Details"),
            android.content.IntentFilter(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply { addCategory(android.content.Intent.CATEGORY_DEFAULT); addDataScheme("package") },
        )
        for (m in listOf("Xiaomi", "vivo", "TECNO", "samsung")) {
            phone(m)
            AlarmHealth.fix(screen, AlarmBlock.AUTOSTART)
            assertWithMessage(m).that(shadowOf(screen).nextStartedActivity.action).isEqualTo(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        }
    }

    @Test fun sayingItIsDoneIsRemembered() {
        phone("vivo")
        app.getSharedPreferences("first_run", Context.MODE_PRIVATE).edit().clear().commit()
        assertThat(AlarmHealth.blocks(AlarmHealth.read(app))).contains(AlarmBlock.AUTOSTART)
        AlarmHealth.done(app, AlarmBlock.AUTOSTART)
        assertThat(AlarmHealth.blocks(AlarmHealth.read(app))).doesNotContain(AlarmBlock.AUTOSTART)
    }
}
