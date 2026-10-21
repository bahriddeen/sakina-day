package uz.sakina.notify

import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.testing.TestEnv

@RunWith(AndroidJUnit4::class)
class NotificationAccentTest {
    private val env = TestEnv()

    @After fun tearDown() = env.close()

    @Test fun `follows the app icon, not the theme, and Ink for an unknown key`() = runBlocking {
        assertEquals(0xFF1F1E1B.toInt(), env.settings.notificationColor())
        env.settings.update { it.copy(theme = "lavender", appIcon = "kale") }
        assertEquals(0xFF3E7D4A.toInt(), env.settings.notificationColor())
        env.settings.update { it.copy(appIcon = "kale_light") }
        assertEquals(0xFF3E7D4A.toInt(), env.settings.notificationColor())
        env.settings.update { it.copy(appIcon = "from-a-newer-version") }
        assertEquals(0xFF1F1E1B.toInt(), env.settings.notificationColor())
    }
}
