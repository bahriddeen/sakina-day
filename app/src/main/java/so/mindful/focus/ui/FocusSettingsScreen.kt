package so.mindful.focus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import so.mindful.R
import so.mindful.focus.FocusSettings
import so.mindful.ui.components.RowDivider
import so.mindful.ui.components.ScreenHeader
import so.mindful.ui.components.SettingsRow
import so.mindful.ui.components.SettingsSection
import so.mindful.ui.components.Stepper
import so.mindful.ui.components.SwitchRow
import so.mindful.ui.theme.Tokens

@Composable
fun FocusSettingsScreen(onBack: () -> Unit, vm: FocusSettingsViewModel = hiltViewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    FocusSettingsContent(settings, onChange = { vm.update(it) }, onBack = onBack)
}

@Composable
fun FocusSettingsContent(settings: FocusSettings?, onChange: ((FocusSettings) -> FocusSettings) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.focus_settings_title), stringResource(R.string.focus_settings_subtitle)) {
            Icon(
                Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), tint = Tokens.Ink,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(6.dp),
            )
        }
        val s = settings ?: return@Column
        val unit = stringResource(R.string.unit_min)
        val min: (Int) -> String = { "$it $unit" }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(so.mindful.ui.components.screenPadding()),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            SettingsSection(stringResource(R.string.focus_settings_durations)) {
                StepRow(stringResource(R.string.focus_mode_focus), s.focusMin, 1..FocusSettings.MAX_MINUTES, min) { v -> onChange { it.copy(focusMin = v) } }
                RowDivider()
                StepRow(stringResource(R.string.focus_mode_short), s.shortBreakMin, 1..FocusSettings.MAX_MINUTES, min) { v -> onChange { it.copy(shortBreakMin = v) } }
                RowDivider()
                StepRow(stringResource(R.string.focus_mode_long), s.longBreakMin, 1..FocusSettings.MAX_MINUTES, min) { v -> onChange { it.copy(longBreakMin = v) } }
            }
            SettingsSection(stringResource(R.string.focus_settings_cycle)) {
                StepRow(
                    stringResource(R.string.focus_settings_rounds), s.roundsUntilLongBreak, 1..FocusSettings.MAX_ROUNDS,
                    supporting = stringResource(R.string.focus_settings_rounds_hint),
                ) { v -> onChange { it.copy(roundsUntilLongBreak = v) } }
                RowDivider()
                StepRow(
                    stringResource(R.string.focus_settings_goal), s.dailyGoal, 1..FocusSettings.MAX_GOAL,
                    supporting = stringResource(R.string.focus_settings_goal_hint),
                ) { v -> onChange { it.copy(dailyGoal = v) } }
                RowDivider()
                SwitchRow(stringResource(R.string.focus_settings_auto_breaks), s.autoStartBreaks, { v -> onChange { it.copy(autoStartBreaks = v) } })
                RowDivider()
                SwitchRow(stringResource(R.string.focus_settings_auto_focus), s.autoStartFocus, { v -> onChange { it.copy(autoStartFocus = v) } })
            }
            SettingsSection(stringResource(R.string.focus_settings_alerts)) {
                SwitchRow(
                    stringResource(R.string.focus_settings_sound), s.sound, { v -> onChange { it.copy(sound = v) } },
                    supporting = stringResource(R.string.focus_settings_sound_hint),
                )
                RowDivider()
                SwitchRow(stringResource(R.string.focus_settings_vibrate), s.vibrate, { v -> onChange { it.copy(vibrate = v) } })
                RowDivider()
                SwitchRow(
                    stringResource(R.string.focus_settings_awake), s.keepScreenOn, { v -> onChange { it.copy(keepScreenOn = v) } },
                    supporting = stringResource(R.string.focus_settings_awake_hint),
                )
            }
        }
    }
}

@Composable
private fun StepRow(
    label: String,
    value: Int,
    range: IntRange,
    format: (Int) -> String = { it.toString() },
    supporting: String? = null,
    onChange: (Int) -> Unit,
) {
    SettingsRow(label, supporting = supporting, trailing = { Stepper(value, range, onChange, format = format) })
}
