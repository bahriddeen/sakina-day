package so.mindful.notes.data

import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether locked notes are open: after the phone's screen lock confirmed the owner, until "Lock Now" or until the
 * app has been in the background longer than the Note Lock Timeout. Kept in memory only.
 */
@Singleton
class NoteLockSession @Inject constructor(private val clock: Clock) {
    private val _open = MutableStateFlow(false)
    val open: StateFlow<Boolean> = _open.asStateFlow()
    private var backgroundSince: Instant? = null

    fun unlock() { _open.value = true }
    fun lock() { _open.value = false }

    fun onBackground() { backgroundSince = clock.instant() }

    fun onForeground(timeoutSec: Int) {
        val since = backgroundSince ?: return
        backgroundSince = null
        if (Duration.between(since, clock.instant()).seconds >= timeoutSec) lock()
    }
}
