package uz.sakina.alarm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.ZoneId
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import uz.sakina.R
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.AlarmTime
import uz.sakina.alarm.RingPhase
import uz.sakina.ui.LocalWeekStart
import uz.sakina.ui.clock
import uz.sakina.ui.components.AppSnackbarHost
import uz.sakina.ui.icons.Cupertino

@Serializable object AlarmListRoute

@Composable
fun AlarmListScreen(onBack: () -> Unit, onOpen: (Long) -> Unit, onOpenHealth: () -> Unit, vm: AlarmListViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var blocked by remember { mutableStateOf(false) }
    // Read again on coming back from the phone's settings.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { blocked = AlarmHealth.blocks(AlarmHealth.read(context)).isNotEmpty() }
    val snackbar = remember { SnackbarHostState() }
    AlarmMessageEffect(vm.message.collectAsStateWithLifecycle().value, snackbar, vm::shown, vm::undo)
    Box(Modifier.fillMaxSize()) {
        AlarmListContent(
            ui, blocked && !ui.isEmpty, onBack, onAdd = { onOpen(0) }, onOpen = { if (vm.mayEdit(it)) onOpen(it) },
            onToggle = vm::toggle, onDelete = vm::delete, onAddFajr = vm::addFajr, onOpenHealth = onOpenHealth,
        )
        AppSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}

/** Shows what the view models have to say, once. */
@Composable
fun AlarmMessageEffect(message: AlarmMessage?, snackbar: SnackbarHostState, onShown: () -> Unit, onUndo: (Alarm) -> Unit) {
    val context = LocalContext.current
    val res = androidx.compose.ui.platform.LocalResources.current
    LaunchedEffect(message) {
        if (message == null) return@LaunchedEffect
        val text = when (message) {
            is AlarmMessage.RingsIn -> AlarmText(context).ringsIn(message.time)
            is AlarmMessage.Deleted -> res.getString(R.string.alarm_deleted)
            AlarmMessage.Locked -> res.getString(R.string.alarm_locked)
            AlarmMessage.TooMany -> res.getString(R.string.alarm_too_many)
            AlarmMessage.TooManyCodes -> res.getString(R.string.alarm_code_too_many)
            AlarmMessage.NoCity -> res.getString(R.string.alarm_no_city)
            AlarmMessage.TestSoon -> res.getString(R.string.alarm_test_soon)
        }
        val result = snackbar.showSnackbar(text, (message as? AlarmMessage.Deleted)?.let { res.getString(R.string.undo) })
        if (result == SnackbarResult.ActionPerformed && message is AlarmMessage.Deleted) onUndo(message.alarm)
        onShown()
    }
}

@Composable
fun AlarmListContent(
    ui: AlarmListUi,
    blocked: Boolean,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    onToggle: (Long, Boolean) -> Unit,
    onDelete: (Long) -> Unit,
    onAddFajr: () -> Unit,
    onOpenHealth: () -> Unit,
    zone: ZoneId = ZoneId.systemDefault(),
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    val edit = editing && !ui.isEmpty
    Column(Modifier.fillMaxSize().background(AlarmColors.Page)) {
        AlarmTopBar(
            title = null,
            left = {
                AlarmBarIcon(Cupertino.ChevronBack, stringResource(R.string.cd_back), onClick = onBack)
                if (!ui.isEmpty) AlarmBarText(stringResource(if (edit) R.string.done else R.string.alarm_edit)) { editing = !edit }
            },
            right = { AlarmBarIcon(Cupertino.Plus, stringResource(R.string.alarm_add), onClick = onAdd) },
        )
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
        ) {
            item(key = "title") {
                Text(stringResource(R.string.alarm_list), style = AlarmType.LargeTitle, color = AlarmColors.Ink, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp))
            }
            if (blocked) item(key = "blocked") {
                AlarmGroup(Modifier.padding(vertical = 6.dp)) {
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpenHealth).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Cupertino.BellSlash, null, tint = AlarmColors.Danger, modifier = Modifier.size(24.dp))
                        Text(stringResource(R.string.alarm_blocked), style = AlarmType.Headline, color = AlarmColors.Ink, modifier = Modifier.weight(1f))
                        Icon(Cupertino.ChevronForward, null, tint = AlarmColors.Tertiary, modifier = Modifier.size(17.dp))
                    }
                }
            }
            section("prayer", R.string.alarm_section_prayer, ui.prayer, edit, ui.hasCity, zone, onOpen, onToggle, onDelete)
            section("other", R.string.alarm_section_other, ui.other, edit, ui.hasCity, zone, onOpen, onToggle, onDelete)
            if (ui.loaded && ui.isEmpty) item(key = "none") { NoAlarms(ui.hasCity, onAddFajr) }
        }
    }
}

private fun LazyListScope.section(
    key: String, title: Int, rows: List<AlarmRow>, editing: Boolean, hasCity: Boolean, zone: ZoneId,
    onOpen: (Long) -> Unit, onToggle: (Long, Boolean) -> Unit, onDelete: (Long) -> Unit,
) {
    if (rows.isEmpty()) return
    item(key = "$key-title") {
        Text(stringResource(title), style = AlarmType.Section, color = AlarmColors.Ink, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp))
    }
    itemsIndexed(rows, key = { _, r -> r.alarm.id }) { i, row ->
        val shape = RoundedCornerShape(
            topStart = if (i == 0) 14.dp else 0.dp, topEnd = if (i == 0) 14.dp else 0.dp,
            bottomStart = if (i == rows.lastIndex) 14.dp else 0.dp, bottomEnd = if (i == rows.lastIndex) 14.dp else 0.dp,
        )
        Column(Modifier.animateItem().padding(horizontal = 16.dp).clip(shape).background(AlarmColors.Card)) {
            AlarmListRow(row, editing, hasCity, zone, { onOpen(row.alarm.id) }, { onToggle(row.alarm.id, it) }, { onDelete(row.alarm.id) })
            if (i < rows.lastIndex) AlarmSeparator()
        }
    }
}

@Composable
private fun AlarmListRow(row: AlarmRow, editing: Boolean, hasCity: Boolean, zone: ZoneId, onOpen: () -> Unit, onToggle: (Boolean) -> Unit, onDelete: () -> Unit) {
    val a = row.alarm
    val text = AlarmText(LocalContext.current)
    val title = text.title(a)
    val deleteLabel = stringResource(R.string.alarm_delete_cd, title)
    val swipe = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    SwipeToDismissBox(
        swipe, enableDismissFromStartToEnd = false, gesturesEnabled = !row.locked && !editing,
        onDismiss = { if (it == SwipeToDismissBoxValue.EndToStart) onDelete(); scope.launch { swipe.reset() } },
        backgroundContent = {
            // Only while it is pulled: behind a resting row the red shows through its rounded corners.
            if (swipe.dismissDirection == SwipeToDismissBoxValue.EndToStart) Box(Modifier.fillMaxSize().background(AlarmColors.Danger).padding(horizontal = 24.dp), contentAlignment = Alignment.CenterEnd) {
                Icon(Cupertino.Trash, null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
        },
    ) {
        Row(
            Modifier.fillMaxWidth().background(AlarmColors.Card).clickable(role = Role.Button, onClick = onOpen)
                .semantics { customActions = listOf(CustomAccessibilityAction(deleteLabel) { onDelete(); true }) }
                .padding(start = if (editing) 4.dp else 16.dp, end = 16.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (editing) {
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onDelete).semantics { contentDescription = deleteLabel }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(24.dp).clip(CircleShape).background(AlarmColors.Danger), contentAlignment = Alignment.Center) {
                        Icon(Cupertino.Minus, null, tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
            val dim = if (a.enabled) AlarmColors.Ink else AlarmColors.Secondary
            Column(Modifier.weight(1f)) {
                Text(row.time ?: "––:––", style = AlarmType.RowTime, color = dim, maxLines = 1)
                Text(line(a, title, text), style = AlarmType.Subhead, color = dim)
                if (a.isHard) Text(text.hardWith(a.tasks), style = AlarmType.Subhead, color = if (a.enabled) AlarmColors.Accent else AlarmColors.Secondary)
                val state = stateOf(row, zone)
                if (state != null) Text(state, style = AlarmType.Subhead, color = AlarmColors.Accent)
                else if (row.time == null && !hasCity) Text(stringResource(R.string.alarm_no_city), style = AlarmType.Subhead, color = AlarmColors.Danger)
            }
            AlarmSwitch(a.enabled, onToggle, Modifier.padding(start = 12.dp).semantics { contentDescription = title }, enabled = !row.locked)
        }
    }
}

/** "Fajr, 20 min before · every day"; a label of its own comes first. */
@Composable
private fun line(a: Alarm, title: String, text: AlarmText): String {
    val time = a.time
    return listOfNotNull(
        title,
        if (time is AlarmTime.AtPrayer && a.label.isNotBlank()) text.time(time) else null,
        text.days(a.days, LocalWeekStart.current),
    ).joinToString(" · ")
}

@Composable
private fun stateOf(row: AlarmRow, zone: ZoneId): String? {
    val s = row.session ?: return null
    val until = s.until?.let { clock(it, zone) }
    return when (s.phase) {
        RingPhase.RINGING, RingPhase.CHECKING, RingPhase.QUEUED -> stringResource(R.string.alarm_ringing_now)
        RingPhase.SNOOZED -> stringResource(R.string.alarm_snoozed_until, until.orEmpty())
        RingPhase.PAUSED -> stringResource(R.string.alarm_rings_again, until.orEmpty())
        RingPhase.WAITING -> stringResource(R.string.alarm_will_ask, until.orEmpty())
    }
}

@Composable
private fun NoAlarms(hasCity: Boolean, onAddFajr: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Cupertino.Alarm, null, tint = AlarmColors.Tertiary, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(14.dp))
        Text(stringResource(R.string.alarm_none), style = AlarmType.Section, color = AlarmColors.Ink)
        if (!hasCity) return@Column
        Text(
            stringResource(R.string.alarm_none_text), style = AlarmType.Subhead, color = AlarmColors.Secondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
        )
        AlarmGroup(Modifier.padding(top = 8.dp)) {
            val text = AlarmText(LocalContext.current)
            AlarmRowItem(
                stringResource(R.string.alarm_suggest_fajr),
                supporting = text.time(AlarmTime.AtPrayer(uz.sakina.alarm.AlarmAnchor.FAJR, -20)) + " · " + stringResource(R.string.alarm_every_day),
                onClick = onAddFajr,
                trailing = {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(AlarmColors.AccentFill), contentAlignment = Alignment.Center) {
                        Icon(Cupertino.Plus, null, tint = AlarmColors.OnAccent, modifier = Modifier.size(18.dp))
                    }
                },
            )
        }
    }
}
