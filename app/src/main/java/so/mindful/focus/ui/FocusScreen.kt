package so.mindful.focus.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import so.mindful.R
import so.mindful.focus.FocusMode
import so.mindful.focus.FocusTimer
import so.mindful.focus.data.FocusSession
import so.mindful.ui.clock
import so.mindful.ui.components.CircleIconButton
import so.mindful.ui.components.MCard
import so.mindful.ui.components.Pill
import so.mindful.ui.components.ProgressRing
import so.mindful.ui.components.ScreenHeader
import so.mindful.ui.components.SectionLabel
import so.mindful.ui.durationText
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

@Composable
fun FocusScreen(onBack: () -> Unit, onOpenSettings: () -> Unit, vm: FocusViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val label by vm.label.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Like the reference app: ask for notifications when the first timer starts, so the end can be announced.
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.primary() }
    val onPrimary = {
        val needsAsk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ui?.timer is FocusTimer.Idle &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsAsk) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.primary()
        Unit
    }
    val u = ui
    val running = u?.timer is FocusTimer.Running
    val view = LocalView.current
    DisposableEffect(running, u?.settings?.keepScreenOn) {
        view.keepScreenOn = running && u?.settings?.keepScreenOn == true
        onDispose { view.keepScreenOn = false }
    }
    FocusContent(
        ui = u,
        label = label,
        onLabel = vm::setLabel,
        onPrimary = onPrimary,
        onReset = { vm.reset() },
        onSkip = { vm.skip() },
        onSelect = { vm.select(it) },
        onBack = onBack,
        onOpenSettings = onOpenSettings,
    )
}

@Composable
fun FocusContent(
    ui: FocusUi?,
    label: String,
    onLabel: (String) -> Unit,
    onPrimary: () -> Unit,
    onReset: () -> Unit,
    onSkip: () -> Unit,
    onSelect: (FocusMode) -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.focus_title), stringResource(R.string.focus_subtitle)) {
            Icon(
                Icons.Outlined.Tune, stringResource(R.string.cd_settings), tint = Tokens.Ink,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onOpenSettings).padding(6.dp),
            )
            Icon(
                Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), tint = Tokens.Ink,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(6.dp),
            )
        }
        if (ui == null) return@Column
        LazyColumn(contentPadding = so.mindful.ui.components.screenPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { TimerCard(ui, label, onLabel, onPrimary, onReset, onSkip, onSelect) }
            item { TodayCard(ui) }
            item { SessionsCard(ui) }
        }
    }
}

@Composable
private fun modeName(mode: FocusMode): String = stringResource(
    when (mode) {
        FocusMode.FOCUS -> R.string.focus_mode_focus
        FocusMode.SHORT_BREAK -> R.string.focus_mode_short
        FocusMode.LONG_BREAK -> R.string.focus_mode_long
    },
)

@Composable
private fun TimerCard(
    ui: FocusUi,
    label: String,
    onLabel: (String) -> Unit,
    onPrimary: () -> Unit,
    onReset: () -> Unit,
    onSkip: () -> Unit,
    onSelect: (FocusMode) -> Unit,
) {
    val timer = ui.timer
    val idle = timer is FocusTimer.Idle
    MCard(padding = 18.dp) {
        // Mode choice, like the reference's "tap to change mode"; only while nothing is running.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            for (mode in FocusMode.entries) {
                val label = stringResource(
                    when (mode) {
                        FocusMode.FOCUS -> R.string.focus_pill_focus
                        FocusMode.SHORT_BREAK -> R.string.focus_pill_short
                        FocusMode.LONG_BREAK -> R.string.focus_pill_long
                    },
                )
                Pill(label, selected = timer.mode == mode, onClick = { if (idle) onSelect(mode) })
            }
        }
        Spacer(Modifier.height(20.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Dial(ui, onPrimary) }
        Spacer(Modifier.height(14.dp))
        RoundDots(ui)
        Spacer(Modifier.height(16.dp))
        if (timer.mode == FocusMode.FOCUS) {
            LabelField(ui, label, onLabel, enabled = idle)
            Spacer(Modifier.height(16.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.Outlined.RestartAlt, stringResource(R.string.focus_reset), onReset, size = 52.dp, enabled = !idle)
            CircleIconButton(
                if (timer is FocusTimer.Running) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                stringResource(
                    when (timer) {
                        is FocusTimer.Running -> R.string.focus_pause
                        is FocusTimer.Paused -> R.string.focus_resume
                        is FocusTimer.Idle -> R.string.focus_start
                    },
                ),
                onPrimary, size = 76.dp, filled = true,
                filledColor = if (timer.mode == FocusMode.FOCUS) Tokens.Selected else Tokens.StreakGreen,
            )
            CircleIconButton(Icons.Outlined.SkipNext, stringResource(R.string.focus_skip), onSkip, size = 52.dp)
        }
    }
}

/** The countdown ring: shrinks as time passes. Tapping it starts or pauses, as in the reference app. */
@Composable
private fun Dial(ui: FocusUi, onPrimary: () -> Unit) {
    val timer = ui.timer
    val ink by animateColorAsState(if (timer.mode == FocusMode.FOCUS) Tokens.Selected else Tokens.StreakGreen, label = "dial")
    val sweep by animateFloatAsState(ui.fractionLeft, tween(if (timer is FocusTimer.Running) 900 else 400), label = "sweep")
    val secs = (ui.remaining.toMillis() + 999) / 1000
    val time = "%02d:%02d".format(secs / 60, secs % 60)
    val status = when (timer) {
        is FocusTimer.Running -> stringResource(R.string.focus_ends_at, clock(timer.endsAt, ui.zone))
        is FocusTimer.Paused -> stringResource(R.string.focus_paused)
        is FocusTimer.Idle -> stringResource(R.string.focus_tap_to_start)
    }
    Box(
        Modifier.size(248.dp).clip(CircleShape)
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onPrimary)
            .semantics { contentDescription = "$time, $status" },
        contentAlignment = Alignment.Center,
    ) {
        val track = Tokens.StripFaint
        Canvas(Modifier.fillMaxSize()) {
            val w = 10.dp.toPx()
            val arc = Size(size.width - w, size.height - w)
            val tl = Offset(w / 2, w / 2)
            drawArc(track, 0f, 360f, false, tl, arc, style = Stroke(w))
            if (sweep > 0f) drawArc(ink, -90f, 360f * sweep, false, tl, arc, style = Stroke(w, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(modeName(timer.mode).uppercase(), style = Type.Label.copy(color = ink))
            Text(
                time,
                style = Type.Figures.copy(fontSize = 60.sp, fontWeight = FontWeight.Light, letterSpacing = (-1).sp),
            )
            Text(status, style = Type.Secondary.copy(fontSize = 13.sp))
        }
    }
}

/** One dot per focus session in the cycle; filled = done. */
@Composable
private fun RoundDots(ui: FocusUi) {
    val n = ui.settings.roundsUntilLongBreak
    val done = ui.timer.round.coerceAtMost(n)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(n) { i ->
                val current = i == done && ui.timer.mode == FocusMode.FOCUS && ui.timer !is FocusTimer.Idle
                Box(
                    Modifier.size(9.dp).clip(CircleShape)
                        .background(if (i < done) Tokens.Selected else Tokens.Card)
                        .border(1.dp, if (i < done || current) Tokens.Selected else Tokens.PillBorder, CircleShape),
                )
            }
        }
        Text(
            stringResource(R.string.focus_round, done, n),
            style = Type.Secondary.copy(fontSize = 12.sp),
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun LabelField(ui: FocusUi, label: String, onLabel: (String) -> Unit, enabled: Boolean) {
    val shape = RoundedCornerShape(10.dp)
    val shown = when (val t = ui.timer) {
        is FocusTimer.Running -> t.label.orEmpty()
        is FocusTimer.Paused -> t.label.orEmpty()
        is FocusTimer.Idle -> label
    }
    Box(Modifier.fillMaxWidth().clip(shape).background(Tokens.Inset).padding(horizontal = 14.dp, vertical = 12.dp)) {
        if (shown.isEmpty()) Text(stringResource(R.string.focus_label_hint), style = Type.Body.copy(color = Tokens.TextSecondary))
        BasicTextField(
            value = shown,
            onValueChange = onLabel,
            enabled = enabled,
            singleLine = true,
            textStyle = Type.Body,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    // Recent labels, one tap to reuse (only while idle).
    if (enabled && ui.recentLabels.any { it != label }) {
        LazyRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(ui.recentLabels.filter { it != label }) { Pill(it, selected = false, onClick = { onLabel(it) }) }
        }
    }
}

@Composable
private fun TodayCard(ui: FocusUi) {
    val goal = ui.settings.dailyGoal
    val done = ui.completedToday
    MCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(
                progress = done.toFloat() / goal,
                size = 64.dp,
                stroke = 7.dp,
                center = { Text("$done/$goal", style = Type.BodyStrong.copy(fontSize = 15.sp)) },
            )
            Column(Modifier.padding(start = 16.dp).weight(1f)) {
                Text(stringResource(R.string.focus_today), style = Type.CardTitle.copy(fontWeight = FontWeight.Normal))
                Text(
                    stringResource(R.string.focus_today_line, done, goal, durationText(ui.focusMinutesToday)),
                    style = Type.Secondary,
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        WeekBars(ui)
    }
}

@Composable
private fun WeekBars(ui: FocusUi) {
    val names = stringArrayResource(R.array.weekdays_min)
    val max = (ui.week.maxOfOrNull { it.second } ?: 0).coerceAtLeast(ui.settings.focusMin)
    Row(Modifier.fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        for ((day, minutes) in ui.week) {
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Text(if (minutes > 0) "$minutes" else "", style = Type.Label.copy(fontSize = 10.sp, letterSpacing = 0.sp))
                Box(
                    Modifier.padding(vertical = 4.dp).width(18.dp).weight(1f, fill = false).fillMaxHeight(),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    val f = minutes.toFloat() / max
                    Box(
                        Modifier.fillMaxWidth().fillMaxHeight(f.coerceIn(0.04f, 1f)).clip(RoundedCornerShape(4.dp))
                            .background(
                                when {
                                    minutes == 0 -> Tokens.StripFaint
                                    day == ui.today -> Tokens.Ink
                                    else -> Tokens.StripMid
                                },
                            ),
                    )
                }
                Text(
                    names[day.dayOfWeek.value - 1],
                    style = Type.Secondary.copy(fontSize = 12.sp, color = if (day == ui.today) Tokens.Ink else Tokens.TextSecondary),
                )
            }
        }
    }
}

@Composable
private fun SessionsCard(ui: FocusUi) {
    MCard(padding = 0.dp) {
        SectionLabel(stringResource(R.string.focus_sessions_today), Modifier.padding(start = 18.dp, top = 16.dp, bottom = 8.dp))
        if (ui.todaySessions.isEmpty()) {
            Text(
                stringResource(R.string.focus_sessions_empty),
                style = Type.Secondary,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
            )
        }
        ui.todaySessions.forEachIndexed { i, s ->
            if (i > 0) HorizontalDivider(color = Tokens.Border, modifier = Modifier.padding(start = 18.dp))
            SessionRow(s, ui)
        }
    }
}

@Composable
private fun SessionRow(s: FocusSession, ui: FocusUi) {
    val f = s.session
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "${clock(f.startedAt, ui.zone)}–${clock(f.endedAt, ui.zone)}",
            style = Type.Figures.copy(fontSize = 14.sp, color = Tokens.TextSecondary),
            modifier = Modifier.width(100.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(f.label ?: modeName(f.mode), style = Type.Body.copy(fontSize = 15.sp), maxLines = 1)
            if (!f.completed) {
                Text(
                    stringResource(R.string.focus_stopped_after, durationText((f.focusedMs / 60_000).toInt())),
                    style = Type.Secondary.copy(fontSize = 12.sp),
                )
            }
        }
        if (f.completed) Icon(Icons.Outlined.Check, stringResource(R.string.focus_completed), tint = Tokens.Positive, modifier = Modifier.size(18.dp))
    }
}
