package uz.sakina.ui.settings

import uz.sakina.ui.icons.Cupertino
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.sakina.R
import uz.sakina.data.settings.AdhanSound
import uz.sakina.data.settings.ReminderMode
import uz.sakina.data.settings.ReminderPref
import uz.sakina.prayer.Prayer
import uz.sakina.ui.components.DropdownRow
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

@Composable
fun PrayerRemindersContent(
    reminders: Map<Prayer, ReminderPref>,
    onBack: () -> Unit,
    onChange: (Prayer, (ReminderPref) -> ReminderPref) -> Unit,
) {
    val whenOptions = listOf(-1 to stringResource(R.string.reminders_off), 0 to stringResource(R.string.reminders_on_time)) +
        LEADS.map { it to stringResource(R.string.reminders_before, it) }
    val soundOptions = listOf(
        AdhanSound.ADHAN1 to stringResource(R.string.reminders_adhan1_short),
        AdhanSound.ADHAN2 to stringResource(R.string.reminders_adhan2_short),
        AdhanSound.VIBRATE to stringResource(R.string.reminders_vibrate_short),
    )
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.reminders_title), stringResource(R.string.reminders_subtitle)) {
            Icon(Cupertino.ChevronBack, null, tint = Tokens.Ink, modifier = Modifier.clickable(onClick = onBack).padding(6.dp))
        }
        LazyColumn(contentPadding = uz.sakina.ui.components.screenPadding(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            for (p in Prayer.DAY_ORDER) {
                val r = reminders[p] ?: ReminderPref()
                val whenValue = when (r.mode) { ReminderMode.OFF -> -1; ReminderMode.ON_TIME -> 0; ReminderMode.LEAD -> r.leadMin }
                item(key = p) {
                    SettingsSection(prayerName(p)) {
                        DropdownRow(
                            label = stringResource(R.string.reminders_remind_me),
                            selected = whenValue,
                            options = whenOptions,
                            onSelect = { v ->
                                onChange(p) {
                                    when (v) {
                                        -1 -> it.copy(mode = ReminderMode.OFF)
                                        0 -> it.copy(mode = ReminderMode.ON_TIME)
                                        else -> it.copy(mode = ReminderMode.LEAD, leadMin = v)
                                    }
                                }
                            },
                            icon = Cupertino.Bell,
                        )
                        if (r.mode != ReminderMode.OFF) {
                            RowDivider()
                            DropdownRow(
                                label = stringResource(R.string.reminders_how),
                                selected = r.sound,
                                options = soundOptions,
                                onSelect = { s -> onChange(p) { it.copy(sound = s) } },
                                icon = Cupertino.MusicNote,
                            )
                        }
                    }
                }
            }
            item { Text(stringResource(R.string.reminders_footnote), style = Type.Secondary, modifier = Modifier.padding(horizontal = 4.dp)) }
        }
    }
}
