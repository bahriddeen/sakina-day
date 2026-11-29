package uz.sakina.alarm

import java.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import uz.sakina.util.InstantSerializer

/** What a prayer alarm follows. LAST_THIRD: the start of the last third of the night. Stored by name: never rename one. */
@Serializable enum class AlarmAnchor { FAJR, SUNRISE, DHUHR, ASR, MAGHRIB, ISHA, LAST_THIRD }

@Serializable
sealed interface AlarmTime {
    /** A time on the phone's clock. */
    @Serializable @SerialName("fixed")
    data class Fixed(val minuteOfDay: Int) : AlarmTime

    /** [offsetMin] minutes from the prayer's time in the saved city, negative for before. */
    @Serializable @SerialName("prayer")
    data class AtPrayer(val anchor: AlarmAnchor, val offsetMin: Int) : AlarmTime
}

@Serializable enum class MathLevel { EASY, MEDIUM, HARD }
@Serializable enum class ShakeStrength { GENTLE, NORMAL, STRONG }

/** One thing to do before a hard alarm stops. The names are stored in databases, backups and the copy: never rename one. */
@Serializable
sealed interface AlarmTask {
    @Serializable @SerialName("math")
    data class Math(val level: MathLevel = MathLevel.MEDIUM, val count: Int = 3) : AlarmTask

    @Serializable @SerialName("shake")
    data class Shake(val count: Int = 30, val strength: ShakeStrength = ShakeStrength.NORMAL) : AlarmTask

    /** Any one of these saved codes. */
    @Serializable @SerialName("code")
    data class Code(val codeIds: List<Long> = emptyList()) : AlarmTask

    @Serializable @SerialName("steps")
    data class Steps(val count: Int = 20) : AlarmTask

    /** A [size] × [size] board. */
    @Serializable @SerialName("memory")
    data class Memory(val size: Int = 4, val rounds: Int = 2) : AlarmTask

    @Serializable @SerialName("typing")
    data class Typing(val phrase: String, val times: Int = 1) : AlarmTask

    fun sanitized(): AlarmTask = when (this) {
        is Math -> copy(count = count.coerceIn(1, 10))
        is Shake -> copy(count = count.coerceIn(10, 200))
        is Code -> copy(codeIds = codeIds.distinct())
        is Steps -> copy(count = count.coerceIn(10, 100))
        is Memory -> copy(size = size.coerceIn(3, 5), rounds = rounds.coerceIn(1, 5))
        is Typing -> copy(phrase = phrase.take(AlarmLimits.PHRASE), times = times.coerceIn(1, 5))
    }
}

object AlarmLimits {
    const val TASKS = 3
    const val ALARMS = 50
    const val CODES = 50
    const val PHRASE = 80
    const val LABEL = 60
    const val OFFSET = 120
    val SNOOZE_MIN = 1..15
    val SNOOZE_LIMIT = 1..3
    val WAY_OUT = 4..10
    val VOLUME = 10..100
    /** Minutes until "Are you up?"; 0 is off. */
    val CHECK_MIN = listOf(0, 3, 5, 10)
    val RISE_SEC = listOf(0, 30, 60, 300)
}

/**
 * One alarm. [days] are ISO weekdays (1 = Monday); none means it rings once and switches itself off. For a prayer
 * alarm they are the days of the prayer, so a last third that starts on Sunday night counts as Monday's. [since] is
 * when it was last saved or switched on: it never rings for a time before that. [snoozeLimit] applies to hard alarms only.
 */
@Serializable
data class Alarm(
    val id: Long = 0,
    val enabled: Boolean = true,
    val time: AlarmTime,
    val days: Set<Int> = emptySet(),
    val label: String = "",
    val sound: String = DEFAULT_SOUND,
    val snooze: Boolean = true,
    val snoozeMin: Int = 9,
    val snoozeLimit: Int = 1,
    val hard: Boolean = false,
    val tasks: List<AlarmTask> = emptyList(),
    val checkMin: Int = 5,
    val wayOut: Int = 6,
    val volume: Int = 80,
    val riseSec: Int = 30,
    val vibrate: Boolean = true,
    @Serializable(with = InstantSerializer::class) val since: Instant = Instant.EPOCH,
) {
    val repeats: Boolean get() = days.isNotEmpty()

    /** Hard and with something to do: the only alarms that need more than a swipe. */
    val isHard: Boolean get() = hard && tasks.isNotEmpty()

    /** Brought within the limits, for values only a backup file or an older version could bring. */
    fun sanitized(): Alarm = copy(
        time = when (time) {
            is AlarmTime.Fixed -> AlarmTime.Fixed(time.minuteOfDay.coerceIn(0, 24 * 60 - 1))
            is AlarmTime.AtPrayer -> time.copy(offsetMin = time.offsetMin.coerceIn(-AlarmLimits.OFFSET, AlarmLimits.OFFSET))
        },
        days = days.filter { it in 1..7 }.toSet(),
        label = label.take(AlarmLimits.LABEL),
        snoozeMin = snoozeMin.coerceIn(AlarmLimits.SNOOZE_MIN),
        snoozeLimit = snoozeLimit.coerceIn(AlarmLimits.SNOOZE_LIMIT),
        tasks = tasks.take(AlarmLimits.TASKS).map { it.sanitized() },
        checkMin = checkMin.takeIf { it in AlarmLimits.CHECK_MIN } ?: 5,
        wayOut = wayOut.coerceIn(AlarmLimits.WAY_OUT),
        volume = volume.coerceIn(AlarmLimits.VOLUME),
        riseSec = riseSec.takeIf { it in AlarmLimits.RISE_SEC } ?: 30,
    )

    companion object {
        const val DEFAULT_SOUND = "tone:dawn"
    }
}
