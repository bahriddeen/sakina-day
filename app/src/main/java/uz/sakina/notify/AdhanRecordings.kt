package uz.sakina.notify

import android.app.NotificationManager
import android.media.AudioManager
import androidx.annotation.RawRes
import uz.sakina.R
import uz.sakina.data.settings.AdhanSound
import uz.sakina.prayer.Prayer

/**
 * Reciters' adhans, extracted from the Sajda app for personal use only (`docs/licenses/sajda-adhans.txt`). A
 * notification channel's sound gets cut off, so these play in full from [AdhanPlayerService] instead; Qassas and
 * Yarrahi stay their channels' sounds. Fajr takes the reciter's Fajr version when there is one.
 */
object AdhanRecordings {
    private val usual: Map<AdhanSound, Int> = mapOf(
        AdhanSound.ABDULBASIT_ABDUSSAMAD to R.raw.adhan_full_abdulbasit_abdussamad,
        AdhanSound.AHMAD_AL_NUFAIS to R.raw.adhan_full_ahmad_al_nufais,
        AdhanSound.AHMAD_AL_NUFAIS_2 to R.raw.adhan_full_ahmad_al_nufais_2,
        AdhanSound.AKNAZAR_MARATULY to R.raw.adhan_full_aknazar_maratuly,
        AdhanSound.ALI_AHMED_MULLA to R.raw.adhan_full_ali_ahmed_mulla,
        AdhanSound.BAUBEK_BERDIGALIULY to R.raw.adhan_full_baubek_berdigaliuly,
        AdhanSound.MANSOOR_ZAHRANI to R.raw.adhan_full_mansoor_zahrani,
        AdhanSound.MISHARI_RASHID to R.raw.adhan_full_mishari_rashid,
        AdhanSound.MUSTAFA_ISMAIL to R.raw.adhan_full_mustafa_ismail,
        AdhanSound.MUSTAFA_OZCAN to R.raw.adhan_full_mustafa_ozcan,
        AdhanSound.NASSER_AL_QATAMI to R.raw.adhan_full_nasser_al_qatami,
        AdhanSound.RAAD_AL_KURDI to R.raw.adhan_full_raad_al_kurdi,
        AdhanSound.SAIDMUKHAMMED_NYGMAT to R.raw.adhan_full_saidmukhammed_nygmat,
    )

    private val fajr: Map<AdhanSound, Int> = mapOf(
        AdhanSound.AKNAZAR_MARATULY to R.raw.adhan_fajr_aknazar_maratuly,
        AdhanSound.BAUBEK_BERDIGALIULY to R.raw.adhan_fajr_baubek_berdigaliuly,
        AdhanSound.MANSOOR_ZAHRANI to R.raw.adhan_fajr_mansoor_zahrani,
        AdhanSound.MISHARI_RASHID to R.raw.adhan_fajr_mishari_rashid,
    )

    fun isRecited(sound: AdhanSound): Boolean = sound in usual

    /** The recording [sound] plays for [prayer]; null for the channel sounds (Qassas, Yarrahi, vibrate, phone). */
    @RawRes
    fun forPrayer(sound: AdhanSound, prayer: Prayer): Int? = (if (prayer == Prayer.FAJR) fajr[sound] else null) ?: usual[sound]

    /** Silent and vibrate mode keep a reciter quiet, and so does Do Not Disturb (any filter but "all"). */
    fun mayPlayAloud(ringerMode: Int, interruptionFilter: Int): Boolean =
        ringerMode == AudioManager.RINGER_MODE_NORMAL &&
            (interruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL || interruptionFilter == NotificationManager.INTERRUPTION_FILTER_UNKNOWN)
}
