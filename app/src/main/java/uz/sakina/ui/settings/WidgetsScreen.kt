package uz.sakina.ui.settings

import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import kotlinx.serialization.Serializable
import uz.sakina.R
import uz.sakina.ui.components.ScreenHeader
import uz.sakina.ui.components.screenPadding
import uz.sakina.ui.icons.Cupertino
import uz.sakina.ui.theme.LocalMindfulColors
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type
import uz.sakina.widget.WidgetKind
import uz.sakina.widget.WidgetPalette
import uz.sakina.widget.applyWidgetPreview
import uz.sakina.widget.WidgetPins
import uz.sakina.widget.widgetPreview

@Serializable data object WidgetsRoute

/** The previews' backdrop: the page's own fixed colour, not the theme's (see [WidgetCard]). */
private val Backdrop = androidx.compose.ui.graphics.Color.Black

/** Settings › Widgets: every home-screen widget as it will look, and a tap puts it on the home screen. */
@Composable
fun WidgetsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val canPin = remember { WidgetPins.canPin(context) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    var nothingShown by remember { mutableStateOf(false) }
    /** The widget picked while the permission was missing: added once the person comes back with it allowed. */
    var waiting by remember { mutableStateOf<WidgetKind?>(null) }
    var asking by remember { mutableStateOf(false) }
    var placed by remember { mutableStateOf(WidgetKind.entries.filter { WidgetPins.isPlaced(context, it) }.toSet()) }

    fun pin(kind: WidgetKind) {
        nothingShown = false
        // Android reports a request as sent even when the launcher then shows nothing. Its window takes the screen,
        // so if this page is still in front two seconds later, nothing appeared: say what to do instead.
        if (!WidgetPins.pin(context, kind)) {
            nothingShown = true
        } else {
            scope.launch {
                val left = withTimeoutOrNull(2_000) { lifecycle.currentStateFlow.first { !it.isAtLeast(Lifecycle.State.RESUMED) } }
                if (left == null) nothingShown = true
            }
        }
    }

    // Back from the phone's settings (or the launcher): carry on with the widget picked, if now allowed, and recheck
    // which widgets are on the home screen.
    LaunchedEffect(lifecycle) {
        lifecycle.currentStateFlow.collect { state ->
            if (state != Lifecycle.State.RESUMED) return@collect
            placed = WidgetKind.entries.filter { WidgetPins.isPlaced(context, it) }.toSet()
            val kind = waiting ?: return@collect
            if (WidgetPins.homeScreenAllowed(context)) {
                waiting = null
                pin(kind)
            }
        }
    }
    LaunchedEffect(Unit) { WidgetPins.added.collect { placed = placed + it } }

    WidgetsContent(
        canPin = canPin,
        onAdd = { kind ->
            // Xiaomi's launcher ignores the request until the app may add home-screen shortcuts: ask first.
            if (WidgetPins.homeScreenAllowed(context)) pin(kind) else { waiting = kind; asking = true }
        },
        onBack = onBack,
        placed = placed,
        nothingShown = nothingShown,
        onOpenAppSettings = { WidgetPins.openHomeScreenPermission(context) },
    )
    if (asking) {
        HomeScreenPermissionDialog(
            onAllow = { asking = false; WidgetPins.openHomeScreenPermission(context) },
            onCancel = { asking = false; waiting = null },
        )
    }
}

/** Why the phone's settings are about to open, before they do. */
@Composable
private fun HomeScreenPermissionDialog(onAllow: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.widgets_permission_title), style = Type.Body.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)) },
        text = { Text(stringResource(R.string.widgets_permission_body), style = Type.Body.copy(fontSize = 17.sp, lineHeight = 24.sp)) },
        confirmButton = {
            TextButton(onClick = onAllow) { Text(stringResource(R.string.widgets_permission_allow), style = Type.Body.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold)) }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel), style = Type.Body.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium, color = Tokens.TextSecondary)) }
        },
        containerColor = Tokens.Card,
    )
}

/** [preview] draws one widget; by default each widget's own rendering, as on the home screen ([rememberPreviews]). */
@Composable
fun WidgetsContent(
    canPin: Boolean,
    onAdd: (WidgetKind) -> Unit,
    onBack: (() -> Unit)? = null,
    preview: (@Composable (WidgetKind, Modifier) -> Unit)? = null,
    placed: Set<WidgetKind> = emptySet(),
    nothingShown: Boolean = false,
    onOpenAppSettings: () -> Unit = {},
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // The room inside a card: the list's and the backdrop's 16 dp on each side.
        val previews = rememberPreviews(maxWidth - 64.dp)
        WidgetsList(canPin, onAdd, onBack, preview ?: { kind, modifier -> WidgetPreview(previews, kind, modifier) }, placed, nothingShown, onOpenAppSettings)
    }
}

@Composable
private fun WidgetsList(
    canPin: Boolean,
    onAdd: (WidgetKind) -> Unit,
    onBack: (() -> Unit)?,
    preview: @Composable (WidgetKind, Modifier) -> Unit,
    placed: Set<WidgetKind>,
    nothingShown: Boolean,
    onOpenAppSettings: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.widgets_title), stringResource(R.string.widgets_subtitle)) {
            if (onBack != null) {
                Icon(
                    Cupertino.ChevronBack, stringResource(R.string.cd_back), tint = Tokens.Ink,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(6.dp),
                )
            }
        }
        val list = rememberLazyListState()
        // The help appears at the top; the button tapped may be far below it.
        LaunchedEffect(nothingShown) { if (nothingShown) list.animateScrollToItem(0) }
        LazyColumn(state = list, contentPadding = screenPadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (nothingShown) item { NothingShown(onOpenAppSettings) }
            items(WidgetKind.entries) { kind -> WidgetCard(kind, canPin, kind in placed, { onAdd(kind) }, preview) }
            if (!canPin) {
                item {
                    Text(
                        stringResource(R.string.widgets_manual),
                        style = Type.Secondary.copy(fontSize = 13.sp),
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}

/** The launcher was asked to add a widget and showed nothing: the permission some phones need, or the manual way. */
@Composable
private fun NothingShown(onOpenAppSettings: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Tokens.Card).border(1.dp, Tokens.Border, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.widgets_nothing_title), style = Type.Body.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium))
        Text(stringResource(R.string.widgets_nothing_body), style = Type.Secondary.copy(fontSize = 14.sp))
        Text(
            stringResource(R.string.widgets_open_app_settings),
            style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Tokens.OnSelected),
            modifier = Modifier.clip(CircleShape).background(Tokens.Selected).clickable(onClick = onOpenAppSettings)
                .padding(horizontal = 16.dp, vertical = 9.dp),
        )
    }
}

@Composable
private fun WidgetCard(kind: WidgetKind, canPin: Boolean, placed: Boolean, onAdd: () -> Unit, preview: @Composable (WidgetKind, Modifier) -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Tokens.Card).border(1.dp, Tokens.Border, shape)
            .then(if (canPin) Modifier.clickable(onClick = onAdd) else Modifier),
    ) {
        // A fixed pure black, like the setup's photo pages, stands in for a wallpaper: light widgets stand out, and
        // in dark mode the near-black widgets still keep their edges (a theme colour could match them).
        Box(Modifier.fillMaxWidth().background(Backdrop).padding(16.dp), contentAlignment = Alignment.Center) {
            preview(kind, Modifier)
            // The preview is the live widget, buttons and all, and its sample tasks have ids of their own: catch
            // every touch so none of them reaches a widget action (a tap adds the widget instead).
            Box(
                Modifier.matchParentSize().pointerInput(canPin) {
                    detectTapGestures { if (canPin) onAdd() }
                },
            )
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(kind.title), style = Type.Body.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium), modifier = Modifier.weight(1f))
                Text(kind.cells, style = Type.Secondary.copy(fontSize = 13.sp))
            }
            Text(stringResource(kind.description), style = Type.Secondary.copy(fontSize = 13.sp))
            if (canPin) {
                Spacer(Modifier.size(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(if (placed) R.string.widgets_add_another else R.string.widgets_add),
                        style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Tokens.OnSelected),
                        modifier = Modifier.clip(CircleShape).background(Tokens.Selected).clickable(onClick = onAdd)
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                    )
                    if (placed) {
                        // Already on the home screen (one more can still be added, at another size, say).
                        Spacer(Modifier.size(12.dp))
                        Icon(Cupertino.CheckmarkCircleFill, null, tint = Tokens.Positive, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text(stringResource(R.string.widgets_on_home), style = Type.Secondary.copy(fontSize = 13.sp))
                    }
                }
            }
        }
    }
}

/**
 * One background thread for drawing previews. Glance's composition must stay on one thread: on a pool, drawing and
 * copying a widget's views could run at once and fail (ConcurrentModificationException in RemoteViewsRoot.copy).
 */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
private val PreviewThread = Dispatchers.Default.limitedParallelism(1)

/** Each widget's preview, sized for a card [width] wide, being drawn or drawn. */
private class Previews(val sizes: Map<WidgetKind, DpSize>, val views: Map<WidgetKind, State<RemoteViews?>>)

/**
 * Draws all three widgets as soon as the page opens, one after another off the main thread, and keeps them while it
 * stays open. Drawing each only when its card scrolled into view left the last one, Pomodoro, blank for a while,
 * and again every time it scrolled away and back. They are drawn by their own code with the picker's sample data,
 * at their home-screen size (narrower if the card is), in the app's current theme, as the widgets themselves are.
 */
@Composable
private fun rememberPreviews(width: Dp): Previews {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val colors = LocalMindfulColors.current
    val sizes = remember(width) {
        // Narrower if the card is, but never shorter: the widget lays itself out for the room it gets.
        WidgetKind.entries.associateWith { DpSize(min(width, it.size.width), it.size.height) }
    }
    val views = WidgetKind.entries.associateWith { kind ->
        produceState<RemoteViews?>(null, kind, sizes, configuration, colors) {
            value = withContext(PreviewThread) { widgetPreview(context, kind, sizes.getValue(kind), WidgetPalette.fixed(colors)) }
        }
    }
    return Previews(sizes, views)
}

/** One widget's preview, or a card-shaped placeholder of the same size while it is being drawn. */
@Composable
private fun WidgetPreview(previews: Previews, kind: WidgetKind, modifier: Modifier = Modifier) {
    val size = previews.sizes.getValue(kind)
    val views = previews.views.getValue(kind).value
    if (views == null) {
        Box(modifier.size(size).clip(RoundedCornerShape(24.dp)).background(Tokens.Card.copy(alpha = 0.12f)))
        return
    }
    AndroidView(
        factory = { FrameLayout(it) },
        update = { frame ->
            frame.removeAllViews()
            frame.addView(applyWidgetPreview(views, frame))
        },
        modifier = modifier.size(size),
    )
}
