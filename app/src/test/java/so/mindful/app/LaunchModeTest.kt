package so.mindful.app

import android.content.ComponentName
import android.content.pm.ActivityInfo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import so.mindful.MainActivity

@RunWith(AndroidJUnit4::class)
class LaunchModeTest {
    /**
     * One MainActivity per task: otherwise a notification tap or the launcher icon stacks a fresh copy that starts
     * on Today, and the screen you left (e.g. a running Pomodoro) seems lost.
     */
    @Test fun mainActivityIsSingleTask() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val info = app.packageManager.getActivityInfo(ComponentName(app, MainActivity::class.java), 0)
        assertThat(info.launchMode).isEqualTo(ActivityInfo.LAUNCH_SINGLE_TASK)
    }
}
