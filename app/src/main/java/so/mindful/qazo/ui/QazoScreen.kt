package so.mindful.qazo.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt
import so.mindful.R
import so.mindful.qazo.QazoPrayer
import so.mindful.qazo.data.QazoCount
import so.mindful.qazo.data.QazoEntry
import so.mindful.qazo.data.QazoLogKind
import so.mindful.ui.clock
import so.mindful.ui.components.CircleIconButton
import so.mindful.ui.components.MCard
import so.mindful.ui.components.OutlineButton
import so.mindful.ui.components.PrimaryButton
import so.mindful.ui.components.ProgressRing
import so.mindful.ui.components.ScreenHeader
import so.mindful.ui.components.SectionLabel
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

@Composable
fun qazoPrayerName(p: QazoPrayer): String = stringResource(
    when (p) {
        QazoPrayer.FAJR -> R.string.prayer_fajr
        QazoPrayer.DHUHR -> R.string.prayer_dhuhr
        QazoPrayer.ASR -> R.string.prayer_asr
        QazoPrayer.MAGHRIB -> R.string.prayer_maghrib
        QazoPrayer.ISHA -> R.string.prayer_isha
        QazoPrayer.WITR -> R.string.qazo_witr
    },
)

/** "10 956" with the phone's grouping. */
fun grouped(n: Int): String = NumberFormat.getIntegerInstance().format(n)

@Composable
fun QazoScreen(onBack: () -> Unit, onOpenProfile: () -> Unit, onOpenSettings: () -> Unit, vm: QazoViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val last by vm.lastMadeUp.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val lastName = last?.let { qazoPrayerName(it.second) }
    val madeUpText = stringResource(R.string.qazo_made_up_snack, lastName.orEmpty())
    val undoText = stringResource(R.string.undo)
    LaunchedEffect(last) {
        val (id, _) = last ?: return@LaunchedEffect
        snackbar.currentSnackbarData?.dismiss()
        val result = snackbar.showSnackbar(madeUpText, undoText, withDismissAction = false, duration = androidx.compose.material3.SnackbarDuration.Short)
        if (result == SnackbarResult.ActionPerformed) vm.undo(id) else vm.consumeLastMadeUp()
    }
    Scaffold(containerColor = Tokens.Page, snackbarHost = { SnackbarHost(snackbar) }, contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0)) { pad ->
        Box(Modifier.padding(pad)) {
            QazoContent(
                ui = ui,
                onBack = onBack,
                onOpenProfile = onOpenProfile,
                onOpenSettings = onOpenSettings,
                onStartManual = { vm.startManual() },
                onMadeUp = { vm.madeUp(it) },
                onAddMissed = { p, n -> vm.addMissed(p, n) },
                onSetRemaining = { p, n -> vm.setRemaining(p, n) },
                onUndo = { vm.undo(it) },
            )
        }
    }
}

@Composable
fun QazoContent(
    ui: QazoUi?,
    onBack: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onStartManual: () -> Unit,
    onMadeUp: (QazoPrayer) -> Unit,
    onAddMissed: (QazoPrayer, Int) -> Unit,
    onSetRemaining: (QazoPrayer, Int) -> Unit,
    onUndo: (Long) -> Unit,
) {
    var editing by remember { mutableStateOf<Pair<QazoPrayer, Boolean>?>(null) } // prayer, true = add missed / false = set
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.qazo_title), stringResource(R.string.qazo_subtitle)) {
            if (ui?.state?.started == true) {
                Icon(
                    Icons.Outlined.Tune, stringResource(R.string.cd_settings), tint = Tokens.Ink,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onOpenSettings).padding(6.dp),
                )
            }
            Icon(
                Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), tint = Tokens.Ink,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(6.dp),
            )
        }
        if (ui == null) return@Column
        LazyColumn(contentPadding = so.mindful.ui.components.screenPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!ui.state.started) {
                item { WelcomeCard(onOpenProfile, onStartManual) }
                return@LazyColumn
            }
            item { SummaryCard(ui) }
            item { PrayersCard(ui.state.counts, onMadeUp, onEdit = { editing = it to false }, onAdd = { editing = it to true }) }
            item { WeekCard(ui) }
            if (ui.recent.isNotEmpty()) item { HistoryCard(ui, onUndo) }
            item { AboutEstimateCard(onOpenProfile) }
        }
    }
    editing?.let { (prayer, adding) ->
        val current = ui?.state?.counts?.firstOrNull { it.prayer == prayer }?.remaining ?: 0
        CountDialog(
            title = if (adding) stringResource(R.string.qazo_add_missed_title, qazoPrayerName(prayer)) else stringResource(R.string.qazo_set_count_title, qazoPrayerName(prayer)),
            initial = if (adding) 1 else current,
            onDismiss = { editing = null },
            onConfirm = { n ->
                if (adding) onAddMissed(prayer, n) else onSetRemaining(prayer, n)
                editing = null
            },
        )
    }
}

@Composable
private fun WelcomeCard(onOpenProfile: () -> Unit, onStartManual: () -> Unit) {
    MCard(padding = 22.dp) {
        Text(stringResource(R.string.qazo_greeting), style = Type.Label)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.qazo_welcome_title), style = Type.CardTitle)
        Text(stringResource(R.string.qazo_welcome_body), style = Type.Secondary, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(18.dp))
        PrimaryButton(stringResource(R.string.qazo_welcome_estimate), onClick = onOpenProfile, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        OutlineButton(stringResource(R.string.qazo_welcome_manual), onClick = onStartManual, modifier = Modifier.fillMaxWidth())
        Text(stringResource(R.string.qazo_welcome_private), style = Type.Secondary.copy(fontSize = 12.sp), modifier = Modifier.padding(top = 14.dp))
    }
}

@Composable
private fun SummaryCard(ui: QazoUi) {
    val s = ui.state
    val goal = s.profile.dailyGoal
    MCard(Modifier.animateContentSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(
                progress = ui.progress,
                size = 84.dp,
                stroke = 8.dp,
                center = { Text("${(ui.progress * 100).roundToInt()}%", style = Type.BodyStrong) },
            )
            Column(Modifier.padding(start = 18.dp).weight(1f)) {
                Text(grouped(s.totalRemaining), style = Type.Big.copy(fontSize = 32.sp, fontWeight = FontWeight.Medium))
                Text(stringResource(R.string.qazo_left), style = Type.Secondary)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Stat(stringResource(R.string.qazo_today), "${ui.todayDone}/$goal", Modifier.weight(1f), done = ui.todayDone >= goal)
            Stat(
                stringResource(R.string.qazo_finish),
                ui.finishDate?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) ?: "—",
                Modifier.weight(1.4f),
            )
        }
        Text(
            stringResource(
                when {
                    s.totalRemaining == 0 && s.totalMadeUp > 0 -> R.string.qazo_motivation_done
                    ui.progress >= 0.9f -> R.string.qazo_motivation_almost
                    ui.progress >= 0.5f -> R.string.qazo_motivation_good
                    else -> R.string.qazo_motivation_keep
                },
            ),
            style = Type.Secondary.copy(fontSize = 13.sp),
            modifier = Modifier.padding(top = 14.dp),
        )
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier, done: Boolean = false) {
    Column(modifier.clip(RoundedCornerShape(10.dp)).background(Tokens.Inset).padding(horizontal = 12.dp, vertical = 10.dp)) {
        SectionLabel(label)
        Text(value, style = Type.FiguresStrong.copy(color = if (done) Tokens.Positive else Tokens.Ink), modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun PrayersCard(counts: List<QazoCount>, onMadeUp: (QazoPrayer) -> Unit, onEdit: (QazoPrayer) -> Unit, onAdd: (QazoPrayer) -> Unit) {
    val haptics = LocalHapticFeedback.current
    MCard(padding = 0.dp) {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 6.dp)) {
            SectionLabel(stringResource(R.string.qazo_prayers))
            Text(stringResource(R.string.qazo_prayers_hint), style = Type.Secondary.copy(fontSize = 12.sp), modifier = Modifier.padding(top = 2.dp))
        }
        counts.forEachIndexed { i, c ->
            if (i > 0) HorizontalDivider(color = Tokens.Border, modifier = Modifier.padding(start = 18.dp))
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(qazoPrayerName(c.prayer), style = Type.TaskTitle, modifier = Modifier.weight(1f))
                Text(
                    grouped(c.remaining),
                    style = Type.FiguresStrong,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { onEdit(c.prayer) }.padding(horizontal = 8.dp, vertical = 6.dp),
                )
                Spacer(Modifier.width(8.dp))
                CircleIconButton(Icons.Outlined.Add, stringResource(R.string.qazo_add_missed, qazoPrayerName(c.prayer)), { onAdd(c.prayer) }, size = 36.dp)
                Spacer(Modifier.width(8.dp))
                CircleIconButton(
                    Icons.Outlined.Check, stringResource(R.string.qazo_mark_made_up, qazoPrayerName(c.prayer)),
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        onMadeUp(c.prayer)
                    },
                    size = 42.dp, filled = true, enabled = c.remaining > 0,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun WeekCard(ui: QazoUi) {
    val names = stringArrayResource(R.array.weekdays_min)
    val goal = ui.state.profile.dailyGoal
    val max = maxOf(goal, ui.week.maxOfOrNull { it.second } ?: 0)
    MCard {
        SectionLabel(stringResource(R.string.qazo_week))
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().height(110.dp), verticalAlignment = Alignment.Bottom) {
            for ((day, n) in ui.week) {
                Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    Text(if (n > 0) "$n" else "", style = Type.Label.copy(fontSize = 10.sp, letterSpacing = 0.sp))
                    Box(Modifier.padding(vertical = 4.dp).width(20.dp).weight(1f, fill = false).fillMaxHeight(), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            Modifier.fillMaxWidth().fillMaxHeight((n.toFloat() / max).coerceIn(0.04f, 1f)).clip(RoundedCornerShape(4.dp))
                                .background(
                                    when {
                                        n == 0 -> Tokens.StripFaint
                                        n >= goal -> Tokens.Positive
                                        day == ui.today -> Tokens.Ink
                                        else -> Tokens.StripMid
                                    },
                                ),
                        )
                    }
                    Text(names[day.dayOfWeek.value - 1], style = Type.Secondary.copy(fontSize = 12.sp, color = if (day == ui.today) Tokens.Ink else Tokens.TextSecondary))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.qazo_month_line, ui.monthDone, grouped(ui.state.totalMadeUp)),
            style = Type.Secondary.copy(fontSize = 13.sp),
        )
    }
}

@Composable
private fun HistoryCard(ui: QazoUi, onUndo: (Long) -> Unit) {
    MCard(padding = 0.dp) {
        SectionLabel(stringResource(R.string.qazo_recent), Modifier.padding(start = 18.dp, top = 16.dp, bottom = 6.dp))
        ui.recent.forEachIndexed { i, e ->
            if (i > 0) HorizontalDivider(color = Tokens.Border, modifier = Modifier.padding(start = 18.dp))
            EntryRow(e, ui, onUndo)
        }
    }
}

@Composable
private fun EntryRow(e: QazoEntry, ui: QazoUi, onUndo: (Long) -> Unit) {
    val day = e.at.atZone(ui.zone).toLocalDate()
    val whenText = when (day) {
        ui.today -> stringResource(R.string.qazo_today_at, clock(e.at, ui.zone))
        ui.today.minusDays(1) -> stringResource(R.string.qazo_yesterday_at, clock(e.at, ui.zone))
        else -> day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    }
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                if (e.kind == QazoLogKind.MADE_UP) stringResource(R.string.qazo_entry_made_up, qazoPrayerName(e.prayer))
                else stringResource(R.string.qazo_entry_added, e.count, qazoPrayerName(e.prayer)),
                style = Type.Body.copy(fontSize = 15.sp),
            )
            Text(whenText, style = Type.Secondary.copy(fontSize = 12.sp))
        }
        Icon(
            Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.qazo_undo_entry), tint = Tokens.TextSecondary,
            modifier = Modifier.clip(CircleShape).clickable { onUndo(e.id) }.padding(10.dp).size(18.dp),
        )
    }
}

@Composable
private fun AboutEstimateCard(onOpenProfile: () -> Unit) {
    MCard(Modifier.clip(so.mindful.ui.components.CardShape).clickable(onClick = onOpenProfile)) {
        Text(stringResource(R.string.qazo_about_title), style = Type.BodyStrong.copy(fontSize = 15.sp))
        Text(stringResource(R.string.qazo_about_body), style = Type.Secondary.copy(fontSize = 13.sp), modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun CountDialog(title: String, initial: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    // Starts selected, so typing replaces the number.
    var field by remember { mutableStateOf(TextFieldValue(initial.toString(), selection = TextRange(0, initial.toString().length))) }
    val value = field.text.toIntOrNull()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tokens.Card,
        title = { Text(title, style = Type.CardTitle) },
        text = {
            OutlinedTextField(
                value = field,
                onValueChange = { v -> field = v.copy(text = v.text.filter(Char::isDigit).take(6)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = Type.FiguresStrong.copy(fontSize = 22.sp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Tokens.Ink, cursorColor = Tokens.Ink),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(onClick = { value?.let(onConfirm) }, enabled = value != null) {
                Text(stringResource(R.string.save), style = Type.Body.copy(color = if (value != null) Tokens.Ink else Tokens.Disabled))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), style = Type.Body.copy(color = Tokens.TextSecondary)) } },
    )
}
