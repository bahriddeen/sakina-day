package uz.sakina.ui.habits

import uz.sakina.ui.icons.Cupertino
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import uz.sakina.R
import uz.sakina.planner.HabitSummary
import uz.sakina.ui.components.CardShape
import uz.sakina.ui.components.ModalHeader
import uz.sakina.ui.icons.IconTile
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

@Serializable data object HabitsReorderRoute

@Composable
fun HabitsReorderScreen(onBack: () -> Unit, vm: HabitsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    HabitsReorderContent(ui?.habits, onClose = onBack, onDone = { vm.reorder(it); onBack() })
}

/**
 * Drag a habit's handle to move it; the dragged row lifts with a shadow. Done saves the new order ([onDone] gets
 * the habits' ids in it), × leaves the order as it was.
 */
@Composable
fun HabitsReorderContent(habits: List<HabitSummary>?, onClose: () -> Unit, onDone: (List<Long>) -> Unit) {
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
        ModalHeader(
            stringResource(R.string.habits_reorder_title), stringResource(R.string.close), stringResource(R.string.done),
            onClose = onClose,
            onAction = {
                val ids = order.map { it.activity.id }
                if (ids != habits?.map { it.activity.id }) onDone(ids) else onClose()
            },
        )
        LazyColumn(state = listState, contentPadding = uz.sakina.ui.components.screenPadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "hint") {
                Text(stringResource(R.string.habits_reorder_subtitle), style = Type.Secondary, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
            }
            items(order, key = { it.activity.id }) { h ->
                ReorderableItem(reorder, key = h.activity.id) { dragging ->
                    val elevation by animateDpAsState(if (dragging) 8.dp else 0.dp, label = "lift")
                    Row(
                        Modifier.fillMaxWidth()
                            .shadow(elevation, CardShape)
                            .clip(CardShape)
                            .background(Tokens.Card)
                            .border(1.dp, Tokens.Border, CardShape)
                            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconTile(h.activity.iconKey, h.activity.colorKey, h.activity.category, size = 40.dp, shape = CircleShape)
                        Text(h.activity.title, style = Type.TaskTitle, modifier = Modifier.padding(start = 14.dp).weight(1f))
                        Icon(
                            Cupertino.DragDots, stringResource(R.string.habits_reorder_handle), tint = Tokens.Label,
                            modifier = Modifier
                                .draggableHandle(onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) })
                                .padding(14.dp)
                                .size(22.dp),
                        )
                    }
                }
            }
        }
    }
}
