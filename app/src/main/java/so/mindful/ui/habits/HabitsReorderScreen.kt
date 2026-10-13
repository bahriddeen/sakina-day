package so.mindful.ui.habits

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.serialization.Serializable
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import so.mindful.R
import so.mindful.planner.HabitSummary
import so.mindful.ui.components.CardShape
import so.mindful.ui.components.ScreenHeader
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

@Serializable data object HabitsReorderRoute

@Composable
fun HabitsReorderScreen(onBack: () -> Unit, vm: HabitsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    HabitsReorderContent(ui?.habits, onBack = onBack, onOrder = vm::reorder)
}

/** Drag the handle to move a habit; the order is saved when a drag ends. */
@Composable
fun HabitsReorderContent(habits: List<HabitSummary>?, onBack: () -> Unit, onOrder: (List<Long>) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val order = remember { mutableStateListOf<HabitSummary>() }
    LaunchedEffect(habits) {
        // Take the saved order once, and again only if habits were added or removed elsewhere.
        if (habits != null && (order.isEmpty() || order.map { it.activity.id }.toSet() != habits.map { it.activity.id }.toSet())) {
            order.clear(); order.addAll(habits)
        }
    }
    val listState = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val a = order.indexOfFirst { it.activity.id == from.key }
        val b = order.indexOfFirst { it.activity.id == to.key }
        if (a < 0 || b < 0) return@rememberReorderableLazyListState
        order.add(b, order.removeAt(a))
        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.habits_reorder_title), stringResource(R.string.habits_reorder_subtitle)) {
            Icon(
                Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), tint = Tokens.Ink,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(6.dp),
            )
        }
        LazyColumn(state = listState, contentPadding = so.mindful.ui.components.screenPadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(order, key = { it.activity.id }) { h ->
                ReorderableItem(reorder, key = h.activity.id) { dragging ->
                    Row(
                        Modifier.fillMaxWidth()
                            .shadow(if (dragging) 8.dp else 0.dp, CardShape)
                            .clip(CardShape)
                            .background(Tokens.Card)
                            .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(h.activity.title, style = Type.TaskTitle, modifier = Modifier.weight(1f))
                        Icon(
                            Icons.Outlined.DragHandle, stringResource(R.string.habits_reorder_handle), tint = Tokens.Label,
                            modifier = Modifier
                                .draggableHandle(
                                    onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) },
                                    onDragStopped = { onOrder(order.map { it.activity.id }) },
                                )
                                .padding(14.dp)
                                .size(22.dp),
                        )
                    }
                }
            }
        }
    }
}
