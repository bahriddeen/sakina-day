package uz.sakina.ui.settings

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import uz.sakina.ui.inAppAlphabet

data class Place(val city: String, val country: String, val lat: Double, val lng: Double, val timezone: String?)

interface LocationProvider {
    /** The phone's current place, or null when location is off, denied or unavailable. */
    suspend fun current(): Place?
    suspend fun search(query: String): List<Place>
}

/** Uses the platform LocationManager and Geocoder; no Google Play location library. */
class AndroidLocationProvider internal constructor(private val context: Context, private val sdk: Int) : LocationProvider {
    @Inject constructor(@ApplicationContext context: Context) : this(context, Build.VERSION.SDK_INT)

    private val manager = context.getSystemService(LocationManager::class.java)

    @SuppressLint("MissingPermission")
    override suspend fun current(): Place? = withContext(Dispatchers.IO) {
        val location = runCatching { freshLocation() ?: lastKnown() }.getOrNull() ?: return@withContext null
        val (city, country) = reverse(location.latitude, location.longitude)
        Place(city ?: "%.2f, %.2f".format(location.latitude, location.longitude), country.orEmpty(), location.latitude, location.longitude, ZoneId.systemDefault().id)
    }

    @SuppressLint("MissingPermission")
    private suspend fun freshLocation(): Location? {
        val provider = listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .firstOrNull { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) } ?: return null
        return withTimeoutOrNull(15_000) {
            suspendCancellableCoroutine { cont ->
                // SDK_INT too, so lint sees the guard; [sdk] lets a test take the older path on a newer runtime.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && sdk >= Build.VERSION_CODES.R) {
                    manager.getCurrentLocation(provider, null, context.mainExecutor) { cont.resume(it) }
                } else {
                    // Android 8–10 have no getCurrentLocation: one update, the same way.
                    val listener = SingleFix { if (cont.isActive) cont.resume(it) }
                    cont.invokeOnCancellation { manager.removeUpdates(listener) }
                    @Suppress("DEPRECATION")
                    manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                }
            }
        }
    }

    /**
     * Every method is overridden: before Android 11 the platform's LocationListener has no default bodies, so one
     * left out would throw AbstractMethodError when the system called it. A provider turned off answers null.
     */
    private class SingleFix(private val done: (Location?) -> Unit) : LocationListener {
        override fun onLocationChanged(location: Location) = done(location)
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = done(null)
    }

    @SuppressLint("MissingPermission")
    private fun lastKnown(): Location? = manager.getProviders(true)
        .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
        .maxByOrNull { it.time }

    @Suppress("DEPRECATION")
    private fun reverse(lat: Double, lng: Double): Pair<String?, String?> = runCatching {
        val a = Geocoder(context, Locale.getDefault()).getFromLocation(lat, lng, 1)?.firstOrNull()
        a?.shownName(a.locality ?: a.subAdminArea ?: a.adminArea) to a?.countryName?.let { inAppAlphabet(it) }
    }.getOrDefault(null to null)

    @Suppress("DEPRECATION")
    override suspend fun search(query: String): List<Place> = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext emptyList()
        runCatching {
            Geocoder(context, Locale.getDefault()).getFromLocationName(query, 5).orEmpty().map {
                Place(it.shownName(it.locality ?: it.featureName) ?: query, inAppAlphabet(it.countryName.orEmpty()), it.latitude, it.longitude, null)
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * This address's town [name] in the app's alphabet. Only Uzbekistan's towns are respelt in Uzbek: a foreign name
 * ("Washington") must not be, as it is saved with the settings.
 */
internal fun android.location.Address.shownName(name: String?, locale: Locale = Locale.getDefault()): String? =
    name?.let { if (countryCode == "UZ") inAppAlphabet(it, locale) else it }

/** Offline list so a city can be chosen without network or GPS. */
object Cities {
    private data class C(val names: List<String>, val country: String, val lat: Double, val lng: Double, val tz: String)

    private val all = listOf(
        C(listOf("Toşkent", "Toshkent", "Tashkent", "Ташкент"), "Uzbekistan", 41.2995, 69.2401, "Asia/Tashkent"),
        C(listOf("Andijon", "Andijan", "Андижан"), "Uzbekistan", 40.7821, 72.3442, "Asia/Tashkent"),
        C(listOf("Namangan", "Наманган"), "Uzbekistan", 40.9983, 71.6726, "Asia/Tashkent"),
        C(listOf("Farğona", "Fargʻona", "Fergana", "Фергана"), "Uzbekistan", 40.3864, 71.7864, "Asia/Tashkent"),
        C(listOf("Qöqon", "Qoʻqon", "Kokand", "Коканд"), "Uzbekistan", 40.5286, 70.9425, "Asia/Tashkent"),
        C(listOf("Marğilon", "Margʻilon", "Margilan", "Маргилан"), "Uzbekistan", 40.4711, 71.7247, "Asia/Tashkent"),
        C(listOf("Samarqand", "Samarkand", "Самарканд"), "Uzbekistan", 39.6542, 66.9597, "Asia/Samarkand"),
        C(listOf("Buxoro", "Bukhara", "Бухара"), "Uzbekistan", 39.7747, 64.4286, "Asia/Samarkand"),
        C(listOf("Qarşi", "Qarshi", "Karshi", "Карши"), "Uzbekistan", 38.8606, 65.7891, "Asia/Samarkand"),
        C(listOf("Navoiy", "Navoi", "Навои"), "Uzbekistan", 40.0844, 65.3792, "Asia/Samarkand"),
        C(listOf("Jizzax", "Jizzakh", "Джизак"), "Uzbekistan", 40.1158, 67.8422, "Asia/Samarkand"),
        C(listOf("Guliston", "Gulistan", "Гулистан"), "Uzbekistan", 40.4897, 68.7842, "Asia/Tashkent"),
        C(listOf("Termiz", "Termez", "Термез"), "Uzbekistan", 37.2242, 67.2783, "Asia/Samarkand"),
        C(listOf("Urganç", "Urganch", "Urgench", "Ургенч"), "Uzbekistan", 41.5500, 60.6333, "Asia/Samarkand"),
        C(listOf("Xiva", "Khiva", "Хива"), "Uzbekistan", 41.3783, 60.3639, "Asia/Samarkand"),
        C(listOf("Nukus", "Нукус"), "Uzbekistan", 42.4531, 59.6103, "Asia/Samarkand"),
        C(listOf("Çirçiq", "Chirchiq", "Chirchik", "Чирчик"), "Uzbekistan", 41.4689, 69.5822, "Asia/Tashkent"),
        C(listOf("Makkah", "Mecca", "Мекка"), "Saudi Arabia", 21.4225, 39.8262, "Asia/Riyadh"),
        C(listOf("Madinah", "Medina", "Медина"), "Saudi Arabia", 24.4672, 39.6111, "Asia/Riyadh"),
        C(listOf("Istanbul", "Стамбул"), "Türkiye", 41.0082, 28.9784, "Europe/Istanbul"),
        C(listOf("Dubai", "Дубай"), "UAE", 25.2048, 55.2708, "Asia/Dubai"),
        C(listOf("Moscow", "Moskva", "Москва"), "Russia", 55.7558, 37.6173, "Europe/Moscow"),
        C(listOf("London", "Лондон"), "United Kingdom", 51.5074, -0.1278, "Europe/London"),
        C(listOf("Almaty", "Алматы"), "Kazakhstan", 43.2389, 76.8897, "Asia/Almaty"),
        C(listOf("Bishkek", "Бишкек"), "Kyrgyzstan", 42.8746, 74.5698, "Asia/Bishkek"),
        C(listOf("Osh", "Ош"), "Kyrgyzstan", 40.5283, 72.7985, "Asia/Bishkek"),
        C(listOf("Dushanbe", "Душанбе"), "Tajikistan", 38.5598, 68.7870, "Asia/Dushanbe"),
        C(listOf("Seoul", "Сеул"), "South Korea", 37.5665, 126.9780, "Asia/Seoul"),
        C(listOf("New York", "Нью-Йорк"), "USA", 40.7128, -74.0060, "America/New_York"),
    )

    // Either alphabet, with or without apostrophes: "Farğona", "Fargʻona" and "Fargona" all find Farğona.
    private fun norm(s: String) = uz.sakina.planner.uzbekToDigraphs(s).replace("'", "")

    /** Cities to offer before anything is typed: Uzbekistan's, in list order (Toshkent first). */
    fun suggested(): List<Place> = all.filter { it.country == "Uzbekistan" }.take(10)
        .map { Place(it.names.first(), it.country, it.lat, it.lng, it.tz) }

    /** Shown by its usual name, or by its Russian one when that is what was typed ("Таш" finds Ташкент). */
    fun search(query: String): List<Place> {
        val q = norm(query.trim())
        if (q.isEmpty()) return emptyList()
        return all.mapNotNull { c ->
            val hit = c.names.firstOrNull { norm(it).startsWith(q) } ?: return@mapNotNull null
            Place(if (hit.any { it in 'А'..'я' }) hit else c.names.first(), c.country, c.lat, c.lng, c.tz)
        }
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
