package uz.sakina.qazo.ui

import androidx.compose.foundation.layout.navigationBarsPadding
import uz.sakina.ui.components.AppSnackbarHost
import uz.sakina.ui.icons.Cupertino
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.launch
import uz.sakina.ui.components.DialogPillButton
import uz.sakina.ui.components.DialogTextButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.NumberFormat
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt
import uz.sakina.R
import uz.sakina.qazo.QazoPrayer
import uz.sakina.qazo.data.QazoCount
import uz.sakina.qazo.data.QazoEntry
import uz.sakina.qazo.data.QazoLogKind
import uz.sakina.ui.clock
import uz.sakina.ui.components.CircleIconButton
import uz.sakina.ui.components.MCard
import uz.sakina.ui.components.OutlineButton
import uz.sakina.ui.components.PrimaryButton
import uz.sakina.ui.components.ProgressRing
import uz.sakina.ui.components.ScreenHeader
import uz.sakina.ui.components.SectionLabel
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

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
    Scaffold(containerColor = Tokens.Page, snackbarHost = { AppSnackbarHost(snackbar, Modifier.navigationBarsPadding()) }, contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0)) { pad ->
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
    var editing by remember { mutableStateOf<QazoPrayer?>(null) }
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.qazo_title), stringResource(R.string.qazo_subtitle)) {
            if (ui?.state?.started == true) {
                Icon(
                    Cupertino.SliderHorizontal3, stringResource(R.string.cd_settings), tint = Tokens.Ink,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onOpenSettings).padding(6.dp),
                )
            }
            Icon(
                Cupertino.ChevronBack, stringResource(R.string.cd_back), tint = Tokens.Ink,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(6.dp),
            )
        }
        if (ui == null) return@Column
        LazyColumn(contentPadding = uz.sakina.ui.components.screenPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!ui.state.started) {
                item { WelcomeCard(onOpenProfile, onStartManual) }
                return@LazyColumn
            }
            item { SummaryCard(ui) }
            item { PrayersCard(ui.state.counts, onMadeUp, onEdit = { editing = it }) }
            item { WeekCard(ui) }
            if (ui.recent.isNotEmpty()) item { HistoryCard(ui, onUndo) }
            item { AboutEstimateCard(onOpenProfile) }
        }
    }
    editing?.let { prayer ->
        CountSheet(
            prayer = prayer,
            current = ui?.state?.counts?.firstOrNull { it.prayer == prayer }?.remaining ?: 0,
            onDismiss = { editing = null },
            onSave = { onSetRemaining(prayer, it) },
            onMissedToday = { onAddMissed(prayer, 1) },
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
private fun PrayersCard(counts: List<QazoCount>, onMadeUp: (QazoPrayer) -> Unit, onEdit: (QazoPrayer) -> Unit) {
    val haptics = LocalHapticFeedback.current
    MCard(padding = 0.dp) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.qazo_prayers), style = QazoTitle, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.qazo_prayers_hint), style = Type.Secondary.copy(fontSize = 12.sp))
        }
        counts.forEach { c ->
            HorizontalDivider(color = Tokens.Border)
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 14.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(qazoPrayerName(c.prayer), style = Type.TaskTitle, modifier = Modifier.weight(1f))
                Text(
                    grouped(c.remaining),
                    style = Type.FiguresStrong,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.clip(CircleShape).background(Tokens.Inset)
                        .clickable(onClickLabel = stringResource(R.string.qazo_change_count)) { onEdit(c.prayer) }
                        .widthIn(min = 80.dp).padding(horizontal = 16.dp, vertical = 9.dp),
                )
                Spacer(Modifier.width(16.dp))
                CircleIconButton(
                    Cupertino.Checkmark, stringResource(R.string.qazo_mark_made_up, qazoPrayerName(c.prayer)),
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        onMadeUp(c.prayer)
                    },
                    size = 44.dp, filled = true, enabled = c.remaining > 0,
                )
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

/** A bar a day, with the daily goal as a dashed line across: green on goal days, the darkest bar today. */
@Composable
private fun WeekCard(ui: QazoUi) {
    val names = stringArrayResource(R.array.weekdays_min)
    val goal = ui.state.profile.dailyGoal
    val max = maxOf(goal, ui.week.maxOfOrNull { it.second } ?: 0)
    val line = Tokens.TextSecondary
    val baseline = Tokens.Border
    MCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.qazo_week), style = QazoTitle, modifier = Modifier.weight(1f))
            Canvas(Modifier.width(16.dp).height(2.dp)) { dashed(line, size.height / 2) }
            Text(stringResource(R.string.qazo_goal_legend, goal), style = Type.Secondary.copy(fontSize = 12.sp), modifier = Modifier.padding(start = 6.dp))
        }
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().height(BAR_AREA + BAR_LABEL)) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.Bottom) {
                for ((day, n) in ui.week) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$n", style = Type.Label.copy(fontSize = 11.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Medium, color = Tokens.TextSecondary))
                        Box(
                            Modifier.padding(top = 4.dp).width(26.dp).height(BAR_AREA * (n.toFloat() / max).coerceIn(0.04f, 1f))
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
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
                }
            }
            // The goal line, over the bars, at the goal's height above the baseline.
            Canvas(Modifier.matchParentSize()) {
                dashed(line, size.height - BAR_AREA.toPx() * goal / max)
                drawLine(baseline, Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), strokeWidth = 1.dp.toPx())
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            for ((day, _) in ui.week) {
                val isToday = day == ui.today
                Text(
                    names[day.dayOfWeek.value - 1],
                    style = Type.Secondary.copy(fontSize = 12.sp, color = if (isToday) Tokens.Ink else Tokens.TextSecondary, fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Text(
            stringResource(R.string.qazo_month_line, ui.monthDone, grouped(ui.state.totalMadeUp)),
            style = Type.Secondary.copy(fontSize = 13.sp),
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.dashed(color: androidx.compose.ui.graphics.Color, y: Float) {
    drawLine(
        color, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())),
    )
}

private val BAR_AREA = 84.dp
private val BAR_LABEL = 18.dp

@Composable
private fun HistoryCard(ui: QazoUi, onUndo: (Long) -> Unit) {
    MCard(padding = 0.dp) {
        Text(stringResource(R.string.qazo_recent), style = QazoTitle, modifier = Modifier.padding(start = 18.dp, top = 16.dp, bottom = 6.dp))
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
            Cupertino.ArrowUturnLeft, stringResource(R.string.qazo_undo_entry), tint = Tokens.TextSecondary,
            modifier = Modifier.clip(CircleShape).clickable { onUndo(e.id) }.padding(10.dp).size(18.dp),
        )
    }
}

@Composable
private fun AboutEstimateCard(onOpenProfile: () -> Unit) {
    MCard(Modifier.clip(uz.sakina.ui.components.CardShape).clickable(onClick = onOpenProfile)) {
        Text(stringResource(R.string.qazo_about_title), style = Type.BodyStrong.copy(fontSize = 15.sp))
        Text(stringResource(R.string.qazo_about_body), style = Type.Secondary.copy(fontSize = 13.sp), modifier = Modifier.padding(top = 4.dp))
    }
}

/** Tap a prayer's count: type the number left, or nudge it with − and +; or log one missed today. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CountSheet(prayer: QazoPrayer, current: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit, onMissedToday: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun close(then: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { then(); onDismiss() }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = Tokens.Card) {
        CountSheetContent(
            prayer = prayer,
            current = current,
            onCancel = { close {} },
            onSave = { n -> close { onSave(n) } },
            onMissedToday = { close(onMissedToday) },
        )
    }
}

/** What [CountSheet] shows, without the sheet (the screenshot tests render this). */
@Composable
fun CountSheetContent(prayer: QazoPrayer, current: Int, onCancel: () -> Unit, onSave: (Int) -> Unit, onMissedToday: () -> Unit) {
    var field by remember { mutableStateOf(TextFieldValue(current.toString(), selection = TextRange(current.toString().length))) }
    // The keyboard waits for a tap on the number (the sheet opens without it); the tap selects it all, so typing replaces it.
    var selectAll by remember { mutableStateOf(false) }
    val value = field.text.toIntOrNull()
    fun nudge(by: Int) {
        val next = ((value ?: current) + by).coerceIn(0, MAX_COUNT).toString()
        field = TextFieldValue(next, selection = TextRange(next.length))
    }
    Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(start = 22.dp, end = 22.dp, bottom = 16.dp)) {
        Text(qazoPrayerName(prayer), style = Type.CardTitle.copy(fontWeight = FontWeight.SemiBold))
        Text(stringResource(R.string.qazo_count_question), style = Type.Secondary, modifier = Modifier.padding(top = 2.dp))
        Row(
            Modifier.fillMaxWidth().padding(top = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(Cupertino.Minus, stringResource(R.string.cd_decrease), { nudge(-1) }, size = 52.dp, enabled = (value ?: current) > 0)
            BasicTextField(
                value = field,
                onValueChange = { v ->
                    val text = v.text.filter(Char::isDigit).take(MAX_DIGITS)
                    field = if (selectAll && text == field.text) v.copy(text = text, selection = TextRange(0, text.length)) else v.copy(text = text)
                    selectAll = false
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                textStyle = Type.FiguresStrong.copy(fontSize = 38.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
                cursorBrush = SolidColor(Tokens.Ink),
                modifier = Modifier.width(150.dp).onFocusChanged { if (it.isFocused) selectAll = true },
                decorationBox = { inner ->
                    Box(
                        Modifier.clip(RoundedCornerShape(14.dp)).background(Tokens.Inset).border(1.5.dp, Tokens.Ink, RoundedCornerShape(14.dp))
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) { inner() }
                },
            )
            CircleIconButton(Cupertino.Plus, stringResource(R.string.cd_increase), { nudge(1) }, size = 52.dp)
        }
        Row(
            Modifier.padding(top = 18.dp).align(Alignment.CenterHorizontally).clip(CircleShape)
                .dashedBorder(Tokens.PillBorder, 22.dp)
                .clickable(role = Role.Button, onClick = onMissedToday)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Cupertino.Plus, null, tint = Tokens.Ink, modifier = Modifier.size(16.dp))
            Text(stringResource(R.string.qazo_missed_today), style = Type.Body.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(start = 8.dp))
        }
        Text(
            stringResource(R.string.qazo_count_hint),
            style = Type.Secondary.copy(fontSize = 13.sp),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DialogTextButton(stringResource(R.string.cancel), onCancel)
            DialogPillButton(stringResource(R.string.save), { value?.let(onSave) }, enabled = value != null)
        }
    }
}

/** A dashed outline around a pill of corner [radius]: "an extra, not the main action". */
private fun Modifier.dashedBorder(color: androidx.compose.ui.graphics.Color, radius: androidx.compose.ui.unit.Dp): Modifier = drawBehind {
    val stroke = 1.5.dp.toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(stroke / 2, stroke / 2),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(radius.toPx()),
        style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))),
    )
}

private const val MAX_DIGITS = 6
private const val MAX_COUNT = 999_999
