package so.mindful.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NotificationsNone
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
import so.mindful.R
import so.mindful.data.settings.AdhanSound
import so.mindful.data.settings.ReminderMode
import so.mindful.data.settings.ReminderPref
import so.mindful.prayer.Prayer
import so.mindful.ui.components.DropdownRow
import so.mindful.ui.components.RowDivider
import so.mindful.ui.components.ScreenHeader
import so.mindful.ui.components.SettingsSection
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
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = Tokens.Ink, modifier = Modifier.clickable(onClick = onBack).padding(6.dp))
        }
        LazyColumn(contentPadding = so.mindful.ui.components.screenPadding(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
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
                            icon = Icons.Outlined.NotificationsNone,
                        )
                        if (r.mode != ReminderMode.OFF) {
                            RowDivider()
                            DropdownRow(
                                label = stringResource(R.string.reminders_how),
                                selected = r.sound,
                                options = soundOptions,
                                onSelect = { s -> onChange(p) { it.copy(sound = s) } },
                                icon = Icons.Outlined.MusicNote,
                            )
                        }
                    }
                }
            }
            item { Text(stringResource(R.string.reminders_footnote), style = Type.Secondary, modifier = Modifier.padding(horizontal = 4.dp)) }
        }
    }
}
