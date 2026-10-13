package so.mindful.notes.data

import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.crypto.SecretKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The notes password's key while locked notes are open. It is kept in memory only, and forgotten on "Lock Now" or
 * when the app has been in the background longer than the Note Lock Timeout.
 */
@Singleton
class NoteLockSession @Inject constructor(private val clock: Clock) {
    private val _key = MutableStateFlow<SecretKey?>(null)
    val key: StateFlow<SecretKey?> = _key.asStateFlow()
    private var backgroundSince: Instant? = null

    fun open(key: SecretKey) { _key.value = key }
    fun lock() { _key.value = null }

    fun onBackground() { backgroundSince = clock.instant() }

    fun onForeground(timeoutSec: Int) {
        val since = backgroundSince ?: return
        backgroundSince = null
        if (Duration.between(since, clock.instant()).seconds >= timeoutSec) lock()
    }
}
