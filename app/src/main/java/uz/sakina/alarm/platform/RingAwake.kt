package uz.sakina.alarm.platform

import android.content.Context
import android.os.PowerManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps the processor going while an alarm rings. Android does so only until the alarm's broadcast is over, and the
 * player only while it plays: with the screen off the phone could fall asleep before the sound starts, or while a call
 * holds it back. Held for two minutes at a time, so nothing can keep the phone awake for long after a service that died.
 */
@Singleton
class RingAwake @Inject constructor(@ApplicationContext context: Context) {
    private val lock: PowerManager.WakeLock = context.getSystemService(PowerManager::class.java)
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sakina:alarm").apply { setReferenceCounted(false) }

    val held: Boolean get() = lock.isHeld

    /** From now on, or for two minutes more. */
    fun hold() = lock.acquire(HOLD_MS)

    fun release() {
        if (lock.isHeld) lock.release()
    }

    private companion object {
        const val HOLD_MS = 120_000L
    }
}
