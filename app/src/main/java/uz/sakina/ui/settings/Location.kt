package uz.sakina.ui.settings

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class Place(val city: String, val country: String, val lat: Double, val lng: Double, val timezone: String?)

interface LocationProvider {
    /** The phone's current place, or null when location is off, denied or unavailable. */
    suspend fun current(): Place?
    suspend fun search(query: String): List<Place>
}

/** Uses the platform LocationManager and Geocoder; no Google Play location library. */
class AndroidLocationProvider @Inject constructor(@ApplicationContext private val context: Context) : LocationProvider {
    private val manager = context.getSystemService(LocationManager::class.java)

    @SuppressLint("MissingPermission")
    override suspend fun current(): Place? = withContext(Dispatchers.IO) {
        val location = runCatching { freshLocation() ?: lastKnown() }.getOrNull() ?: return@withContext null
        val (city, country) = reverse(location.latitude, location.longitude)
        Place(city ?: "%.2f, %.2f".format(location.latitude, location.longitude), country.orEmpty(), location.latitude, location.longitude, ZoneId.systemDefault().id)
    }

    @SuppressLint("MissingPermission")
    private suspend fun freshLocation(): Location? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val provider = listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .firstOrNull { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) } ?: return null
        return withTimeoutOrNull(15_000) {
            suspendCancellableCoroutine { cont ->
                manager.getCurrentLocation(provider, null, context.mainExecutor) { cont.resume(it) }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun lastKnown(): Location? = manager.getProviders(true)
        .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
        .maxByOrNull { it.time }

    @Suppress("DEPRECATION")
    private fun reverse(lat: Double, lng: Double): Pair<String?, String?> = runCatching {
        val a = Geocoder(context, Locale.getDefault()).getFromLocation(lat, lng, 1)?.firstOrNull()
        (a?.locality ?: a?.subAdminArea ?: a?.adminArea) to a?.countryName
    }.getOrDefault(null to null)

    @Suppress("DEPRECATION")
    override suspend fun search(query: String): List<Place> = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext emptyList()
        runCatching {
            Geocoder(context, Locale.getDefault()).getFromLocationName(query, 5).orEmpty().map {
                Place(it.locality ?: it.featureName ?: query, it.countryName.orEmpty(), it.latitude, it.longitude, null)
            }
        }.getOrDefault(emptyList())
    }
}

/** Offline list so a city can be chosen without network or GPS. */
object Cities {
    private data class C(val names: List<String>, val country: String, val lat: Double, val lng: Double, val tz: String)

    private val all = listOf(
        C(listOf("Toshkent", "Tashkent"), "Uzbekistan", 41.2995, 69.2401, "Asia/Tashkent"),
        C(listOf("Andijon", "Andijan"), "Uzbekistan", 40.7821, 72.3442, "Asia/Tashkent"),
        C(listOf("Namangan"), "Uzbekistan", 40.9983, 71.6726, "Asia/Tashkent"),
        C(listOf("Fargʻona", "Fergana", "Farg'ona"), "Uzbekistan", 40.3864, 71.7864, "Asia/Tashkent"),
        C(listOf("Qoʻqon", "Kokand", "Qo'qon"), "Uzbekistan", 40.5286, 70.9425, "Asia/Tashkent"),
        C(listOf("Margʻilon", "Margilan", "Marg'ilon"), "Uzbekistan", 40.4711, 71.7247, "Asia/Tashkent"),
        C(listOf("Samarqand", "Samarkand"), "Uzbekistan", 39.6542, 66.9597, "Asia/Samarkand"),
        C(listOf("Buxoro", "Bukhara"), "Uzbekistan", 39.7747, 64.4286, "Asia/Samarkand"),
        C(listOf("Qarshi", "Karshi"), "Uzbekistan", 38.8606, 65.7891, "Asia/Samarkand"),
        C(listOf("Navoiy", "Navoi"), "Uzbekistan", 40.0844, 65.3792, "Asia/Samarkand"),
        C(listOf("Jizzax", "Jizzakh"), "Uzbekistan", 40.1158, 67.8422, "Asia/Samarkand"),
        C(listOf("Guliston", "Gulistan"), "Uzbekistan", 40.4897, 68.7842, "Asia/Tashkent"),
        C(listOf("Termiz", "Termez"), "Uzbekistan", 37.2242, 67.2783, "Asia/Samarkand"),
        C(listOf("Urganch", "Urgench"), "Uzbekistan", 41.5500, 60.6333, "Asia/Samarkand"),
        C(listOf("Xiva", "Khiva"), "Uzbekistan", 41.3783, 60.3639, "Asia/Samarkand"),
        C(listOf("Nukus"), "Uzbekistan", 42.4531, 59.6103, "Asia/Samarkand"),
        C(listOf("Chirchiq", "Chirchik"), "Uzbekistan", 41.4689, 69.5822, "Asia/Tashkent"),
        C(listOf("Makkah", "Mecca"), "Saudi Arabia", 21.4225, 39.8262, "Asia/Riyadh"),
        C(listOf("Madinah", "Medina"), "Saudi Arabia", 24.4672, 39.6111, "Asia/Riyadh"),
        C(listOf("Istanbul"), "Türkiye", 41.0082, 28.9784, "Europe/Istanbul"),
        C(listOf("Dubai"), "UAE", 25.2048, 55.2708, "Asia/Dubai"),
        C(listOf("Moscow", "Moskva"), "Russia", 55.7558, 37.6173, "Europe/Moscow"),
        C(listOf("London"), "United Kingdom", 51.5074, -0.1278, "Europe/London"),
        C(listOf("Almaty"), "Kazakhstan", 43.2389, 76.8897, "Asia/Almaty"),
        C(listOf("Bishkek"), "Kyrgyzstan", 42.8746, 74.5698, "Asia/Bishkek"),
        C(listOf("Osh"), "Kyrgyzstan", 40.5283, 72.7985, "Asia/Bishkek"),
        C(listOf("Dushanbe"), "Tajikistan", 38.5598, 68.7870, "Asia/Dushanbe"),
        C(listOf("Seoul"), "South Korea", 37.5665, 126.9780, "Asia/Seoul"),
        C(listOf("New York"), "USA", 40.7128, -74.0060, "America/New_York"),
    )

    // Either alphabet, with or without apostrophes: "Farğona", "Fargʻona" and "Fargona" all find Fargʻona.
    private fun norm(s: String) = uz.sakina.planner.uzbekToDigraphs(s).replace("'", "")

    /** Cities to offer before anything is typed: Uzbekistan's, in list order (Toshkent first). */
    fun suggested(): List<Place> = all.filter { it.country == "Uzbekistan" }.take(10)
        .map { Place(it.names.first(), it.country, it.lat, it.lng, it.tz) }

    fun search(query: String): List<Place> {
        val q = norm(query.trim())
        if (q.isEmpty()) return emptyList()
        return all.filter { c -> c.names.any { norm(it).startsWith(q) } }
            .map { Place(it.names.first(), it.country, it.lat, it.lng, it.tz) }
    }
}

/**
 * These settings with [place] as the city. The geocoder gives no time zone; the phone's is right when travelling
 * and the same as before at home. Used by Settings and the first-run setup.
 */
fun uz.sakina.data.settings.AppSettings.withPlace(place: Place, phoneZone: ZoneSource) = copy(
    city = place.city,
    country = place.country,
    latitude = place.lat,
    longitude = place.lng,
    timezone = place.timezone ?: phoneZone.current().id,
    locationMode = uz.sakina.data.settings.LocationMode.MANUAL,
)
