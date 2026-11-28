package uz.sakina.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.sakina.R
import uz.sakina.prayer.DuhaReminder
import uz.sakina.prayer.Nafl
import uz.sakina.prayer.TahajjudReminder
import uz.sakina.ui.components.RowDivider
import uz.sakina.ui.components.ScreenHeader
import uz.sakina.ui.components.SettingsSection
import uz.sakina.ui.icons.Cupertino
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

@Composable
fun NaflRemindersScreen(onBack: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val settings = ui?.settings ?: return
    NaflRemindersContent(
        duha = settings.duha,
        tahajjud = settings.tahajjud,
        onBack = onBack,
        onDuha = { choice -> vm.launchUpdate { it.copy(duha = choice) } },
        onTahajjud = { choice -> vm.launchUpdate { it.copy(tahajjud = choice) } },
    )
}

@Composable
fun NaflRemindersContent(
    duha: DuhaReminder,
    tahajjud: TahajjudReminder,
    onBack: () -> Unit,
    onDuha: (DuhaReminder) -> Unit,
    onTahajjud: (TahajjudReminder) -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf<Nafl?>(null) }
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.nafl_title), onBack = onBack)
        LazyColumn(contentPadding = uz.sakina.ui.components.screenPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                SettingsSection(stringResource(R.string.reminders_each_prayer)) {
                    NaflRow(Cupertino.Sunrise, stringResource(R.string.nafl_duha), duhaLabel(duha)) { editing = Nafl.DUHA }
                    RowDivider()
                    NaflRow(Cupertino.MoonStars, stringResource(R.string.nafl_tahajjud), tahajjudLabel(tahajjud)) { editing = Nafl.TAHAJJUD }
                }
            }
            item { Text(stringResource(R.string.nafl_footnote), style = Type.Secondary, modifier = Modifier.padding(horizontal = 4.dp)) }
        }
    }
    when (editing) {
        Nafl.DUHA -> ChoiceSheet(
            title = stringResource(R.string.nafl_duha),
            options = DuhaReminder.entries.map { it to duhaLabel(it) },
            selected = duha,
            onSelect = onDuha,
            onDismiss = { editing = null },
        )
        Nafl.TAHAJJUD -> ChoiceSheet(
            title = stringResource(R.string.nafl_tahajjud),
            options = TahajjudReminder.entries.map { it to tahajjudLabel(it) },
            selected = tahajjud,
            onSelect = onTahajjud,
            onDismiss = { editing = null },
        )
        null -> Unit
    }
}

@Composable
private fun duhaLabel(choice: DuhaReminder): String = when (choice) {
    DuhaReminder.OFF -> stringResource(R.string.reminders_off)
    DuhaReminder.AFTER_SUNRISE_20 -> stringResource(R.string.nafl_after_sunrise, 20)
    DuhaReminder.AFTER_SUNRISE_45 -> stringResource(R.string.nafl_after_sunrise, 45)
    DuhaReminder.AFTER_SUNRISE_60 -> stringResource(R.string.nafl_after_sunrise, 60)
    DuhaReminder.HALFWAY -> stringResource(R.string.nafl_halfway)
}

@Composable
private fun tahajjudLabel(choice: TahajjudReminder): String = when (choice) {
    TahajjudReminder.OFF -> stringResource(R.string.reminders_off)
    TahajjudReminder.BEFORE_FAJR_30 -> stringResource(R.string.nafl_before_fajr, 30)
    TahajjudReminder.BEFORE_FAJR_60 -> stringResource(R.string.nafl_before_fajr, 60)
    TahajjudReminder.BEFORE_FAJR_90 -> stringResource(R.string.nafl_before_fajr, 90)
    TahajjudReminder.LAST_THIRD -> stringResource(R.string.nafl_last_third)
}

@Composable
private fun NaflRow(icon: ImageVector, name: String, choice: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Tokens.Ink, modifier = Modifier.size(22.dp))
        Column(Modifier.padding(start = 14.dp).weight(1f)) {
            Text(name, style = Type.Body)
            Text(choice, style = Type.Secondary)
        }
        Icon(Cupertino.ChevronForward, null, tint = Tokens.TextSecondary, modifier = Modifier.size(14.dp))
    }
}

/** The "When" sheet: one choice from the list, closed with Done. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> ChoiceSheet(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Tokens.Card) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            Text(stringResource(R.string.reminders_sheet_title, title), style = Type.Body.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold))
            Text(
                stringResource(R.string.reminders_when), style = Type.Secondary.copy(fontWeight = FontWeight.Medium),
                modifier = Modifier.padding(top = 16.dp, bottom = 10.dp),
            )
            val shape = RoundedCornerShape(12.dp)
            Column(Modifier.fillMaxWidth().clip(shape).border(1.dp, Tokens.Border, shape)) {
                options.forEachIndexed { i, (value, label) ->
                    if (i > 0) RowDivider()
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { onSelect(value) }.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Radio(value == selected)
                        Text(label, style = Type.Body, modifier = Modifier.padding(start = 14.dp).weight(1f))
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
