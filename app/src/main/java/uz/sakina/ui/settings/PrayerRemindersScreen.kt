package uz.sakina.ui.settings

import uz.sakina.ui.icons.Cupertino
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.remember
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import uz.sakina.sound.SoundPreview
import kotlinx.coroutines.launch
import uz.sakina.R
import uz.sakina.data.settings.AdhanSound
import uz.sakina.data.settings.ReminderMode
import uz.sakina.data.settings.ReminderPref
import uz.sakina.prayer.Prayer
import uz.sakina.ui.components.RowDivider
import uz.sakina.ui.components.ScreenHeader
import uz.sakina.ui.components.SettingsSection
import uz.sakina.ui.prayerName
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

@Composable
fun PrayerRemindersScreen(onBack: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    PrayerRemindersContent(
        reminders = ui?.settings?.reminders ?: return,
        onBack = onBack,
        onChange = { p, t -> scope.launch { vm.setReminder(p, t) } },
    )
}

/** "When" choices: off, on time, or N minutes before, encoded as -1 / 0 / N. */
private val LEADS = listOf(5, 10, 15, 20, 30)

/** The same glyphs the prayer dial on Today uses. */
private fun prayerGlyph(p: Prayer): ImageVector = when (p) {
    Prayer.FAJR -> Cupertino.SunHaze
    Prayer.SUNRISE -> Cupertino.Sunrise
    Prayer.DHUHR -> Cupertino.SunMax
    Prayer.ASR -> Cupertino.SunMin
    Prayer.MAGHRIB -> Cupertino.Sunset
    Prayer.ISHA -> Cupertino.Moon
}

private fun whenCode(r: ReminderPref) = when (r.mode) { ReminderMode.OFF -> -1; ReminderMode.ON_TIME -> 0; ReminderMode.LEAD -> r.leadMin }

@Composable
fun PrayerRemindersContent(
    reminders: Map<Prayer, ReminderPref>,
    onBack: () -> Unit,
    onChange: (Prayer, (ReminderPref) -> ReminderPref) -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf<Prayer?>(null) }
    val soundOptions = listOf(
        AdhanSound.ADHAN1 to stringResource(R.string.reminders_adhan1_short),
        AdhanSound.ADHAN2 to stringResource(R.string.reminders_adhan2_short),
        // Reciters, played in full (AdhanRecordings).
        AdhanSound.ABDULBASIT_ABDUSSAMAD to stringResource(R.string.reminders_reciter_abdulbasit_abdussamad),
        AdhanSound.AHMAD_AL_NUFAIS to stringResource(R.string.reminders_reciter_ahmad_al_nufais),
        AdhanSound.AHMAD_AL_NUFAIS_2 to stringResource(R.string.reminders_reciter_ahmad_al_nufais_2),
        AdhanSound.AKNAZAR_MARATULY to stringResource(R.string.reminders_reciter_aknazar_maratuly),
        AdhanSound.ALI_AHMED_MULLA to stringResource(R.string.reminders_reciter_ali_ahmed_mulla),
        AdhanSound.BAUBEK_BERDIGALIULY to stringResource(R.string.reminders_reciter_baubek_berdigaliuly),
        AdhanSound.MANSOOR_ZAHRANI to stringResource(R.string.reminders_reciter_mansoor_zahrani),
        AdhanSound.MISHARI_RASHID to stringResource(R.string.reminders_reciter_mishari_rashid),
        AdhanSound.MUSTAFA_ISMAIL to stringResource(R.string.reminders_reciter_mustafa_ismail),
        AdhanSound.MUSTAFA_OZCAN to stringResource(R.string.reminders_reciter_mustafa_ozcan),
        AdhanSound.NASSER_AL_QATAMI to stringResource(R.string.reminders_reciter_nasser_al_qatami),
        AdhanSound.RAAD_AL_KURDI to stringResource(R.string.reminders_reciter_raad_al_kurdi),
        AdhanSound.SAIDMUKHAMMED_NYGMAT to stringResource(R.string.reminders_reciter_saidmukhammed_nygmat),
        AdhanSound.VIBRATE to stringResource(R.string.reminders_vibrate_short),
        AdhanSound.PHONE to stringResource(R.string.reminders_phone_short),
    )
    // Each sound can be heard before it is picked; nothing keeps playing once the sheet closes or the app is left.
    val context = LocalContext.current
    val preview = remember { SoundPreview(context) }
    DisposableEffect(Unit) { onDispose { preview.stop() } }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { preview.stop() }
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.settings_prayer_reminders), onBack = onBack)
        LazyColumn(contentPadding = uz.sakina.ui.components.screenPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                SettingsSection(stringResource(R.string.reminders_each_prayer)) {
                    Prayer.DAY_ORDER.forEachIndexed { i, p ->
                        if (i > 0) RowDivider()
                        val r = reminders[p] ?: ReminderPref()
                        PrayerRow(p, summary(r, soundOptions)) { editing = p }
                    }
                }
            }
            item { Text(stringResource(R.string.reminders_footnote), style = Type.Secondary, modifier = Modifier.padding(horizontal = 4.dp)) }
        }
    }
    editing?.let { p ->
        ReminderSheet(
            prayer = p,
            pref = reminders[p] ?: ReminderPref(),
            soundOptions = soundOptions,
            preview = preview,
            onChange = { f -> onChange(p, f) },
            onDismiss = { preview.stop(); editing = null },
        )
    }
}

/** "10 min before · Adhan, Qassas", or just "Off". */
@Composable
private fun summary(r: ReminderPref, sounds: List<Pair<AdhanSound, String>>): String {
    val whenText = when (r.mode) {
        ReminderMode.OFF -> return stringResource(R.string.reminders_off)
        ReminderMode.ON_TIME -> stringResource(R.string.reminders_on_time)
        ReminderMode.LEAD -> stringResource(R.string.reminders_before, r.leadMin)
    }
    return whenText + " · " + sounds.first { it.first == r.sound }.second
}

@Composable
private fun PrayerRow(prayer: Prayer, summary: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(prayerGlyph(prayer), null, tint = Tokens.Ink, modifier = Modifier.size(22.dp))
        Column(Modifier.padding(start = 14.dp).weight(1f)) {
            Text(prayerName(prayer), style = Type.Body)
            Text(summary, style = Type.Secondary)
        }
        Icon(Cupertino.ChevronForward, null, tint = Tokens.TextSecondary, modifier = Modifier.size(14.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ReminderSheet(
    prayer: Prayer,
    pref: ReminderPref,
    soundOptions: List<Pair<AdhanSound, String>>,
    preview: SoundPreview,
    onChange: ((ReminderPref) -> ReminderPref) -> Unit,
    onDismiss: () -> Unit,
) {
    val whenOptions = listOf(-1 to stringResource(R.string.reminders_off), 0 to stringResource(R.string.reminders_on_time)) +
        LEADS.map { it to if (it <= 10) stringResource(R.string.reminders_before, it) else it.toString() }
    val current = whenCode(pref)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Tokens.Card) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            Text(stringResource(R.string.reminders_sheet_title, prayerName(prayer)), style = Type.Body.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold))
            SheetLabel(stringResource(R.string.reminders_when), Modifier.padding(top = 16.dp, bottom = 10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((v, label) in whenOptions) {
                    Chip(label, selected = v == current) {
                        onChange {
                            when (v) {
                                -1 -> it.copy(mode = ReminderMode.OFF)
                                0 -> it.copy(mode = ReminderMode.ON_TIME)
                                else -> it.copy(mode = ReminderMode.LEAD, leadMin = v)
                            }
                        }
                    }
                }
            }
            if (pref.mode != ReminderMode.OFF) {
                SheetLabel(stringResource(R.string.reminders_sound), Modifier.padding(top = 20.dp, bottom = 10.dp))
                val shape = RoundedCornerShape(12.dp)
                Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, Tokens.Border, shape)) {
                    soundOptions.forEachIndexed { i, (sound, label) ->
                        if (i > 0) RowDivider()
                        Row(
                            Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { onChange { it.copy(sound = sound) } }
                                .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Radio(sound == pref.sound)
                            Text(label, style = Type.Body, modifier = Modifier.padding(start = 14.dp).weight(1f))
                            PlayButton(playing = preview.playing == sound, label = label) { preview.toggle(sound, prayer) }
                        }
                    }
                }
            }
            Box(
                Modifier.padding(top = 24.dp).fillMaxWidth().height(52.dp).clip(CircleShape).background(Tokens.Selected)
                    .clickable(role = Role.Button, onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.reminders_done), style = Type.Body.copy(color = Tokens.OnSelected, fontWeight = FontWeight.SemiBold)) }
        }
    }
}

/** Plays the sound (or the vibration) once; tapping it again while it plays stops it. */
@Composable
private fun PlayButton(playing: Boolean, label: String, onClick: () -> Unit) {
    val description = if (playing) stringResource(R.string.reminders_stop) else stringResource(R.string.reminders_play, label)
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(32.dp).clip(CircleShape).background(if (playing) Tokens.Selected else Tokens.Inset),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (playing) Cupertino.PauseFill else Cupertino.PlayFill, description,
                tint = if (playing) Tokens.OnSelected else Tokens.Ink, modifier = Modifier.size(14.dp),
            )
        }
    }
}

@Composable
private fun SheetLabel(text: String, modifier: Modifier = Modifier) =
    Text(text, style = Type.Secondary.copy(fontWeight = FontWeight.Medium), modifier = modifier)

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        style = Type.Body.copy(fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, color = if (selected) Tokens.OnSelected else Tokens.Ink),
        modifier = Modifier.clip(CircleShape)
            .background(if (selected) Tokens.Selected else Color.Transparent)
            .border(1.dp, if (selected) Tokens.Selected else Tokens.PillBorder, CircleShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    )
}

@Composable
internal fun Radio(selected: Boolean) {
    Box(
        Modifier.size(22.dp).clip(CircleShape)
            .background(if (selected) Tokens.Selected else Color.Transparent)
            .border(1.5.dp, if (selected) Tokens.Selected else Tokens.TextSecondary, CircleShape),
        contentAlignment = Alignment.Center,
    ) { if (selected) Box(Modifier.size(8.dp).clip(CircleShape).background(Tokens.OnSelected)) }
}
