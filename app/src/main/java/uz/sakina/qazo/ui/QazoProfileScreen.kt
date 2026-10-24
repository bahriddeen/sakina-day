package uz.sakina.qazo.ui

import uz.sakina.ui.icons.Cupertino
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import uz.sakina.R
import uz.sakina.qazo.Gender
import uz.sakina.qazo.PeriodKind
import uz.sakina.qazo.QazoEstimate
import uz.sakina.qazo.QazoEstimateResult
import uz.sakina.qazo.QazoIssue
import uz.sakina.qazo.QazoNote
import uz.sakina.qazo.QazoPeriod
import uz.sakina.qazo.QazoPrayer
import uz.sakina.qazo.QazoProfile
import uz.sakina.qazo.data.Recalc
import uz.sakina.ui.components.OutlineButton
import uz.sakina.ui.components.PrimaryButton
import uz.sakina.ui.components.RowDivider
import uz.sakina.ui.components.ScreenHeader
import uz.sakina.ui.components.SettingsRow
import uz.sakina.ui.components.Stepper
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

private val DATE = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

/** "Oct 2016". */
private val MONTH = DateTimeFormatter.ofPattern("MMM yyyy")

@Composable
fun QazoProfileScreen(onDone: () -> Unit, vm: QazoProfileViewModel = hiltViewModel()) {
    val draft by vm.draft.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var askRecalc by remember { mutableStateOf(false) }
    val d = draft
    val save = { recalc: Recalc ->
        scope.launch { if (vm.save(recalc) is QazoEstimateResult.Ok) onDone() }
        Unit
    }
    QazoProfileContent(
        draft = d,
        today = today,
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
                Cupertino.ChevronBack, stringResource(R.string.cd_back), tint = Tokens.Ink,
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
            QazoSection(stringResource(R.string.qazo_section_you)) {
                SettingsRow(
                    stringResource(R.string.qazo_birth_date),
                    onClick = { pickBirth = true },
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                p.birthDate?.format(DATE) ?: stringResource(R.string.qazo_choose),
                                style = if (p.birthDate != null) Type.Body.copy(fontWeight = FontWeight.SemiBold) else Type.Body.copy(color = Tokens.TextSecondary),
                            )
                            Icon(Cupertino.ChevronForward, null, tint = Tokens.Label, modifier = Modifier.padding(start = 6.dp).size(18.dp))
                        }
                    },
                )
                RowDivider()
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.qazo_gender), style = Type.Body, modifier = Modifier.weight(1f))
                    Segmented(
                        listOf(Gender.MALE to stringResource(R.string.qazo_male), Gender.FEMALE to stringResource(R.string.qazo_female)),
                        selected = p.gender,
                        onSelect = { g -> onEdit { it.copy(gender = g) } },
                    )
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
            if (p.gender == Gender.FEMALE) {
                QazoSection(stringResource(R.string.qazo_section_women)) {
                    SettingsRow(
                        stringResource(R.string.qazo_avg_hayz),
                        supporting = stringResource(R.string.qazo_avg_hayz_hint),
                        trailing = {
                            Stepper(p.avgHayzDays ?: DEFAULT_HAYZ, QazoProfile.HAYZ_RANGE, { v -> onEdit { it.copy(avgHayzDays = v) } })
                        },
                    )
                    RowDivider()
                    PeriodList(d.periods, PeriodKind.NIFAS, onRemovePeriod)
                    QazoAddRow(stringResource(R.string.qazo_add_nifas), stringResource(R.string.qazo_nifas_hint)) { pickRange = PeriodKind.NIFAS }
                    RowDivider()
                    PeriodList(d.periods, PeriodKind.HAYZ, onRemovePeriod)
                    QazoAddRow(stringResource(R.string.qazo_add_hayz), stringResource(R.string.qazo_hayz_hint)) { pickRange = PeriodKind.HAYZ }
                }
            }
            QazoSection(stringResource(R.string.qazo_section_prayed)) {
                PeriodList(d.periods, PeriodKind.PRAYED, onRemovePeriod)
                QazoAddRow(stringResource(R.string.qazo_add_prayed), stringResource(R.string.qazo_prayed_hint)) { pickRange = PeriodKind.PRAYED }
            }
            QazoSection(stringResource(R.string.qazo_estimate)) { EstimateCard(p, result) }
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
        QazoRangeSheet(
            title = stringResource(
                when (kind) {
                    PeriodKind.PRAYED -> R.string.qazo_add_prayed
                    PeriodKind.HAYZ -> R.string.qazo_add_hayz
                    PeriodKind.NIFAS -> R.string.qazo_add_nifas
                },
            ),
            max = today,
            min = draft?.profile?.birthDate,
            onDismiss = { pickRange = null },
            onSave = { start, end -> onAddPeriod(kind, start, end) },
        )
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
                Cupertino.Xmark, stringResource(R.string.delete), tint = Tokens.TextSecondary,
                modifier = Modifier.clip(CircleShape).clickable { onRemove(period) }.padding(10.dp).size(18.dp),
            )
        }
    }
}

/** Every line of the estimate, the prayers it counts and the notes; or what's still missing; then a reminder that it is an estimate. */
@Composable
private fun EstimateCard(p: QazoProfile, result: QazoEstimateResult) {
    Column(Modifier.padding(16.dp)) {
        when (result) {
            is QazoEstimateResult.Invalid -> Missing(result.issues)
            is QazoEstimateResult.Ok -> Breakdown(p, result.estimate)
        }
        androidx.compose.material3.HorizontalDivider(color = Tokens.Border, modifier = Modifier.padding(vertical = 10.dp))
        Text(stringResource(R.string.qazo_disclaimer), style = Type.Secondary.copy(fontSize = 12.sp))
    }
}

/** "Add these to see your estimate:" and a list of what's missing; a wrong value is said in a sentence, in red. */
@Composable
private fun Missing(issues: Set<QazoIssue>) {
    val missing = issues.mapNotNull {
        when (it) {
            QazoIssue.MISSING_BIRTH_DATE -> R.string.qazo_need_birth
            QazoIssue.MISSING_GENDER -> R.string.qazo_need_gender
            QazoIssue.MISSING_AGES -> R.string.qazo_need_ages
            else -> null
        }
    }
    if (missing.isNotEmpty()) {
        Text(stringResource(R.string.qazo_estimate_needs), style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium))
        for (res in missing) {
            Text("•  " + stringResource(res), style = Type.Body.copy(fontSize = 15.sp), modifier = Modifier.padding(top = 4.dp, start = 2.dp))
        }
    }
    for (issue in issues) {
        val res = when (issue) {
            QazoIssue.BIRTH_DATE_IN_FUTURE -> R.string.qazo_issue_birth_future
            QazoIssue.PUBERTY_AGE_OUT_OF_RANGE -> R.string.qazo_issue_puberty
            QazoIssue.START_BEFORE_PUBERTY -> R.string.qazo_issue_start
            else -> continue
        }
        Text("• " + stringResource(res), style = Type.Body.copy(fontSize = 14.sp, color = Tokens.Danger), modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun Breakdown(p: QazoProfile, e: QazoEstimate) {
    val untilToday = QazoNote.COUNTED_UNTIL_TODAY in e.notes
    Line(stringResource(R.string.qazo_line_from), p.pubertyAge?.let { stringResource(R.string.qazo_line_age, e.from.format(MONTH), it) } ?: e.from.format(MONTH))
    Line(
        stringResource(if (untilToday) R.string.qazo_line_until_today else R.string.qazo_line_until),
        p.startAge?.takeUnless { untilToday }?.let { stringResource(R.string.qazo_line_age, e.until.format(MONTH), it) } ?: e.until.format(MONTH),
    )
    Line(stringResource(R.string.qazo_line_days), grouped(e.days))
    if (e.prayedDays > 0) Line(stringResource(R.string.qazo_line_prayed), "− " + grouped(e.prayedDays))
    if (e.datedHayzNifasDays > 0) Line(stringResource(R.string.qazo_line_dated), "− " + grouped(e.datedHayzNifasDays))
    if (e.averageHayzDays > 0) {
        val perMonth = (p.avgHayzDays ?: 0).coerceIn(QazoProfile.HAYZ_RANGE)
        Line(stringResource(R.string.qazo_line_average, perMonth), "− " + grouped(e.averageHayzDays))
    }
    androidx.compose.material3.HorizontalDivider(color = Tokens.Border, modifier = Modifier.padding(vertical = 8.dp))
    Line(stringResource(R.string.qazo_line_per_prayer), grouped(e.perPrayer))
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.qazo_line_total, e.prayers.size), style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
        Text(grouped(e.total), style = Type.FiguresStrong.copy(fontSize = 28.sp, fontWeight = FontWeight.SemiBold))
    }
    Text(
        stringResource(if (QazoPrayer.WITR in e.prayers) R.string.qazo_counted_witr else R.string.qazo_counted_no_witr),
        style = Type.Secondary.copy(fontSize = 12.sp),
        modifier = Modifier.padding(top = 6.dp),
    )
    for (note in e.notes) {
        Text("• " + noteText(note), style = Type.Secondary.copy(fontSize = 12.sp, color = Tokens.Danger), modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun Line(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = Type.Body.copy(fontSize = 14.sp), modifier = Modifier.weight(1f))
        Text(value, style = Type.Figures.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
    }
}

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
