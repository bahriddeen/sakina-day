package so.mindful.qazo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.launch
import so.mindful.R
import so.mindful.qazo.Gender
import so.mindful.qazo.PeriodKind
import so.mindful.qazo.QazoEstimate
import so.mindful.qazo.QazoEstimateResult
import so.mindful.qazo.QazoIssue
import so.mindful.qazo.QazoNote
import so.mindful.qazo.QazoPeriod
import so.mindful.qazo.QazoProfile
import so.mindful.qazo.data.Recalc
import so.mindful.ui.components.MCard
import so.mindful.ui.components.OutlineButton
import so.mindful.ui.components.Pill
import so.mindful.ui.components.PrimaryButton
import so.mindful.ui.components.RowDivider
import so.mindful.ui.components.ScreenHeader
import so.mindful.ui.components.SectionLabel
import so.mindful.ui.components.SettingsRow
import so.mindful.ui.components.SettingsSection
import so.mindful.ui.components.Stepper
import so.mindful.ui.components.SwitchRow
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

private val DATE = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

@Composable
fun QazoProfileScreen(onDone: () -> Unit, vm: QazoProfileViewModel = hiltViewModel()) {
    val draft by vm.draft.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var askRecalc by remember { mutableStateOf(false) }
    val d = draft
    val save = { recalc: Recalc ->
        scope.launch { if (vm.save(recalc) is QazoEstimateResult.Ok) onDone() }
        Unit
    }
    QazoProfileContent(
        draft = d,
        today = vm.today,
        onBack = onDone,
        onEdit = vm::edit,
        onAddPeriod = vm::addPeriod,
        onRemovePeriod = vm::removePeriod,
        onSave = { if (vm.started) askRecalc = true else save(Recalc.KEEP_PROGRESS) },
    )
    if (askRecalc) {
        RecalcDialog(onDismiss = { askRecalc = false }, onChoose = { askRecalc = false; save(it) })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QazoProfileContent(
    draft: QazoProfileDraft?,
    today: LocalDate,
    onBack: () -> Unit,
    onEdit: ((QazoProfile) -> QazoProfile) -> Unit,
    onAddPeriod: (PeriodKind, LocalDate, LocalDate) -> Unit,
    onRemovePeriod: (QazoPeriod) -> Unit,
    onSave: () -> Unit,
) {
    var pickBirth by remember { mutableStateOf(false) }
    var pickRange by remember { mutableStateOf<PeriodKind?>(null) }
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.qazo_profile_title), stringResource(R.string.qazo_profile_subtitle)) {
            Icon(
                Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), tint = Tokens.Ink,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(6.dp),
            )
        }
        val d = draft ?: return@Column
        val p = d.profile
        val result = d.estimate(today)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            SettingsSection(stringResource(R.string.qazo_section_you)) {
                SettingsRow(
                    stringResource(R.string.qazo_birth_date),
                    value = p.birthDate?.format(DATE) ?: stringResource(R.string.qazo_choose),
                    onClick = { pickBirth = true },
                )
                RowDivider()
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.qazo_gender), style = Type.Body, modifier = Modifier.weight(1f))
                    Pill(stringResource(R.string.qazo_male), p.gender == Gender.MALE, { onEdit { it.copy(gender = Gender.MALE) } })
                    Spacer(Modifier.size(8.dp))
                    Pill(stringResource(R.string.qazo_female), p.gender == Gender.FEMALE, { onEdit { it.copy(gender = Gender.FEMALE) } })
                }
                RowDivider()
                SettingsRow(
                    stringResource(R.string.qazo_puberty_age),
                    supporting = stringResource(R.string.qazo_puberty_hint),
                    trailing = {
                        Stepper(p.pubertyAge ?: DEFAULT_PUBERTY, QazoProfile.PUBERTY_RANGE, { v -> onEdit { it.copy(pubertyAge = v) } })
                    },
                )
                RowDivider()
                SettingsRow(
                    stringResource(R.string.qazo_start_age),
                    supporting = stringResource(R.string.qazo_start_age_hint),
                    trailing = {
                        val min = p.pubertyAge ?: DEFAULT_PUBERTY
                        Stepper(p.startAge ?: min, min..MAX_AGE, { v -> onEdit { it.copy(startAge = v, pubertyAge = it.pubertyAge ?: DEFAULT_PUBERTY) } })
                    },
                )
            }
            SettingsSection(stringResource(R.string.qazo_section_prayers)) {
                SwitchRow(
                    stringResource(R.string.qazo_include_witr), p.includeWitr, { v -> onEdit { it.copy(includeWitr = v) } },
                    supporting = stringResource(R.string.qazo_include_witr_hint),
                )
            }
            if (p.gender == Gender.FEMALE) {
                SettingsSection(stringResource(R.string.qazo_section_women)) {
                    SettingsRow(
                        stringResource(R.string.qazo_avg_hayz),
                        supporting = stringResource(R.string.qazo_avg_hayz_hint),
                        trailing = {
                            Stepper(p.avgHayzDays ?: DEFAULT_HAYZ, QazoProfile.HAYZ_RANGE, { v -> onEdit { it.copy(avgHayzDays = v) } })
                        },
                    )
                    RowDivider()
                    PeriodList(d.periods, PeriodKind.NIFAS, onRemovePeriod)
                    AddRow(stringResource(R.string.qazo_add_nifas), stringResource(R.string.qazo_nifas_hint)) { pickRange = PeriodKind.NIFAS }
                    RowDivider()
                    PeriodList(d.periods, PeriodKind.HAYZ, onRemovePeriod)
                    AddRow(stringResource(R.string.qazo_add_hayz), stringResource(R.string.qazo_hayz_hint)) { pickRange = PeriodKind.HAYZ }
                }
            }
            SettingsSection(stringResource(R.string.qazo_section_prayed)) {
                PeriodList(d.periods, PeriodKind.PRAYED, onRemovePeriod)
                AddRow(stringResource(R.string.qazo_add_prayed), stringResource(R.string.qazo_prayed_hint)) { pickRange = PeriodKind.PRAYED }
            }
            EstimateCard(result)
        }
        Column(Modifier.background(Tokens.Card).navigationBarsPadding().imePadding().padding(16.dp)) {
            PrimaryButton(
                stringResource(R.string.qazo_save_estimate),
                onClick = onSave,
                enabled = result is QazoEstimateResult.Ok,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (pickBirth) {
        val initial = (draft?.profile?.birthDate ?: today.minusYears(25)).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { pickBirth = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms -> onEdit { it.copy(birthDate = utcDate(ms)) } }
                    pickBirth = false
                }) { Text(stringResource(R.string.save), style = Type.Body) }
            },
            dismissButton = { TextButton(onClick = { pickBirth = false }) { Text(stringResource(R.string.cancel), style = Type.Body.copy(color = Tokens.TextSecondary)) } },
        ) { DatePicker(state) }
    }
    pickRange?.let { kind ->
        val state = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { pickRange = null },
            confirmButton = {
                val start = state.selectedStartDateMillis
                TextButton(
                    onClick = {
                        if (start != null) onAddPeriod(kind, utcDate(start), utcDate(state.selectedEndDateMillis ?: start))
                        pickRange = null
                    },
                    enabled = start != null,
                ) { Text(stringResource(R.string.save), style = Type.Body) }
            },
            dismissButton = { TextButton(onClick = { pickRange = null }) { Text(stringResource(R.string.cancel), style = Type.Body.copy(color = Tokens.TextSecondary)) } },
        ) { DateRangePicker(state, modifier = Modifier.height(520.dp)) }
    }
}

private fun utcDate(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()

private const val DEFAULT_PUBERTY = 15
private const val DEFAULT_HAYZ = 7
private const val MAX_AGE = 100

@Composable
private fun PeriodList(periods: List<QazoPeriod>, kind: PeriodKind, onRemove: (QazoPeriod) -> Unit) {
    for (period in periods.filter { it.kind == kind }) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${period.start.format(DATE)} – ${period.end.format(DATE)}", style = Type.Body.copy(fontSize = 15.sp))
                Text(pluralStringResource(R.plurals.qazo_days, period.days, period.days), style = Type.Secondary.copy(fontSize = 12.sp))
            }
            Icon(
                Icons.Outlined.Close, stringResource(R.string.delete), tint = Tokens.TextSecondary,
                modifier = Modifier.clip(CircleShape).clickable { onRemove(period) }.padding(10.dp).size(18.dp),
            )
        }
    }
}

@Composable
private fun AddRow(label: String, hint: String, onClick: () -> Unit) {
    SettingsRow("+ $label", supporting = hint, onClick = onClick, trailing = {})
}

/** Every line of the estimate, then the notes and a reminder that it is an estimate. */
@Composable
private fun EstimateCard(result: QazoEstimateResult) {
    MCard {
        SectionLabel(stringResource(R.string.qazo_estimate))
        Spacer(Modifier.height(10.dp))
        when (result) {
            is QazoEstimateResult.Invalid -> for (issue in result.issues) {
                Text("• " + issueText(issue), style = Type.Body.copy(fontSize = 14.sp, color = Tokens.Danger), modifier = Modifier.padding(vertical = 2.dp))
            }
            is QazoEstimateResult.Ok -> Breakdown(result.estimate)
        }
        Text(
            stringResource(R.string.qazo_disclaimer),
            style = Type.Secondary.copy(fontSize = 12.sp),
            modifier = Modifier.padding(top = 14.dp),
        )
    }
}

@Composable
private fun Breakdown(e: QazoEstimate) {
    Line(stringResource(R.string.qazo_line_days, e.from.format(DATE), e.until.format(DATE)), grouped(e.days))
    if (e.prayedDays > 0) Line(stringResource(R.string.qazo_line_prayed), "−" + grouped(e.prayedDays))
    if (e.datedHayzNifasDays > 0) Line(stringResource(R.string.qazo_line_dated), "−" + grouped(e.datedHayzNifasDays))
    if (e.averageHayzDays > 0) Line(stringResource(R.string.qazo_line_average), "−" + grouped(e.averageHayzDays))
    androidx.compose.material3.HorizontalDivider(color = Tokens.Border, modifier = Modifier.padding(vertical = 8.dp))
    Line(stringResource(R.string.qazo_line_per_prayer), grouped(e.perPrayer), strong = true)
    Line(stringResource(R.string.qazo_line_total, e.prayers.size), grouped(e.total), strong = true)
    for (note in e.notes) {
        Text("• " + noteText(note), style = Type.Secondary.copy(fontSize = 12.sp, color = Tokens.Danger), modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun Line(label: String, value: String, strong: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = Type.Body.copy(fontSize = 14.sp, fontWeight = if (strong) FontWeight.Medium else FontWeight.Normal), modifier = Modifier.weight(1f))
        Text(value, style = if (strong) Type.FiguresStrong else Type.Figures.copy(fontSize = 15.sp))
    }
}

@Composable
private fun issueText(issue: QazoIssue): String = stringResource(
    when (issue) {
        QazoIssue.MISSING_BIRTH_DATE -> R.string.qazo_issue_birth
        QazoIssue.MISSING_GENDER -> R.string.qazo_issue_gender
        QazoIssue.MISSING_AGES -> R.string.qazo_issue_ages
        QazoIssue.BIRTH_DATE_IN_FUTURE -> R.string.qazo_issue_birth_future
        QazoIssue.PUBERTY_AGE_OUT_OF_RANGE -> R.string.qazo_issue_puberty
        QazoIssue.START_BEFORE_PUBERTY -> R.string.qazo_issue_start
    },
)

@Composable
private fun noteText(note: QazoNote): String = stringResource(
    when (note) {
        QazoNote.COUNTED_UNTIL_TODAY -> R.string.qazo_note_until_today
        QazoNote.HAYZ_AVERAGE_NOT_SET -> R.string.qazo_note_hayz_unset
        QazoNote.HAYZ_AVERAGE_CLAMPED -> R.string.qazo_note_hayz_clamped
        QazoNote.HAYZ_PERIOD_TOO_SHORT -> R.string.qazo_note_hayz_short
        QazoNote.HAYZ_PERIOD_CLAMPED -> R.string.qazo_note_hayz_long
        QazoNote.NIFAS_CLAMPED -> R.string.qazo_note_nifas
    },
)

@Composable
private fun RecalcDialog(onDismiss: () -> Unit, onChoose: (Recalc) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tokens.Card,
        title = { Text(stringResource(R.string.qazo_recalc_title), style = Type.CardTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.qazo_recalc_body), style = Type.Secondary)
                PrimaryButton(stringResource(R.string.qazo_recalc_keep_progress), { onChoose(Recalc.KEEP_PROGRESS) }, Modifier.fillMaxWidth())
                OutlineButton(stringResource(R.string.qazo_recalc_full), { onChoose(Recalc.FULL) }, Modifier.fillMaxWidth())
                OutlineButton(stringResource(R.string.qazo_recalc_none), { onChoose(Recalc.KEEP_COUNTS) }, Modifier.fillMaxWidth())
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), style = Type.Body.copy(color = Tokens.TextSecondary)) } },
    )
}
