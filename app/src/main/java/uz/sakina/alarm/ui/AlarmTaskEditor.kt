package uz.sakina.alarm.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlin.random.Random
import uz.sakina.R
import uz.sakina.alarm.AlarmLimits
import uz.sakina.alarm.AlarmTask
import uz.sakina.alarm.MathLevel
import uz.sakina.alarm.ShakeStrength
import uz.sakina.alarm.data.AlarmCode
import uz.sakina.alarm.task.MathProblems
import uz.sakina.alarm.ui.ring.CameraScanner
import uz.sakina.alarm.ui.ring.Motion
import uz.sakina.alarm.ui.ring.PhoneMotion
import uz.sakina.alarm.ui.ring.Scanner
import uz.sakina.alarm.ui.ring.TaskBody
import uz.sakina.alarm.ui.ring.TorchButton
import uz.sakina.ui.components.ConfirmDialog
import uz.sakina.ui.icons.Cupertino

/** One task's settings. */
@Composable
fun AlarmTaskPage(
    task: AlarmTask,
    codes: List<AlarmCode>,
    onChange: (AlarmTask) -> Unit,
    onTry: () -> Unit,
    onRemove: () -> Unit,
    onScan: () -> Unit,
    onDeleteCode: (Long) -> Unit,
    usedBy: suspend (Long) -> Int,
    onBack: () -> Unit,
) {
    val text = AlarmText(LocalContext.current)
    Column(Modifier.fillMaxSize().background(AlarmColors.Page)) {
        AlarmTopBar(text.taskName(task), left = { AlarmBarIcon(Cupertino.ChevronBack, stringResource(R.string.cd_back), onClick = onBack) })
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 24.dp).navigationBarsPadding()) {
            when (task) {
                is AlarmTask.Math -> {
                    AlarmHeader(stringResource(R.string.alarm_difficulty))
                    AlarmSegments(MathLevel.entries.map { it to text.level(it) }, task.level, Modifier.padding(horizontal = 16.dp)) { onChange(task.copy(level = it)) }
                    val example = remember(task.level) { MathProblems.next(task.level, Random(task.level.ordinal + 4)).text }
                    AlarmFooter(stringResource(R.string.alarm_example, example))
                    Gap(14)
                    AlarmGroup { AlarmStepper(stringResource(R.string.alarm_how_many), task.count, (1..10).toList(), { "$it" }) { onChange(task.copy(count = it)) } }
                }
                is AlarmTask.Shake -> {
                    AlarmHeader(stringResource(R.string.alarm_strength))
                    AlarmSegments(ShakeStrength.entries.map { it to text.strength(it) }, task.strength, Modifier.padding(horizontal = 16.dp)) { onChange(task.copy(strength = it)) }
                    Gap(14)
                    AlarmGroup { AlarmStepper(stringResource(R.string.alarm_how_many), task.count, (10..200 step 10).toList(), { "$it" }) { onChange(task.copy(count = it)) } }
                }
                is AlarmTask.Steps -> AlarmGroup {
                    AlarmStepper(stringResource(R.string.alarm_how_many), task.count, (10..100 step 5).toList(), { "$it" }) { onChange(task.copy(count = it)) }
                }
                is AlarmTask.Memory -> {
                    AlarmHeader(stringResource(R.string.alarm_board))
                    AlarmSegments((3..5).map { it to text.board(it) }, task.size, Modifier.padding(horizontal = 16.dp)) { onChange(task.copy(size = it)) }
                    Gap(14)
                    AlarmGroup { AlarmStepper(stringResource(R.string.alarm_rounds), task.rounds, (1..5).toList(), { "$it" }) { onChange(task.copy(rounds = it)) } }
                }
                is AlarmTask.Typing -> {
                    AlarmHeader(stringResource(R.string.alarm_phrase))
                    AlarmTextField(task.phrase, stringResource(R.string.alarm_phrase_default), AlarmLimits.PHRASE, Modifier.padding(horizontal = 16.dp)) { onChange(task.copy(phrase = it)) }
                    Gap(14)
                    AlarmGroup { AlarmStepper(stringResource(R.string.alarm_times), task.times, (1..5).toList(), { "$it" }) { onChange(task.copy(times = it)) } }
                }
                is AlarmTask.Code -> CodeChoice(task, codes, onChange, onScan, onDeleteCode, usedBy)
            }
            Gap(22)
            AlarmGroup {
                AlarmRowItem(stringResource(R.string.alarm_try), color = AlarmColors.Accent, onClick = onTry)
                AlarmSeparator()
                AlarmRowItem(stringResource(R.string.alarm_remove_task), color = AlarmColors.Danger, onClick = onRemove)
            }
        }
    }
}

@Composable
private fun CodeChoice(
    task: AlarmTask.Code, codes: List<AlarmCode>, onChange: (AlarmTask) -> Unit, onScan: () -> Unit, onDelete: (Long) -> Unit, usedBy: suspend (Long) -> Int,
) {
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    AlarmHeader(stringResource(R.string.alarm_codes))
    AlarmGroup {
        for (code in codes) {
            val on = code.id in task.codeIds
            AlarmCheckRow(code.name, on, { onChange(task.copy(codeIds = if (on) task.codeIds - code.id else task.codeIds + code.id)) }) {
                Box(Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button) { deleting = code.id }, contentAlignment = Alignment.Center) {
                    Icon(Cupertino.Trash, stringResource(R.string.alarm_delete_cd, code.name), tint = AlarmColors.Secondary, modifier = Modifier.size(18.dp))
                }
            }
            AlarmSeparator()
        }
        AlarmRowItem(stringResource(R.string.alarm_code_add), color = AlarmColors.Accent, onClick = onScan)
    }
    AlarmFooter(stringResource(R.string.alarm_codes_hint))
    val id = deleting
    if (id != null) {
        var used by remember(id) { mutableStateOf<Int?>(null) }
        LaunchedEffect(id) { used = usedBy(id) }
        val n = used
        if (n != null) ConfirmDialog(
            title = stringResource(R.string.alarm_code_delete_title),
            body = if (n == 0) stringResource(R.string.alarm_code_delete_text) else pluralStringResource(R.plurals.alarm_code_used, n, n),
            confirm = stringResource(R.string.delete),
            onConfirm = { onDelete(id); deleting = null },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
fun AlarmTextField(value: String, hint: String, limit: Int, modifier: Modifier = Modifier, focus: FocusRequester? = null, onChange: (String) -> Unit) {
    // Its own copy while typing: the draft comes back a frame later and would move the cursor.
    var text by remember { mutableStateOf(value) }
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AlarmColors.Card).padding(horizontal = 16.dp, vertical = 14.dp)) {
        if (text.isEmpty()) Text(hint, style = AlarmType.Body, color = AlarmColors.Secondary)
        BasicTextField(
            text, { if (it.length <= limit) { text = it; onChange(it) } }, textStyle = AlarmType.Body.copy(color = AlarmColors.Ink), cursorBrush = SolidColor(AlarmColors.Accent),
            singleLine = true, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().then(if (focus != null) Modifier.focusRequester(focus) else Modifier),
        )
    }
}

/** A task as it will be when it rings, to try out: black, with × to leave. */
@Composable
fun AlarmTryPage(task: AlarmTask, codes: List<AlarmCode>, motion: Motion? = null, scanner: Scanner = CameraScanner, onClose: () -> Unit) {
    val context = LocalContext.current
    val phone = remember { motion ?: PhoneMotion(context) }
    var broken by remember { mutableStateOf(false) }
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().background(RingColors.Page).systemBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(AlarmText(context).taskName(task), style = AlarmType.Headline, color = RingColors.Secondary, modifier = Modifier.weight(1f))
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose), contentAlignment = Alignment.Center) {
                Icon(Cupertino.Xmark, stringResource(R.string.close), tint = RingColors.Ink, modifier = Modifier.size(20.dp))
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (broken) {
                Text(stringResource(R.string.alarm_instead), style = AlarmType.Body, color = RingColors.Accent, textAlign = TextAlign.Center)
            } else {
                val ready = if (task is AlarmTask.Typing && task.phrase.isBlank()) task.copy(phrase = stringResource(R.string.alarm_phrase_default)) else task
                TaskBody(
                    ready, codes.associate { it.id to it.value }, codes.associate { it.id to it.name }, phone, scanner, remember { Random(System.nanoTime()) },
                    onProgress = {}, onDone = onClose, onBroken = { broken = true },
                )
            }
        }
    }
}

/**
 * Scans a new code and names it. The camera permission is asked for here, never while an alarm rings. A code has to be
 * read twice alike: a single look can misread stripes in a curtain as one.
 */
@Composable
fun AlarmScanPage(codes: List<AlarmCode>, onFound: (name: String, value: String) -> Unit, onClose: () -> Unit, scanner: Scanner = CameraScanner, allowedAlready: Boolean? = null) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(allowedAlready ?: CameraScanner.allowed(context)) }
    var asked by rememberSaveable { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var value by rememberSaveable { mutableStateOf<String?>(null) }
    var last by remember { mutableStateOf("") }
    var times by remember { mutableIntStateOf(0) }
    var torch by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it; asked = true }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (allowedAlready == null) allowed = CameraScanner.allowed(context) }
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().background(AlarmColors.Page)) {
        AlarmTopBar(stringResource(R.string.alarm_code_add), left = { AlarmRoundIcon(Cupertino.Xmark, stringResource(R.string.close), filled = false, onClick = onClose) })
        val found = value
        when {
            found != null -> NameCode(codes.firstOrNull { it.value == found }?.name.orEmpty()) { onFound(it, found) }
            !allowed -> Column(Modifier.fillMaxSize().padding(24.dp).navigationBarsPadding()) {
                Text(stringResource(R.string.alarm_camera_why), style = AlarmType.Body, color = AlarmColors.Ink)
                Spacer(Modifier.height(20.dp))
                // Refused once already: Android may not ask again, so the phone's settings are offered.
                if (!asked) AlarmWideButton(stringResource(R.string.alarm_camera_allow)) { ask.launch(Manifest.permission.CAMERA) }
                else AlarmWideButton(stringResource(R.string.alarm_camera_settings)) {
                    runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))) }
                }
            }
            failed -> Text(stringResource(R.string.alarm_camera_failed), style = AlarmType.Body, color = AlarmColors.Ink, modifier = Modifier.padding(24.dp))
            else -> Column(Modifier.fillMaxSize().padding(16.dp).navigationBarsPadding()) {
                Text(stringResource(R.string.alarm_code_point), style = AlarmType.Body, color = AlarmColors.Secondary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(AlarmColors.Fill).border(1.dp, AlarmColors.Separator, RoundedCornerShape(20.dp)), contentAlignment = Alignment.BottomCenter) {
                    scanner.Show(
                        torch,
                        onCode = { code ->
                            times = if (code == last) times + 1 else 1
                            last = code
                            if (times >= 2) value = code
                        },
                        onBroken = { failed = true },
                        modifier = Modifier.fillMaxSize(),
                    )
                    TorchButton(torch, Modifier.padding(16.dp)) { torch = !torch }
                }
            }
        }
    }
}

@Composable
private fun NameCode(known: String, onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(known) }
    val hint = stringResource(R.string.alarm_code_name_hint)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(Modifier.fillMaxSize().imePadding().padding(16.dp)) {
        Text(stringResource(R.string.alarm_code_name), style = AlarmType.Section, color = AlarmColors.Ink, modifier = Modifier.padding(bottom = 12.dp))
        AlarmTextField(name, hint, AlarmLimits.LABEL, focus = focus) { name = it }
        Spacer(Modifier.height(16.dp))
        AlarmWideButton(stringResource(R.string.save)) { onSave(name.trim().ifEmpty { hint }) }
    }
}
