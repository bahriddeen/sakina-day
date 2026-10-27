package uz.sakina.ui.settings

import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import uz.sakina.data.settings.LocationMode
import uz.sakina.data.settings.SettingsRepository

/** The phone's current timezone (a seam so tests can pretend to travel). */
fun interface ZoneSource {
    fun current(): ZoneId
}

/**
 * Whether the phone's timezone [phone] is the saved location's [saved]. Android puts every phone in Uzbekistan on
 * Asia/Tashkent (it retired Asia/Samarkand, the same clock since 1991), while the city list keeps Asia/Samarkand for
 * the west of the country.
 */
fun sameZone(phone: String, saved: String): Boolean = canonicalZone(phone) == canonicalZone(saved)

private fun canonicalZone(id: String) = if (id == "Asia/Samarkand") "Asia/Tashkent" else id

enum class TravelResult { NO_CHANGE, UPDATED, NEEDS_ATTENTION }

/**
 * When the phone's timezone no longer matches the saved location: in GPS mode, re-locate and update city,
 * coordinates and timezone; with a manually chosen city (or no GPS fix) leave it to the user.
 */
@Singleton
class TravelUpdater @Inject constructor(
    private val settings: SettingsRepository,
    private val location: LocationProvider,
    private val zone: ZoneSource,
) {
    suspend fun refreshIfZoneChanged(): TravelResult {
        val s = settings.current()
        val phone = zone.current().id
        if (sameZone(phone, s.timezone)) return TravelResult.NO_CHANGE
        if (s.locationMode != LocationMode.GPS) return TravelResult.NEEDS_ATTENTION
        val place = location.current() ?: return TravelResult.NEEDS_ATTENTION
        settings.update {
            it.copy(
                city = place.city,
                country = place.country,
                latitude = place.lat,
                longitude = place.lng,
                timezone = place.timezone ?: phone,
                locationMode = LocationMode.GPS,
            )
        }
        return TravelResult.UPDATED
    }
}
