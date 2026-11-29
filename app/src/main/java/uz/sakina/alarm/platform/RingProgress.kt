package uz.sakina.alarm.platform

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Whether someone is working on a task: the sound is quiet while they are, and full again after twenty seconds without
 * progress. Times are the phone's uptime in milliseconds.
 */
@Singleton
class RingProgress @Inject constructor() {
    @Volatile private var open = false
    @Volatile private var last: Long? = null

    /** The ringing page is on the screen, so the notification needn't pop up over it. */
    @Volatile var pageVisible = false

    /** A new ring: the first page opened starts its twenty seconds. */
    fun reset() {
        open = false
        last = null
    }

    /** A task page is on the screen. Opening it again isn't progress. */
    fun opened(now: Long) {
        open = true
        if (last == null) last = now
    }

    fun closed() { open = false }

    fun made(now: Long) { if (open) last = now }

    fun quiet(now: Long): Boolean = open && last.let { it != null && now - it < QUIET_MS }

    private companion object {
        const val QUIET_MS = 20_000L
    }
}
