package uz.sakina.alarm.ui.ring

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.random.Random
import kotlinx.coroutines.delay
import uz.sakina.R
import uz.sakina.alarm.AlarmTask
import uz.sakina.alarm.ShakeStrength
import uz.sakina.alarm.task.MathProblem
import uz.sakina.alarm.task.MathProblems
import uz.sakina.alarm.task.MemoryBoard
import uz.sakina.alarm.task.ShakeDetector
import uz.sakina.alarm.task.StepDetector
import uz.sakina.alarm.task.TypingCheck
import uz.sakina.alarm.ui.AlarmType
import uz.sakina.alarm.ui.RingColors
import uz.sakina.ui.icons.Cupertino

/** Shows the camera and reports every code it reads; calls broken when it can't. */
fun interface Scanner {
    @Composable
    fun Show(torch: Boolean, onCode: (String) -> Unit, onBroken: () -> Unit, modifier: Modifier)
}

/** One task, from its first moment to its last. [onBroken]: it can't be done on this phone right now. */
@Composable
fun TaskBody(
    task: AlarmTask,
    codes: Map<Long, String>,
    codeNames: Map<Long, String>,
    motion: Motion,
    scanner: Scanner,
    random: Random,
    onProgress: () -> Unit,
    onDone: () -> Unit,
    onBroken: () -> Unit,
) {
    when (task) {
        is AlarmTask.Math -> MathBody(task, random, onProgress, onDone)
        is AlarmTask.Shake -> ShakeBody(task.count, task.strength, motion, onProgress, onDone, onBroken)
        is AlarmTask.Steps -> StepsBody(task.count, motion, onProgress, onDone, onBroken)
        is AlarmTask.Memory -> MemoryBody(task, random, onProgress, onDone)
        is AlarmTask.Typing -> TypingBody(task, onProgress, onDone)
        is AlarmTask.Code -> CodeBody(task, codes, codeNames, scanner, onProgress, onDone, onBroken)
    }
}

@Composable
private fun Hint(text: String, color: Color = RingColors.Secondary) {
    Text(text, style = AlarmType.Body, color = color, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite })
}

// --- Math -----------------------------------------------------------------------------------------------------

@Composable
private fun MathBody(task: AlarmTask.Math, random: Random, onProgress: () -> Unit, onDone: () -> Unit) {
    var index by remember { mutableIntStateOf(0) }
    var problem by remember { mutableStateOf<MathProblem?>(null) }
    var answer by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    val current = problem ?: MathProblems.next(task.level, random).also { problem = it }
    fun enter() {
        val n = answer.toIntOrNull() ?: return
        answer = ""
        if (n != current.answer) { wrong = true; return }
        wrong = false
        if (index + 1 == task.count) { onDone(); return }
        index++
        problem = MathProblems.next(task.level, random, current)
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The keys take what a small screen leaves, so the problem is never pushed off it.
        val key = minOf(72.dp, (maxHeight - 190.dp) / 4 - 10.dp, (maxWidth - 28.dp) / 3 / 1.25f).coerceAtLeast(44.dp)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(stringResource(R.string.alarm_problem_of, index + 1, task.count), style = AlarmType.Subhead, color = RingColors.Secondary)
            Spacer(Modifier.height(8.dp))
            Text(current.text, style = AlarmType.Problem, color = RingColors.Ink, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.heightIn(min = 56.dp), contentAlignment = Alignment.Center) {
                if (wrong && answer.isEmpty()) Hint(stringResource(R.string.alarm_wrong_answer), RingColors.Wrong)
                else Text(answer.ifEmpty { "?" }, style = AlarmType.Problem, color = if (answer.isEmpty()) RingColors.Fill else RingColors.Accent)
            }
            Spacer(Modifier.height(10.dp))
            for (row in listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(DELETE, "0", OK))) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                    for (label in row) Key(label, key) {
                        onProgress()
                        when (label) {
                            DELETE -> answer = answer.dropLast(1)
                            OK -> enter()
                            else -> if (answer.length < 5) answer += label
                        }
                    }
                }
            }
        }
    }
}

private const val DELETE = "⌫"
private const val OK = "ok"

@Composable
private fun Key(label: String, size: Dp, onClick: () -> Unit) {
    val delete = stringResource(R.string.alarm_key_delete)
    Box(
        Modifier.size(width = size * 1.25f, height = size).clip(CircleShape).background(if (label == OK) RingColors.Accent else RingColors.Fill)
            .clickable(role = Role.Button, onClick = onClick)
            .then(if (label == DELETE) Modifier.clearAndSetSemantics { contentDescription = delete; role = Role.Button; onClick { onClick(); true } } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        when (label) {
            DELETE -> Text(DELETE, style = AlarmType.Key, color = RingColors.Ink)
            OK -> Text(stringResource(R.string.alarm_key_ok), style = AlarmType.Section, color = RingColors.OnAccent)
            else -> Text(label, style = AlarmType.Key, color = RingColors.Ink)
        }
    }
}

// --- Shake and steps ------------------------------------------------------------------------------------------

@Composable
private fun ShakeBody(count: Int, strength: ShakeStrength, motion: Motion, onProgress: () -> Unit, onDone: () -> Unit, onBroken: () -> Unit) {
    val detector = remember { ShakeDetector(strength) }
    CountDown(count, stringResource(R.string.alarm_shake_hint), motion, onProgress, onDone, onBroken) { x, y, z, at -> if (detector.onSample(x, y, z, at)) 1 else 0 }
}

@Composable
private fun StepsBody(count: Int, motion: Motion, onProgress: () -> Unit, onDone: () -> Unit, onBroken: () -> Unit) {
    val detector = remember { StepDetector() }
    CountDown(count, stringResource(R.string.alarm_steps_hint), motion, onProgress, onDone, onBroken, detector::onSample)
}

@Composable
private fun CountDown(
    count: Int, hint: String, motion: Motion, onProgress: () -> Unit, onDone: () -> Unit, onBroken: () -> Unit, counted: (Float, Float, Float, Long) -> Int,
) {
    var left by remember { mutableIntStateOf(count) }
    val haptics = LocalHapticFeedback.current
    val done by rememberUpdatedState(onDone)
    val progress by rememberUpdatedState(onProgress)
    val broken by rememberUpdatedState(onBroken)
    DisposableEffect(Unit) {
        var over = false
        val works = motion.listen { x, y, z, at ->
            if (over) return@listen
            val n = counted(x, y, z, at)
            if (n > 0) {
                left = (left - n).coerceAtLeast(0)
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                progress()
                if (left == 0) {
                    over = true
                    done()
                }
            }
        }
        if (!works) broken()
        onDispose {
            over = true
            motion.stop()
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            androidx.compose.material3.CircularProgressIndicator(
                progress = { 1f - left.toFloat() / count }, modifier = Modifier.size(250.dp), color = RingColors.Accent, trackColor = RingColors.Fill, strokeWidth = 12.dp,
            )
            Text("$left", style = AlarmType.Count, color = RingColors.Ink)
        }
        Spacer(Modifier.height(28.dp))
        Hint(hint)
    }
}

// --- Memory ---------------------------------------------------------------------------------------------------

private enum class MemoryStep { LOOK, TAP, WRONG, RIGHT }

@Composable
private fun MemoryBody(task: AlarmTask.Memory, random: Random, onProgress: () -> Unit, onDone: () -> Unit) {
    val board = remember { MemoryBoard(task.size, task.rounds, random) }
    var step by remember { mutableStateOf(MemoryStep.LOOK) }
    var shown by remember { mutableIntStateOf(0) } // how many patterns there have been, to show each for its time
    var missed by remember { mutableStateOf<Int?>(null) }
    var again by remember { mutableStateOf(false) }
    var found by remember { mutableStateOf(emptySet<Int>()) }
    var lit by remember { mutableStateOf(board.lit) }
    LaunchedEffect(shown) {
        if (shown > 0) delay(700) // the mistake, or the finished round, stays a moment
        if (step == MemoryStep.RIGHT && found.size == lit.size && board.found.size == 0 && board.lit == lit) return@LaunchedEffect
        lit = board.lit
        found = emptySet()
        missed = null
        step = MemoryStep.LOOK
        delay(LOOK_MS)
        step = MemoryStep.TAP
    }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(stringResource(R.string.alarm_round_of, board.round, task.rounds), style = AlarmType.Subhead, color = RingColors.Secondary)
        Spacer(Modifier.height(10.dp))
        Hint(
            when {
                step == MemoryStep.WRONG || (again && step == MemoryStep.LOOK) -> stringResource(R.string.alarm_memory_wrong)
                step == MemoryStep.LOOK -> stringResource(R.string.alarm_memory_look)
                else -> stringResource(R.string.alarm_memory_tap)
            },
            if (step == MemoryStep.WRONG || (again && step == MemoryStep.LOOK)) RingColors.Wrong else RingColors.Secondary,
        )
        Spacer(Modifier.height(18.dp))
        Column(Modifier.widthIn(max = 360.dp).weight(1f, fill = false).aspectRatio(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (row in 0 until task.size) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (col in 0 until task.size) {
                    val i = row * task.size + col
                    val on = (step == MemoryStep.LOOK && i in lit) || (step != MemoryStep.LOOK && i in found)
                    val label = stringResource(if (on) R.string.alarm_tile_lit_cd else R.string.alarm_tile_cd, i + 1)
                    Box(
                        Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(12.dp))
                            .background(when { i == missed -> RingColors.Wrong; on -> RingColors.Accent; else -> RingColors.Fill })
                            .clickable(role = Role.Button) {
                                if (step != MemoryStep.TAP) return@clickable
                                onProgress()
                                when (board.tap(i)) {
                                    MemoryBoard.Tap.RIGHT -> found = found + i
                                    MemoryBoard.Tap.WRONG -> { missed = i; again = true; step = MemoryStep.WRONG; shown++ }
                                    MemoryBoard.Tap.ROUND_DONE -> { found = found + i; again = false; step = MemoryStep.RIGHT; shown++ }
                                    MemoryBoard.Tap.DONE -> { found = found + i; step = MemoryStep.RIGHT; onDone() }
                                }
                            }
                            .semantics { contentDescription = label },
                    )
                }
            }
        }
    }
}

private const val LOOK_MS = 3_000L

// --- Typing ---------------------------------------------------------------------------------------------------

@Composable
private fun TypingBody(task: AlarmTask.Typing, onProgress: () -> Unit, onDone: () -> Unit) {
    var time by remember { mutableIntStateOf(1) }
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Hint(stringResource(R.string.alarm_typing_hint))
        Spacer(Modifier.height(10.dp))
        Text(task.phrase, style = AlarmType.LargeTitle, color = RingColors.Ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        if (task.times > 1) Text(stringResource(R.string.alarm_time_of, time, task.times), style = AlarmType.Subhead, color = RingColors.Secondary)
        Spacer(Modifier.height(18.dp))
        BasicTextField(
            value = text,
            onValueChange = { new ->
                if (new.length <= 200) {
                    text = new
                    onProgress()
                    if (TypingCheck.matches(task.phrase, new)) {
                        text = ""
                        if (time == task.times) onDone() else time++
                    }
                }
            },
            textStyle = AlarmType.Section.merge(TextStyle(color = RingColors.Accent, textAlign = TextAlign.Center)),
            cursorBrush = SolidColor(RingColors.Accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.None),
            modifier = Modifier.fillMaxWidth().focusRequester(focus).clip(RoundedCornerShape(16.dp)).background(RingColors.Fill)
                .border(1.dp, RingColors.Fill, RoundedCornerShape(16.dp)).padding(18.dp),
        )
    }
}

// --- Codes ----------------------------------------------------------------------------------------------------

@Composable
private fun CodeBody(
    task: AlarmTask.Code, codes: Map<Long, String>, names: Map<Long, String>, scanner: Scanner, onProgress: () -> Unit, onDone: () -> Unit, onBroken: () -> Unit,
) {
    val wanted = task.codeIds.mapNotNull { codes[it] }.toSet()
    val broken by rememberUpdatedState(onBroken)
    if (wanted.isEmpty()) {
        LaunchedEffect(Unit) { broken() }
        return
    }
    var torch by remember { mutableStateOf(false) }
    var wrong by remember { mutableIntStateOf(0) }
    var over by remember { mutableStateOf(false) }
    LaunchedEffect(wrong) { if (wrong > 0) { delay(2_500); wrong = 0 } }
    val known = task.codeIds.filter { it in codes }.mapNotNull { names[it] }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        when {
            wrong > 0 -> Hint(stringResource(R.string.alarm_scan_wrong), RingColors.Wrong)
            known.isEmpty() -> Hint(stringResource(R.string.alarm_code_point))
            known.size == 1 -> Hint(stringResource(R.string.alarm_scan_one, known.single()))
            else -> Hint(stringResource(R.string.alarm_scan_any, known.joinToString(", ")))
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(RingColors.Fill), contentAlignment = Alignment.BottomCenter) {
            scanner.Show(
                torch,
                onCode = { code ->
                    if (!over) {
                        onProgress()
                        if (code in wanted) { over = true; onDone() } else wrong++
                    }
                },
                onBroken = { broken() },
                modifier = Modifier.fillMaxSize(),
            )
            TorchButton(torch, Modifier.padding(16.dp)) { torch = !torch }
        }
    }
}

@Composable
internal fun TorchButton(on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val label = stringResource(R.string.alarm_torch)
    Box(
        modifier.size(56.dp).clip(CircleShape).background(if (on) RingColors.Accent else RingColors.Fill).clickable(role = Role.Switch, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(Cupertino.BoltFill, null, tint = if (on) RingColors.OnAccent else RingColors.Ink, modifier = Modifier.size(26.dp)) }
}
