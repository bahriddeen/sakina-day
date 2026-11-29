package uz.sakina.alarm.ui.ring

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.launch
import uz.sakina.R
import uz.sakina.alarm.AlarmTask
import uz.sakina.alarm.RingEngine
import uz.sakina.alarm.RingPhase
import uz.sakina.alarm.RingSession
import uz.sakina.alarm.ui.AlarmText
import uz.sakina.alarm.ui.AlarmType
import uz.sakina.alarm.ui.RingColors
import uz.sakina.ui.clock
import uz.sakina.ui.icons.Cupertino

/** What the ringing page can do; [RingActivity] hands it to the engine. */
interface RingActions {
    fun stop(alarmId: Long)
    fun snooze(alarmId: Long)
    fun openTask(alarmId: Long)
    fun closeTask()
    fun progress()

    /** [left]: how many tasks the page saw, so a task finished twice counts once. */
    fun finishTask(alarmId: Long, left: Int)
    fun replaceTask(alarmId: Long, task: AlarmTask)
    fun wayOut(alarmId: Long)
    fun confirmUp(alarmId: Long)
    fun endTest(alarmId: Long)
}

/** The alarm in front: ringing, at its tasks, or asking "Are you up?". Always black, over the lock screen. */
@Composable
fun RingContent(
    s: RingSession,
    now: Instant,
    zone: ZoneId,
    codeNames: Map<Long, String>,
    actions: RingActions,
    motion: Motion,
    scanner: Scanner,
    random: Random = Random.Default,
) {
    // A new ring (after a snooze, a pause or an unanswered question) starts on the ringing page.
    var working by remember(s.alarm.id, s.phase, s.since) { mutableStateOf(false) }
    val task = s.pending.firstOrNull()
    // The text is large already; beyond this the buttons would push each other off a small screen.
    val density = LocalDensity.current
    val capped = androidx.compose.ui.unit.Density(density.density, density.fontScale.coerceAtMost(1.45f))
    androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides capped) {
    Box(Modifier.fillMaxSize().background(RingColors.Page).systemBarsPadding()) {
        when {
            s.phase == RingPhase.CHECKING -> CheckPage(s, now, actions)
            working && task != null -> TaskPage(s, task, now, zone, codeNames, actions, motion, scanner, random) {
                actions.closeTask()
                working = false
            }
            else -> RingingPage(s, now, zone, actions) {
                actions.openTask(s.alarm.id)
                working = true
            }
        }
    }
    }
}

@Composable
private fun RingingPage(s: RingSession, now: Instant, zone: ZoneId, actions: RingActions, onStart: () -> Unit) {
    val text = AlarmText(LocalContext.current)
    BackHandler {} // Back doesn't end an alarm
    TopAndBottom(
        top = {
            Text(
                text.title(s.alarm), style = AlarmType.Section, color = RingColors.Secondary, textAlign = TextAlign.Center,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            FittedTime(clock(now, zone))
        },
        bottom = {
            val task = s.pending.firstOrNull()
            if (task != null) {
                PillButton(stringResource(R.string.alarm_start_task, text.taskName(task)), filled = true, onClick = onStart)
                if (s.pending.size > 1) {
                    Text(
                        s.pending.drop(1).joinToString(", ") { text.taskName(it) }, style = AlarmType.Subhead, color = RingColors.Secondary,
                        textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
            if (RingEngine.canSnooze(s)) {
                val left = RingEngine.snoozesLeft(s)
                val label = if (left != null) stringResource(R.string.alarm_snooze_left, left) else stringResource(R.string.alarm_snooze_for, s.alarm.snoozeMin)
                Spacer(Modifier.height(16.dp))
                PillButton(label, filled = task == null) { actions.snooze(s.alarm.id) }
            }
            if (task == null) {
                Spacer(Modifier.height(28.dp))
                SlideToStop { actions.stop(s.alarm.id) }
            }
            if (s.test) EndTest { actions.endTest(s.alarm.id) }
        },
    )
}

/** What it is at about a third of the height and the buttons at the foot; on a low screen the page scrolls. */
@Composable
private fun TopAndBottom(top: @Composable ColumnScope.() -> Unit, bottom: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val height = maxHeight
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = height).padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.padding(top = height * 0.18f, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, content = top)
            Column(horizontalAlignment = Alignment.CenterHorizontally, content = bottom)
        }
    }
}

/** The big time, made smaller when the phone's text size would push it off the screen. */
@Composable
private fun FittedTime(time: String) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val fits = with(density) { (maxWidth / 2.9f).toSp() } // five figures wide
        val size = if (AlarmType.RingTime.fontSize.value * density.fontScale > with(density) { fits.toDp() }.value) fits else AlarmType.RingTime.fontSize
        Text(time, style = AlarmType.RingTime.copy(fontSize = size), color = RingColors.Ink, maxLines = 1, softWrap = false)
    }
}

@Composable
internal fun PillButton(text: String, filled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.widthIn(max = 420.dp).fillMaxWidth().heightIn(min = 68.dp).clip(CircleShape)
            .background(if (filled) RingColors.Accent else RingColors.Fill)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = AlarmType.Section, color = if (filled) RingColors.OnAccent else RingColors.Ink, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun EndTest(onEnd: () -> Unit) {
    Box(Modifier.padding(top = 8.dp).heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onEnd).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.alarm_end_test), style = AlarmType.Headline, color = RingColors.Accent)
    }
}

/** The knob has to be taken to the far end; let go before that, it springs back. For TalkBack it is a Stop button. */
@Composable
private fun SlideToStop(onStop: () -> Unit) {
    val stop = stringResource(R.string.alarm_stop)
    val scope = rememberCoroutineScope()
    val x = remember { Animatable(0f) }
    BoxWithConstraints(
        Modifier.widthIn(max = 420.dp).fillMaxWidth().height(KNOB + 12.dp).clip(CircleShape).background(RingColors.Fill).systemGestureExclusion().testTag("slide")
            .semantics { contentDescription = stop; role = Role.Button; onClick(stop) { onStop(); true } },
        contentAlignment = Alignment.CenterStart,
    ) {
        val end = with(LocalDensity.current) { (maxWidth - KNOB - 12.dp).toPx() }
        val drag = rememberDraggableState { d -> scope.launch { x.snapTo((x.value + d).coerceIn(0f, end)) } }
        Text(
            stringResource(R.string.alarm_slide_to_stop), style = AlarmType.Subhead, color = RingColors.Secondary, textAlign = TextAlign.Center, maxLines = 2,
            modifier = Modifier.fillMaxWidth().padding(start = KNOB + 14.dp, end = 20.dp).alpha((1f - x.value / end * 1.6f).coerceIn(0f, 1f)),
        )
        Box(
            Modifier.padding(6.dp).offset { IntOffset(x.value.roundToInt(), 0) }.size(KNOB).clip(CircleShape).background(RingColors.Ink)
                .draggable(drag, Orientation.Horizontal, onDragStopped = { if (x.value >= end * 0.85f) onStop() else x.animateTo(0f, spring()) }),
            contentAlignment = Alignment.Center,
        ) { Icon(Cupertino.ChevronForward, null, tint = RingColors.Page, modifier = Modifier.size(24.dp)) }
    }
}

private val KNOB: Dp = 60.dp

@Composable
private fun CheckPage(s: RingSession, now: Instant, actions: RingActions) {
    BackHandler {}
    val left = java.time.Duration.between(now, s.until ?: now).toMillis().coerceAtLeast(0).let { ((it + 999) / 1000).toInt() }
    TopAndBottom(
        top = {
            Text(stringResource(R.string.alarm_check), style = AlarmType.LargeTitle, color = RingColors.Ink, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.alarm_check_text), style = AlarmType.Body, color = RingColors.Secondary, textAlign = TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            Text(pluralStringResource(R.plurals.alarm_seconds, left, left), style = AlarmType.Section, color = RingColors.Accent)
        },
        bottom = {
            PillButton(stringResource(R.string.alarm_check_yes), filled = true) { actions.confirmUp(s.alarm.id) }
            if (s.test) EndTest { actions.endTest(s.alarm.id) }
        },
    )
}

@Composable
private fun TaskPage(
    s: RingSession, task: AlarmTask, now: Instant, zone: ZoneId, codeNames: Map<Long, String>, actions: RingActions, motion: Motion, scanner: Scanner,
    random: Random, onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    // By the tasks themselves: the way out from the last one leaves their number as it was.
    var asking by remember(s.pending) { mutableStateOf(false) }
    var instead by remember(s.since) { mutableStateOf(false) }
    val total = maxOf(s.alarm.tasks.size, s.pending.size)
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.alarm_task_of, total - s.pending.size + 1, total), style = AlarmType.Headline, color = RingColors.Secondary, modifier = Modifier.weight(1f))
            Text(clock(now, zone), style = AlarmType.Headline, color = RingColors.Secondary)
        }
        if (asking) {
            Spacer(Modifier.weight(1f))
            Text(
                pluralStringResource(R.plurals.alarm_cant_title, s.alarm.wayOut, s.alarm.wayOut), style = AlarmType.LargeTitle, color = RingColors.Ink, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.alarm_cant_text), style = AlarmType.Body, color = RingColors.Secondary, textAlign = TextAlign.Center)
            Spacer(Modifier.weight(1f))
            PillButton(stringResource(R.string.alarm_cant_yes), filled = true) { actions.wayOut(s.alarm.id) }
            Spacer(Modifier.height(14.dp))
            PillButton(stringResource(R.string.cancel), filled = false) { asking = false }
        } else {
            if (instead && task is AlarmTask.Math) {
                Text(stringResource(R.string.alarm_instead), style = AlarmType.Subhead, color = RingColors.Accent, textAlign = TextAlign.Center)
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                // Keyed by how many are left, so two tasks of one kind in a row don't share their counts.
                androidx.compose.runtime.key(s.since, s.pending.size, task) {
                    val left = s.pending.size
                    TaskBody(
                        task, s.codes, codeNames, motion, scanner, random,
                        onProgress = actions::progress,
                        onDone = { actions.finishTask(s.alarm.id, left) },
                        onBroken = { instead = true; actions.replaceTask(s.alarm.id, task) },
                    )
                }
            }
            if (RingEngine.wayOutOpen(s, now)) {
                Box(
                    Modifier.padding(top = 6.dp).heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button) { asking = true }.padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(R.string.alarm_cant), style = AlarmType.Headline, color = RingColors.Accent) }
            }
        }
        if (s.test) EndTest { actions.endTest(s.alarm.id) }
    }
    // The page is open: the sound is quiet while there is progress.
    LaunchedEffect(Unit) { actions.openTask(s.alarm.id) }
}
