package so.mindful.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import so.mindful.R
import so.mindful.data.settings.SettingsRepository

/** The short chime played when a task, habit day or prayer is marked done. */
fun interface DoneSound {
    fun play()

    companion object {
        val None = DoneSound {}
    }
}

/**
 * Plays `res/raw/task_done` through a [SoundPool] as a UI sound, so it is quiet in silent and vibrate modes.
 * Follows the "Completion sound" setting.
 */
@Singleton
class SoundPoolDoneSound @Inject constructor(
    @ApplicationContext context: Context,
    settings: SettingsRepository,
) : DoneSound {
    private val pool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    @Volatile private var enabled = true
    @Volatile private var loaded = false
    @Volatile private var pending = false
    private val soundId: Int

    init {
        // A tap right after launch, before decoding finishes, still plays once it is ready.
        pool.setOnLoadCompleteListener { p, id, status ->
            if (status != 0) return@setOnLoadCompleteListener
            loaded = true
            if (pending) {
                pending = false
                p.play(id, VOLUME, VOLUME, 1, 0, 1f)
            }
        }
        soundId = pool.load(context, R.raw.task_done, 1)
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            settings.settings.map { it.completionSound }.distinctUntilChanged().collect { enabled = it }
        }
    }

    override fun play() {
        if (!enabled) return
        if (loaded) pool.play(soundId, VOLUME, VOLUME, 1, 0, 1f) else pending = true
    }

    private companion object {
        const val VOLUME = 0.8f
    }
}
