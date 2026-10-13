package so.mindful.prayer

import java.time.ZoneId
import kotlinx.serialization.Serializable

@Serializable
enum class CalcMethod { MWL, ISNA, EGYPTIAN, KARACHI, UMM_AL_QURA, DUBAI, MOONSIGHTING, KUWAIT, QATAR, SINGAPORE }

@Serializable
enum class HighLatRule { MIDDLE_OF_NIGHT, SEVENTH_OF_NIGHT, ANGLE_BASED }

@Serializable
enum class Madhhab { HANAFI, SHAFII }

data class PrayerSettings(
    val latitude: Double,
    val longitude: Double,
    val zone: ZoneId,
    val method: CalcMethod,
    val highLatRule: HighLatRule,
    val madhhab: Madhhab,
)
