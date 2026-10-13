package so.mindful.qazo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import so.mindful.R
import so.mindful.qazo.QazoProfile
import so.mindful.qazo.data.QazoReminder
import so.mindful.qazo.data.QazoState
import so.mindful.ui.clock
import so.mindful.ui.components.DangerButton
import so.mindful.ui.components.RowDivider
import so.mindful.ui.components.ScreenHeader
import so.mindful.ui.components.SettingsRow
import so.mindful.ui.components.SettingsSection
import so.mindful.ui.components.Stepper
import so.mindful.ui.components.SwitchRow
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

@Composable
fun QazoSettingsScreen(onBack: () -> Unit, onOpenProfile: () -> Unit, vm: QazoSettingsViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val reminders by vm.reminderList.collectAsStateWithLifecycle()
    QazoSettingsContent(
        state = state,
        reminders = reminders,
        onBack = onBack,
        onOpenProfile = onOpenProfile,
        onGoal = { vm.setGoal(it) },
        onWitr = { vm.setIncludeWitr(it) },
        onAddReminder = { vm.addReminder(it) },
        onToggleReminder = { id, on -> vm.setReminderEnabled(id, on) },
        onDeleteReminder = { vm.deleteReminder(it) },
        onReset = { vm.reset(); onBack() },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QazoSettingsContent(
    state: QazoState?,
    reminders: List<QazoReminder>,
    onBack: () -> Unit,
    onOpenProfile: () -> Unit,
    onGoal: (Int) -> Unit,
    onWitr: (Boolean) -> Unit,
    onAddReminder: (Int) -> Unit,
    onToggleReminder: (Long, Boolean) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onReset: () -> Unit,
) {
    var pickTime by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.qazo_settings_title), stringResource(R.string.qazo_title)) {
            Icon(
                Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), tint = Tokens.Ink,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(6.dp),
            )
        }
        val s = state ?: return@Column
        Column(Modifier.verticalScroll(rememberScrollState()).padding(so.mindful.ui.components.screenPadding()), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            SettingsSection(stringResource(R.string.qazo_daily_goal)) {
                SettingsRow(
                    stringResource(R.string.qazo_daily_goal),
                    supporting = stringResource(R.string.qazo_daily_goal_hint),
                    trailing = { Stepper(s.profile.dailyGoal, QazoProfile.GOAL_RANGE, onGoal) },
                )
                RowDivider()
                SwitchRow(stringResource(R.string.qazo_include_witr), s.profile.includeWitr, onWitr, supporting = stringResource(R.string.qazo_include_witr_hint))
            }
            SettingsSection(stringResource(R.string.qazo_reminders)) {
                if (reminders.isEmpty()) {
                    Text(stringResource(R.string.qazo_reminders_empty), style = Type.Secondary, modifier = Modifier.padding(16.dp))
                }
                reminders.forEachIndexed { i, r ->
                    if (i > 0) RowDivider()
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(clock(r.minuteOfDay), style = Type.FiguresStrong.copy(fontSize = 20.sp), modifier = Modifier.weight(1f))
                        Switch(
                            checked = r.enabled,
                            onCheckedChange = { onToggleReminder(r.id, it) },
                            colors = so.mindful.ui.components.mindfulSwitchColors(),
                        )
                        Icon(
                            Icons.Outlined.Close, stringResource(R.string.delete), tint = Tokens.TextSecondary,
                            modifier = Modifier.clip(CircleShape).clickable { onDeleteReminder(r.id) }.padding(10.dp).size(18.dp),
                        )
                    }
                }
                RowDivider()
                SettingsRow("+ " + stringResource(R.string.qazo_add_reminder), supporting = stringResource(R.string.qazo_reminders_hint), onClick = { pickTime = true }, trailing = {})
            }
            SettingsSection(stringResource(R.string.qazo_section_you)) {
                SettingsRow(stringResource(R.string.qazo_profile_title), supporting = stringResource(R.string.qazo_profile_row_hint), onClick = onOpenProfile)
            }
            DangerButton(stringResource(R.string.qazo_reset), onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth())
        }
    }
    if (pickTime) {
        val time = rememberTimePickerState(initialHour = 21, initialMinute = 0, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            containerColor = Tokens.Card,
            text = {
                TimePicker(
                    time,
                    colors = TimePickerDefaults.colors(
                        selectorColor = Tokens.Selected,
                        timeSelectorSelectedContainerColor = Tokens.Inset,
                        clockDialColor = Tokens.Inset,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = { onAddReminder(time.hour * 60 + time.minute); pickTime = false }) { Text(stringResource(R.string.save), style = Type.Body) }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text(stringResource(R.string.cancel), style = Type.Body.copy(color = Tokens.TextSecondary)) } },
        )
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = Tokens.Card,
            title = { Text(stringResource(R.string.qazo_reset_title), style = Type.CardTitle) },
            text = { Text(stringResource(R.string.qazo_reset_body), style = Type.Secondary) },
            confirmButton = { TextButton(onClick = { confirmReset = false; onReset() }) { Text(stringResource(R.string.delete), style = Type.Body.copy(color = Tokens.Danger)) } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.cancel), style = Type.Body.copy(color = Tokens.TextSecondary)) } },
        )
    }
}
