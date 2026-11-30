package uz.sakina.notify

import android.app.AlarmManager
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.alarm.platform.AlarmBootReceiver

/** Android drops every alarm on these occasions, and nobody opens the app to put them back. */
@RunWith(AndroidJUnit4::class)
class StartupTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    private fun listening(action: String) = app.packageManager
        .queryBroadcastReceivers(Intent(action).setPackage(app.packageName), PackageManager.MATCH_DIRECT_BOOT_AWARE or PackageManager.MATCH_DIRECT_BOOT_UNAWARE)
        .map { it.activityInfo.name }

    @Test fun everythingIsArmedAgainWithoutOpeningTheApp() {
        val actions = listOf(
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
        for (action in actions) {
            assertWithMessage(action).that(listening(action)).contains(BootReceiver::class.java.name)
            assertWithMessage(action).that(BootReceiver.HANDLED).contains(action)
        }
        assertThat(BootReceiver.HANDLED).containsExactlyElementsIn(actions)
    }

    @Test fun alarmsAreArmedBeforeTheFirstUnlock() =
        assertThat(listening(Intent.ACTION_LOCKED_BOOT_COMPLETED)).contains(AlarmBootReceiver::class.java.name)

    @Test fun oneStepThatFailsDoesNotTakeTheOthersWithIt() {
        val done = mutableListOf<Int>()
        runBlocking { inTurn({ done += 1 }, { error("broken") }, { done += 3 }) }
        assertThat(done).containsExactly(1, 3).inOrder()
    }
}
