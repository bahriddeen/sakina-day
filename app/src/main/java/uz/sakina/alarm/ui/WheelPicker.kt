package uz.sakina.alarm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The iPhone's wheel: five rows, the middle one chosen; drag, fling or tap a row. [endless] wheels go round (hours,
 * minutes). TalkBack reads it as one adjustable control named [label].
 */
@Composable
fun WheelPicker(items: List<String>, selected: Int, onSelect: (Int) -> Unit, label: String, modifier: Modifier = Modifier, endless: Boolean = false) {
    val density = LocalDensity.current
    val row: Dp = with(density) { 40.dp * fontScale.coerceIn(1f, 1.5f) }
    // "Last third of the night" has to fit half the width of a phone.
    val longest = remember(items) { items.maxOf { it.length } }
    val count = if (endless) items.size * ROUNDS else items.size
    val start = if (endless) items.size * (ROUNDS / 2) + selected else selected
    val list = rememberLazyListState(start)
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val rowPx = with(density) { row.toPx() }
    val centre by remember { derivedStateOf { list.firstVisibleItemIndex + if (list.firstVisibleItemScrollOffset > rowPx / 2) 1 else 0 } }
    val current by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)

    // Where it comes to rest is the choice.
    LaunchedEffect(list, items.size) {
        snapshotFlow { list.isScrollInProgress }.distinctUntilChanged().drop(1).filter { !it }.map { centre.mod(items.size) }.collect { if (it != current) select(it) }
    }
    LaunchedEffect(list) { snapshotFlow { centre }.drop(1).distinctUntilChanged().collect { if (list.isScrollInProgress) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) } }
    // Changed from outside (TalkBack, another wheel, the alarm being read): go there.
    LaunchedEffect(selected, items.size) {
        if (!list.isScrollInProgress && centre.mod(items.size) != selected) list.scrollToItem(if (endless) centre - centre.mod(items.size) + selected else selected)
    }

    Box(
        modifier.height(row * 5).testTag("wheel:$label").clearAndSetSemantics {
            contentDescription = label
            stateDescription = items[selected]
            progressBarRangeInfo = ProgressBarRangeInfo(selected.toFloat(), 0f..items.lastIndex.toFloat(), (items.size - 2).coerceAtLeast(0))
            setProgress { target -> select(target.roundToInt().coerceIn(0, items.lastIndex)); true }
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxWidth().height(row).clip(RoundedCornerShape(10.dp)).background(AlarmColors.Fill))
        LazyColumn(
            state = list, flingBehavior = rememberSnapFlingBehavior(list), contentPadding = PaddingValues(vertical = row * 2),
            modifier = Modifier.fillMaxWidth().height(row * 5),
        ) {
            items(count) { i ->
                Box(
                    Modifier.fillMaxWidth().height(row).clickable(interactionSource = null, indication = null) { scope.launch { list.animateScrollToItem(i) } }
                        .graphicsLayer {
                            val away = abs((i - list.firstVisibleItemIndex) - list.firstVisibleItemScrollOffset / rowPx)
                            alpha = (1f - away * 0.32f).coerceIn(0.12f, 1f)
                            val s = (1f - away * 0.07f).coerceIn(0.7f, 1f)
                            scaleX = s; scaleY = s
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        items[i.mod(items.size)], style = if (longest > 16) AlarmType.WheelSmall else AlarmType.Wheel, color = AlarmColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        }
    }
}

private const val ROUNDS = 400
