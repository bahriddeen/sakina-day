package uz.sakina.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.annotation.RawRes
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import uz.sakina.R
import uz.sakina.data.settings.SettingsRepository

/** The app's short UI sounds, one per kind of action. */
enum class UiSound(@param:RawRes val res: Int) {
    /** A task, habit day, prayer or qazo prayer marked done. */
    DONE(R.raw.sound_done),
    /** A task, habit or book added. */
    ADD(R.raw.sound_add),
    /** An existing task or book saved after editing. */
    EDIT(R.raw.sound_edit),
    /** A task, habit or book deleted. */
    REMOVE(R.raw.sound_remove),
    /** A Pomodoro session started or resumed. */
    SESSION_START(R.raw.sound_session_start),
    /** A Pomodoro session ended by hand (Reset or Skip). */
    SESSION_END(R.raw.sound_session_end),
    /** Something couldn't be done: nothing to add, a bad backup file, no location. */
    ERROR(R.raw.sound_error),
}

fun interface UiSounds {
    fun play(sound: UiSound)

    companion object {
        val None = UiSounds {}
    }
}

/**
 * Plays [UiSound]s through a [SoundPool] as UI sounds, so they are quiet in silent and vibrate modes.
 * Follows the "Sounds" setting (stored as `completionSound`).
 */
@Singleton
class SoundPoolUiSounds @Inject constructor(
    @ApplicationContext context: Context,
    settings: SettingsRepository,
) : UiSounds {
    private val pool = SoundPool.Builder()
        .setMaxStreams(3)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    @Volatile private var enabled = true
    private val loaded = ConcurrentHashMap.newKeySet<Int>()
    private val pending = ConcurrentHashMap.newKeySet<Int>()
    private val ids: Map<UiSound, Int>

    init {
        // A tap right after launch, before decoding finishes, still plays once its sound is ready.
        pool.setOnLoadCompleteListener { p, id, status ->
            if (status != 0) return@setOnLoadCompleteListener
            loaded += id
            if (pending.remove(id)) p.play(id, VOLUME, VOLUME, 1, 0, 1f)
        }
        ids = UiSound.entries.associateWith { pool.load(context, it.res, 1) }
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            settings.settings.map { it.completionSound }.distinctUntilChanged().collect { enabled = it }
        }
    }

    override fun play(sound: UiSound) {
        if (!enabled) return
        val id = ids.getValue(sound)
        if (id in loaded) pool.play(id, VOLUME, VOLUME, 1, 0, 1f) else pending += id
    }

    private companion object {
        const val VOLUME = 1f
    }
}
