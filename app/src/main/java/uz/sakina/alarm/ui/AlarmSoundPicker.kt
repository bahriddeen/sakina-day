package uz.sakina.alarm.ui

import android.content.Context
import android.media.RingtoneManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uz.sakina.R
import uz.sakina.alarm.AlarmAnchor
import uz.sakina.alarm.platform.AlarmSounds
import uz.sakina.alarm.platform.RingPlayer
import uz.sakina.data.settings.AdhanSound
import uz.sakina.ui.icons.Cupertino

/** A sound and what it is called. */
data class SoundItem(val key: String, val name: String)

/** The phone's alarm sounds, read off the main thread; none when the phone won't say. */
private suspend fun phoneSounds(context: Context): List<SoundItem> = withContext(Dispatchers.IO) {
    runCatching {
        val manager = RingtoneManager(context).apply { setType(RingtoneManager.TYPE_ALARM) }
        val cursor = manager.cursor // the manager's own: it closes it
        buildList {
            while (cursor.moveToNext()) {
                val name = cursor.getString(RingtoneManager.TITLE_COLUMN_INDEX) ?: continue
                add(SoundItem(AlarmSounds.phone(manager.getRingtoneUri(cursor.position)), name))
            }
        }
    }.getOrDefault(emptyList())
}

@Composable
fun rememberPhoneSounds(): List<SoundItem> {
    val context = LocalContext.current
    return produceState(emptyList<SoundItem>()) { value = phoneSounds(context) }.value
}

@Composable
fun soundName(key: String, phone: List<SoundItem>): String = when {
    key == AlarmSounds.NONE -> stringResource(R.string.alarm_sound_none)
    key == AlarmSounds.PHONE_DEFAULT -> stringResource(R.string.alarm_sound_phone_default)
    key.startsWith("phone:") -> phone.firstOrNull { it.key == key }?.name ?: stringResource(R.string.alarm_sound_phone_other)
    key == "tone:bell" -> stringResource(R.string.alarm_tone_bell)
    key == "tone:pulse" -> stringResource(R.string.alarm_tone_pulse)
    else -> AlarmSounds.adhans.firstOrNull { AlarmSounds.adhan(it) == key }?.let { adhanName(it) } ?: stringResource(R.string.alarm_tone_dawn)
}

@Composable
fun adhanName(sound: AdhanSound): String = stringResource(
    when (sound) {
        AdhanSound.ADHAN1 -> R.string.reminders_adhan1_short
        AdhanSound.ADHAN2 -> R.string.reminders_adhan2_short
        AdhanSound.ABDULBASIT_ABDUSSAMAD -> R.string.reminders_reciter_abdulbasit_abdussamad
        AdhanSound.AHMAD_AL_NUFAIS -> R.string.reminders_reciter_ahmad_al_nufais
        AdhanSound.AHMAD_AL_NUFAIS_2 -> R.string.reminders_reciter_ahmad_al_nufais_2
        AdhanSound.AKNAZAR_MARATULY -> R.string.reminders_reciter_aknazar_maratuly
        AdhanSound.ALI_AHMED_MULLA -> R.string.reminders_reciter_ali_ahmed_mulla
        AdhanSound.BAUBEK_BERDIGALIULY -> R.string.reminders_reciter_baubek_berdigaliuly
        AdhanSound.MANSOOR_ZAHRANI -> R.string.reminders_reciter_mansoor_zahrani
        AdhanSound.MISHARI_RASHID -> R.string.reminders_reciter_mishari_rashid
        AdhanSound.MUSTAFA_ISMAIL -> R.string.reminders_reciter_mustafa_ismail
        AdhanSound.MUSTAFA_OZCAN -> R.string.reminders_reciter_mustafa_ozcan
        AdhanSound.NASSER_AL_QATAMI -> R.string.reminders_reciter_nasser_al_qatami
        AdhanSound.RAAD_AL_KURDI -> R.string.reminders_reciter_raad_al_kurdi
        AdhanSound.SAIDMUKHAMMED_NYGMAT -> R.string.reminders_reciter_saidmukhammed_nygmat
        AdhanSound.VIBRATE -> R.string.reminders_vibrate_short
        AdhanSound.PHONE -> R.string.reminders_phone_short
    },
)

/** Plays one sound at a time, on the alarm channel at the phone's alarm volume. */
class SoundTrial(private val context: Context) {
    private val player = RingPlayer(context)
    var playing by mutableStateOf<String?>(null)
        private set

    fun toggle(key: String, anchor: AlarmAnchor?) {
        val again = playing == key
        stop()
        if (again) return
        playing = key
        player.start(AlarmSounds.uris(context, key, anchor), vibrate = false)
    }

    fun stop() {
        player.stop()
        playing = null
    }
}

@Composable
fun AlarmSoundPage(selected: String, anchor: AlarmAnchor?, onSelect: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val trial = remember { SoundTrial(context) }
    DisposableEffect(Unit) { onDispose { trial.stop() } }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { trial.stop() }
    AlarmSoundContent(selected, rememberPhoneSounds(), trial.playing, onPlay = { trial.toggle(it, anchor) }, onSelect = { trial.stop(); onSelect(it) }, onBack = onBack)
}

@Composable
fun AlarmSoundContent(selected: String, phone: List<SoundItem>, playing: String?, onPlay: (String) -> Unit, onSelect: (String) -> Unit, onBack: () -> Unit) {
    val tones = AlarmSounds.tones.map { SoundItem(it, soundName(it, emptyList())) }
    val adhans = AlarmSounds.adhans.map { SoundItem(AlarmSounds.adhan(it), adhanName(it)) }
    val phones = listOf(SoundItem(AlarmSounds.PHONE_DEFAULT, stringResource(R.string.alarm_sound_phone_default))) + phone
    val none = listOf(SoundItem(AlarmSounds.NONE, stringResource(R.string.alarm_sound_none_text)))
    val groups = listOf(
        stringResource(R.string.alarm_sounds_own) to tones, stringResource(R.string.alarm_sounds_adhan) to adhans,
        stringResource(R.string.alarm_sounds_phone) to phones, "" to none,
    )
    Column(Modifier.fillMaxSize().background(AlarmColors.Page)) {
        AlarmTopBar(stringResource(R.string.alarm_sound), left = { AlarmBarIcon(Cupertino.ChevronBack, stringResource(R.string.cd_back), onClick = onBack) })
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding()) {
            for ((title, sounds) in groups) {
                item { AlarmHeader(title) }
                items(sounds, key = { it.key }) { s ->
                    val i = sounds.indexOf(s)
                    Column(Modifier.padding(horizontal = 16.dp).clip(slice(i, sounds.size)).background(AlarmColors.Card)) {
                        AlarmCheckRow(s.name, s.key == selected, onClick = { onSelect(s.key) }) {
                            val on = playing == s.key
                            val label = stringResource(if (on) R.string.alarm_stop_cd else R.string.alarm_play_cd, s.name)
                            Box(Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button) { onPlay(s.key) }, contentAlignment = Alignment.Center) {
                                Icon(if (on) Cupertino.PauseFill else Cupertino.PlayFill, label, tint = AlarmColors.Accent, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (i < sounds.lastIndex) AlarmSeparator()
                    }
                }
            }
            item { Gap(24) }
        }
    }
}

/** The corners of row [i] of [n] in a group drawn row by row. */
internal fun slice(i: Int, n: Int) = androidx.compose.foundation.shape.RoundedCornerShape(
    topStart = if (i == 0) 14.dp else 0.dp, topEnd = if (i == 0) 14.dp else 0.dp,
    bottomStart = if (i == n - 1) 14.dp else 0.dp, bottomEnd = if (i == n - 1) 14.dp else 0.dp,
)
