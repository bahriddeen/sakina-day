package uz.sakina.ui.settings

import android.Manifest
import android.app.Application
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

/** "Locate me" in the setup and Settings. */
@RunWith(AndroidJUnit4::class)
class LocateMeTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val manager = app.getSystemService(LocationManager::class.java)

    @Test fun android8To10AskForAFreshFixWhenThePhoneHasNoRecentOne(): Unit = runBlocking {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        shadowOf(manager).setLocationEnabled(true)
        shadowOf(manager).setProviderEnabled(LocationManager.NETWORK_PROVIDER, false)
        shadowOf(manager).setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        // No app asked for a location lately, so there's no last known one: only a fresh fix can answer.
        val located = async(Dispatchers.IO) { AndroidLocationProvider(app, sdk = 28).current() }
        Thread.sleep(300)
        val fix = Location(LocationManager.GPS_PROVIDER).apply { latitude = 40.7821; longitude = 72.3442; time = System.currentTimeMillis() }
        repeat(50) {
            if (located.isCompleted) return@repeat
            shadowOf(manager).simulateLocation(fix)
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
        val place = located.await()
        assertThat(place).isNotNull()
        assertThat(place!!.lat).isWithin(0.001).of(40.7821)
    }
}
