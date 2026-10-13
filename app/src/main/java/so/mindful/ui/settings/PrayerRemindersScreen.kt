package so.mindful.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import so.mindful.R
import so.mindful.data.settings.AdhanSound
import so.mindful.data.settings.ReminderMode
import so.mindful.data.settings.ReminderPref
import so.mindful.prayer.Prayer
import so.mindful.ui.components.MCard
import so.mindful.ui.components.Pill
import so.mindful.ui.components.ScreenHeader
import so.mindful.ui.components.SectionLabel
import so.mindful.ui.prayerName
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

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

@Composable
private fun soundShort(s: AdhanSound) = stringResource(
    when (s) {
        AdhanSound.ADHAN1 -> R.string.reminders_adhan1_short
        AdhanSound.ADHAN2 -> R.string.reminders_adhan2_short
        AdhanSound.VIBRATE -> R.string.reminders_vibrate_short
    },
)

@Composable
private fun soundName(s: AdhanSound) = stringResource(
    when (s) {
        AdhanSound.ADHAN1 -> R.string.reminders_adhan1
        AdhanSound.ADHAN2 -> R.string.reminders_adhan2
        AdhanSound.VIBRATE -> R.string.reminders_vibrate
    },
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrayerRemindersContent(
    reminders: Map<Prayer, ReminderPref>,
    onBack: () -> Unit,
    onChange: (Prayer, (ReminderPref) -> ReminderPref) -> Unit,
) {
    var open by remember { mutableStateOf<Prayer?>(null) }
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.reminders_title), stringResource(R.string.reminders_subtitle)) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = Tokens.Ink, modifier = Modifier.clickable(onClick = onBack).padding(6.dp))
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (p in listOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)) {
                val r = reminders[p] ?: ReminderPref()
                item(key = p) {
                    MCard(Modifier.clickable { open = if (open == p) null else p }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(prayerName(p), style = Type.CardTitle.copy(fontWeight = FontWeight.Normal))
                                val summary = when (r.mode) {
                                    ReminderMode.OFF -> stringResource(R.string.reminders_off)
                                    ReminderMode.ON_TIME -> stringResource(R.string.reminders_on_time) + " · " + soundShort(r.sound)
                                    ReminderMode.LEAD -> soundShort(r.sound) + stringResource(R.string.reminders_summary_lead, r.leadMin)
                                }
                                Text(summary, style = Type.Mono)
                            }
                            Icon(if (open == p) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown, null, tint = Tokens.TextSecondary)
                        }
                        if (open == p) {
                            SectionLabel(stringResource(R.string.reminders_remind_me), Modifier.padding(top = 14.dp, bottom = 6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Pill(stringResource(R.string.reminders_off), r.mode == ReminderMode.OFF, { onChange(p) { it.copy(mode = ReminderMode.OFF) } })
                                Pill(stringResource(R.string.reminders_on_time), r.mode == ReminderMode.ON_TIME, { onChange(p) { it.copy(mode = ReminderMode.ON_TIME) } })
                                for (m in listOf(5, 10, 15, 20, 30)) {
                                    Pill(stringResource(R.string.reminders_lead_option, m), r.mode == ReminderMode.LEAD && r.leadMin == m, { onChange(p) { it.copy(mode = ReminderMode.LEAD, leadMin = m) } })
                                }
                            }
                            if (r.mode != ReminderMode.OFF) {
                                SectionLabel(stringResource(R.string.reminders_how), Modifier.padding(top = 14.dp, bottom = 6.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for (s in AdhanSound.entries) Pill(soundName(s), r.sound == s, { onChange(p) { it.copy(sound = s) } }, Modifier.fillMaxWidth())
                                }
                                Text(
                                    if (r.mode == ReminderMode.ON_TIME) stringResource(R.string.reminders_note_on_time, prayerName(p))
                                    else stringResource(R.string.reminders_note_lead, r.leadMin, prayerName(p)),
                                    style = Type.Secondary,
                                    modifier = Modifier.padding(top = 10.dp),
                                )
                            }
                        }
                    }
                }
            }
            item { Text(stringResource(R.string.reminders_footnote), style = Type.Secondary, modifier = Modifier.padding(4.dp)) }
        }
    }
}
