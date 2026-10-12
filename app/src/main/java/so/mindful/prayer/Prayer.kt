package so.mindful.prayer

import kotlinx.serialization.Serializable

@Serializable
enum class Prayer {
    FAJR, SUNRISE, DHUHR, ASR, MAGHRIB, ISHA;

    val isSalah: Boolean get() = this != SUNRISE

    companion object {
        /** Salah order within one Islamic day, which runs Maghrib to Maghrib. */
        val DAY_ORDER: List<Prayer> = listOf(MAGHRIB, ISHA, FAJR, DHUHR, ASR)
    }
}
