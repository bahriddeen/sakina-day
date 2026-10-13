package so.mindful.prayer

import kotlinx.serialization.Serializable

@Serializable
enum class Prayer {
    FAJR, SUNRISE, DHUHR, ASR, MAGHRIB, ISHA;

    val isSalah: Boolean get() = this != SUNRISE

    companion object {
        /** Salah order within one calendar day. */
        val DAY_ORDER: List<Prayer> = listOf(FAJR, DHUHR, ASR, MAGHRIB, ISHA)
    }
}
