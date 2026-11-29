package uz.sakina.alarm.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle as DayStyle
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable
import uz.sakina.R
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.AlarmAnchor
import uz.sakina.alarm.AlarmLimits
import uz.sakina.alarm.AlarmTask
import uz.sakina.alarm.AlarmTime
import uz.sakina.planner.weekOrder
import uz.sakina.ui.LocalWeekStart
import uz.sakina.ui.clock
import uz.sakina.ui.components.AppSnackbarHost
import uz.sakina.ui.icons.Cupertino
import uz.sakina.ui.inAppAlphabet

/** [id] 0: a new alarm. */
@Serializable data class AlarmEditRoute(val id: Long = 0)

/** The editor's pages. They share one draft, so they are parts of one screen; [task] is the task a page is about. */
internal data class EditPage(val kind: Kind, val task: Int = 0) {
    enum class Kind { MAIN, REPEAT, SOUND, ADD_TASK, TASK, TRY, SCAN }

    companion object {
        val Main = EditPage(Kind.MAIN)
        val Saver = Saver<EditPage, String>({ "${it.kind}:${it.task}" }, { EditPage(Kind.valueOf(it.substringBefore(':')), it.substringAfter(':').toInt()) })
    }
}

@Composable
fun AlarmEditScreen(onClose: () -> Unit, vm: AlarmEditViewModel = hiltViewModel()) {
    val draft by vm.draft.collectAsStateWithLifecycle()
    val ready by vm.ready.collectAsStateWithLifecycle()
    val codes by vm.codes.collectAsStateWithLifecycle()
    val hasCity by vm.hasCity.collectAsStateWithLifecycle()
    val next by vm.next.collectAsStateWithLifecycle()
    var page by rememberSaveable(stateSaver = EditPage.Saver) { mutableStateOf(EditPage.Main) }
    val phrase = stringResource(R.string.alarm_phrase_default)
    val snackbar = remember { SnackbarHostState() }
    // Kept here, so coming back from a page finds the editor where it was left.
    val scroll = rememberScrollState()
    AlarmMessageEffect(vm.message.collectAsStateWithLifecycle().value, snackbar, vm::shown, {})
    val task = draft.tasks.getOrNull(page.task)
    fun back() {
        page = when (page.kind) {
            EditPage.Kind.TRY, EditPage.Kind.SCAN -> EditPage(EditPage.Kind.TASK, page.task)
            else -> EditPage.Main
        }
    }
    BackHandler(enabled = page != EditPage.Main) { back() }
    Box(Modifier.fillMaxSize().background(AlarmColors.Page)) {
        if (!ready) return@Box
        AnimatedContent(page, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "page") { p ->
            when (p.kind) {
                EditPage.Kind.MAIN -> AlarmEditContent(
                    draft, vm.isNew, codes.associate { it.id to it.name }, hasCity, next,
                    onChange = vm::update, onHard = vm::setHard,
                    onOpen = { page = it },
                    onTest = { vm.test(phrase) },
                    onDelete = { vm.delete(onClose) },
                    onClose = onClose, onSave = { vm.save(phrase, onClose) }, scroll = scroll,
                )
                EditPage.Kind.REPEAT -> AlarmRepeatPage(draft.days, { d -> vm.update { it.copy(days = d) } }, ::back)
                EditPage.Kind.SOUND -> AlarmSoundPage(draft.sound, (draft.time as? AlarmTime.AtPrayer)?.anchor, { s -> vm.update { it.copy(sound = s) } }, ::back)
                EditPage.Kind.ADD_TASK -> AlarmAddTaskPage(
                    onPick = { picked ->
                        val i = vm.addTask(if (picked is AlarmTask.Typing) AlarmTask.Typing(phrase) else picked)
                        page = if (i == null) EditPage.Main else EditPage(EditPage.Kind.TASK, i)
                    },
                    onBack = ::back,
                )
                EditPage.Kind.TASK -> draft.tasks.getOrNull(p.task)?.let { t ->
                    AlarmTaskPage(
                        t, codes, onChange = { vm.setTask(p.task, it) }, onTry = { page = EditPage(EditPage.Kind.TRY, p.task) },
                        onRemove = { page = EditPage.Main; vm.removeTask(p.task) }, onScan = { page = EditPage(EditPage.Kind.SCAN, p.task) },
                        onDeleteCode = vm::deleteCode, usedBy = vm::alarmsUsing, onBack = ::back,
                    )
                }
                EditPage.Kind.TRY -> draft.tasks.getOrNull(p.task)?.let { t -> AlarmTryPage(t, codes, onClose = ::back) }
                EditPage.Kind.SCAN -> AlarmScanPage(codes, onFound = { name, value -> vm.addCode(p.task, name, value); back() }, onClose = ::back)
            }
        }
        // A task page whose task has gone (the process came back to an older draft).
        if (task == null && page.kind in listOf(EditPage.Kind.TASK, EditPage.Kind.TRY, EditPage.Kind.SCAN)) page = EditPage.Main
        AppSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}

@Composable
internal fun AlarmEditContent(
    draft: Alarm,
    isNew: Boolean,
    codeNames: Map<Long, String>,
    hasCity: Boolean,
    next: Instant?,
    onChange: ((Alarm) -> Alarm) -> Unit,
    onHard: (Boolean) -> Unit,
    onOpen: (EditPage) -> Unit,
    onTest: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
    onSave: () -> Unit,
    zone: ZoneId = ZoneId.systemDefault(),
    now: Instant = Instant.now(),
    scroll: ScrollState = rememberScrollState(),
) {
    val text = AlarmText(LocalContext.current)
    Column(Modifier.fillMaxSize().background(AlarmColors.Page)) {
        AlarmTopBar(
            stringResource(if (isNew) R.string.alarm_new else R.string.alarm_edit_title),
            left = { AlarmRoundIcon(Cupertino.Xmark, stringResource(R.string.close), filled = false, onClick = onClose) },
            right = { AlarmRoundIcon(Cupertino.Checkmark, stringResource(R.string.save), filled = true, enabled = draft.time is AlarmTime.Fixed || hasCity, onClick = onSave) },
        )
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(scroll).padding(top = 6.dp, bottom = 32.dp).navigationBarsPadding()) {
            val atPrayer = draft.time is AlarmTime.AtPrayer
            AlarmSegments(
                listOf(false to stringResource(R.string.alarm_mode_time), true to stringResource(R.string.alarm_mode_prayer)), atPrayer, Modifier.padding(horizontal = 16.dp),
                enabled = { !it || hasCity || atPrayer },
            ) { prayer ->
                if (prayer != atPrayer) onChange { it.copy(time = if (prayer) AlarmTime.AtPrayer(AlarmAnchor.FAJR, -20) else AlarmTime.Fixed(next?.atZone(zone)?.let { t -> t.hour * 60 + t.minute } ?: 300)) }
            }
            if (!hasCity) AlarmFooter(stringResource(R.string.alarm_no_city))
            Gap(8)
            TimeWheels(draft.time, text) { t -> onChange { it.copy(time = t) } }
            if (next != null && atPrayer) {
                Text(
                    stringResource(R.string.alarm_next_at, clock(next, zone), text.day(next, now, zone)), style = AlarmType.Headline, color = AlarmColors.Accent,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp),
                )
            }
            Gap(10)
            AlarmGroup {
                AlarmRowItem(stringResource(R.string.alarm_repeat), text.days(draft.days, LocalWeekStart.current) ?: stringResource(R.string.alarm_never), onClick = { onOpen(EditPage(EditPage.Kind.REPEAT)) })
                AlarmSeparator()
                LabelRow(draft.label) { l -> onChange { it.copy(label = l) } }
                AlarmSeparator()
                val phone = if (draft.sound.startsWith("phone:content") || draft.sound.startsWith("phone:file")) rememberPhoneSounds() else emptyList()
                AlarmRowItem(stringResource(R.string.alarm_sound), soundName(draft.sound, phone), onClick = { onOpen(EditPage(EditPage.Kind.SOUND)) })
                AlarmSeparator()
                AlarmSwitchRow(stringResource(R.string.alarm_snooze), draft.snooze, { on -> onChange { it.copy(snooze = on) } })
                AnimatedVisibility(draft.snooze) {
                    Column {
                        AlarmSeparator()
                        AlarmStepper(stringResource(R.string.alarm_snooze_length), draft.snoozeMin, AlarmLimits.SNOOZE_MIN.toList(), { minutes -> text.minutes(minutes) }) { v -> onChange { it.copy(snoozeMin = v) } }
                        if (draft.hard) {
                            AlarmSeparator()
                            AlarmStepper(stringResource(R.string.alarm_snooze_max), draft.snoozeLimit, AlarmLimits.SNOOZE_LIMIT.toList(), { "$it" }) { v -> onChange { it.copy(snoozeLimit = v) } }
                        }
                    }
                }
            }
            Gap(22)
            AlarmGroup {
                AlarmSwitchRow(stringResource(R.string.alarm_hard), draft.hard, onHard, stringResource(R.string.alarm_hard_hint))
                AnimatedVisibility(draft.hard) {
                    Column {
                        draft.tasks.forEachIndexed { i, t ->
                            AlarmSeparator()
                            AlarmRowItem("${i + 1}. ${text.taskName(t)}", supporting = text.task(t, codeNames), value = "", onClick = { onOpen(EditPage(EditPage.Kind.TASK, i)) })
                        }
                        if (draft.tasks.size < AlarmLimits.TASKS) {
                            AlarmSeparator()
                            AlarmRowItem(stringResource(R.string.alarm_task_add), color = AlarmColors.Accent, onClick = { onOpen(EditPage(EditPage.Kind.ADD_TASK)) })
                        }
                        AlarmSeparator()
                        val off = stringResource(R.string.alarm_off)
                        AlarmStepper(
                            stringResource(R.string.alarm_check), draft.checkMin, AlarmLimits.CHECK_MIN, { if (it == 0) off else text.minutes(it) }, stringResource(R.string.alarm_check_hint),
                        ) { v -> onChange { it.copy(checkMin = v) } }
                        AlarmSeparator()
                        AlarmStepper(
                            stringResource(R.string.alarm_way_out), draft.wayOut, AlarmLimits.WAY_OUT.toList(), { "$it" }, stringResource(R.string.alarm_way_out_hint),
                        ) { v -> onChange { it.copy(wayOut = v) } }
                    }
                }
            }
            Gap(22)
            AlarmGroup {
                VolumeRow(draft.volume) { v -> onChange { it.copy(volume = v) } }
                AlarmSeparator()
                val atOnce = stringResource(R.string.alarm_rise_none)
                AlarmStepper(stringResource(R.string.alarm_rise), draft.riseSec, AlarmLimits.RISE_SEC, { text.rise(it, atOnce) }) { v -> onChange { it.copy(riseSec = v) } }
                AlarmSeparator()
                AlarmSwitchRow(stringResource(R.string.alarm_vibrate), draft.vibrate, { on -> onChange { it.copy(vibrate = on) } })
            }
            Gap(22)
            AlarmGroup {
                AlarmRowItem(stringResource(R.string.alarm_test), color = AlarmColors.Accent, onClick = onTest)
                if (!isNew) {
                    AlarmSeparator()
                    AlarmRowItem(stringResource(R.string.alarm_delete), color = AlarmColors.Danger, onClick = onDelete)
                }
            }
        }
    }
}

@Composable
private fun TimeWheels(time: AlarmTime, text: AlarmText, onChange: (AlarmTime) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        // Keyed by kind, so switching builds new wheels at the new value instead of rolling the old ones there.
        key(time is AlarmTime.AtPrayer) {
            when (time) {
                is AlarmTime.Fixed -> {
                    WheelPicker((0..23).map { "%02d".format(it) }, time.minuteOfDay / 60, { onChange(AlarmTime.Fixed(it * 60 + time.minuteOfDay % 60)) }, stringResource(R.string.alarm_hours), Modifier.weight(1f), endless = true)
                    Text(":", style = AlarmType.Wheel, color = AlarmColors.Ink, modifier = Modifier.padding(horizontal = 4.dp))
                    WheelPicker((0..59).map { "%02d".format(it) }, time.minuteOfDay % 60, { onChange(AlarmTime.Fixed(time.minuteOfDay / 60 * 60 + it)) }, stringResource(R.string.alarm_minutes), Modifier.weight(1f), endless = true)
                }
                is AlarmTime.AtPrayer -> {
                    val offsets = OFFSETS.map { text.offset(it) }
                    WheelPicker(AlarmAnchor.entries.map { text.anchor(it) }, time.anchor.ordinal, { onChange(time.copy(anchor = AlarmAnchor.entries[it])) }, stringResource(R.string.alarm_mode_prayer), Modifier.weight(1f))
                    WheelPicker(offsets, OFFSETS.indexOf(time.offsetMin.coerceIn(OFFSETS.first(), OFFSETS.last()) / 5 * 5), { onChange(time.copy(offsetMin = OFFSETS[it])) }, stringResource(R.string.alarm_minutes), Modifier.weight(1.1f))
                }
            }
        }
    }
}

private val OFFSETS = (-AlarmLimits.OFFSET..AlarmLimits.OFFSET step 5).toList()

@Composable
private fun LabelRow(label: String, onChange: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.alarm_label), style = AlarmType.Body, color = AlarmColors.Ink)
        AlarmTextField(label, stringResource(R.string.alarm_title), AlarmLimits.LABEL, Modifier.weight(1f), onChange = onChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VolumeRow(volume: Int, onChange: (Int) -> Unit) {
    val label = stringResource(R.string.alarm_volume)
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp)) {
        Row {
            Text(label, style = AlarmType.Body, color = AlarmColors.Ink, modifier = Modifier.weight(1f))
            Text("$volume%", style = AlarmType.Body, color = AlarmColors.Secondary)
        }
        val fill = AlarmColors.AccentFill
        val colors = SliderDefaults.colors(activeTrackColor = fill, inactiveTrackColor = AlarmColors.Fill)
        Slider(
            volume.toFloat(), { onChange((it / 10).roundToInt() * 10) }, valueRange = 10f..100f, steps = 8, colors = colors,
            thumb = { Box(Modifier.size(26.dp).shadow(3.dp, CircleShape).background(Color.White, CircleShape)) },
            track = { SliderDefaults.Track(it, Modifier.height(5.dp), colors = colors, drawStopIndicator = null, drawTick = { _, _ -> }, thumbTrackGapSize = 0.dp) },
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}

@Composable
internal fun AlarmRepeatPage(days: Set<Int>, onChange: (Set<Int>) -> Unit, onBack: () -> Unit) {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val order = weekOrder(LocalWeekStart.current)
    Column(Modifier.fillMaxSize().background(AlarmColors.Page)) {
        AlarmTopBar(stringResource(R.string.alarm_repeat), left = { AlarmBarIcon(Cupertino.ChevronBack, stringResource(R.string.cd_back), onClick = onBack) })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 24.dp).navigationBarsPadding()) {
            AlarmGroup {
                order.forEachIndexed { i, d ->
                    if (i > 0) AlarmSeparator()
                    val name = inAppAlphabet(java.time.DayOfWeek.of(d).getDisplayName(DayStyle.FULL_STANDALONE, locale), locale).replaceFirstChar { it.titlecase(locale) }
                    AlarmCheckRow(name, d in days, { onChange(if (d in days) days - d else days + d) })
                }
            }
        }
    }
}

@Composable
internal fun AlarmAddTaskPage(onPick: (AlarmTask) -> Unit, onBack: () -> Unit) {
    val text = AlarmText(LocalContext.current)
    val phrase = stringResource(R.string.alarm_phrase_default)
    val kinds = listOf(AlarmTask.Math(), AlarmTask.Shake(), AlarmTask.Code(), AlarmTask.Steps(), AlarmTask.Memory(), AlarmTask.Typing(phrase))
    Column(Modifier.fillMaxSize().background(AlarmColors.Page)) {
        AlarmTopBar(stringResource(R.string.alarm_task_add), left = { AlarmBarIcon(Cupertino.ChevronBack, stringResource(R.string.cd_back), onClick = onBack) })
        Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 24.dp).navigationBarsPadding()) {
            AlarmGroup {
                kinds.forEachIndexed { i, t ->
                    if (i > 0) AlarmSeparator()
                    AlarmRowItem(text.taskName(t), value = "", supporting = if (t is AlarmTask.Code) stringResource(R.string.alarm_code_point) else text.task(t), onClick = { onPick(t) })
                }
            }
        }
    }
}
