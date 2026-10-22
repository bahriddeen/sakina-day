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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import uz.sakina.widget.canPinWidgets
import uz.sakina.widget.pinWidget
import uz.sakina.widget.widgetPreview

@Serializable data object WidgetsRoute

/** The previews' backdrop: the page's own fixed colour, not the theme's (see [WidgetCard]). */
private val Backdrop = androidx.compose.ui.graphics.Color.Black

/** Settings › Widgets: every home-screen widget as it will look, and a tap puts it on the home screen. */
@Composable
fun WidgetsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val canPin = remember { canPinWidgets(context) }
    WidgetsContent(
        canPin = canPin,
        onAdd = { pinWidget(context, it) },
        onBack = onBack,
    )
}

/** [preview] draws one widget: by default the widget's own rendering, as on the home screen. */
@Composable
fun WidgetsContent(
    canPin: Boolean,
    onAdd: (WidgetKind) -> Unit,
    onBack: (() -> Unit)? = null,
    preview: @Composable (WidgetKind, Modifier) -> Unit = { kind, modifier -> WidgetPreview(kind, modifier) },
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
        LazyColumn(contentPadding = screenPadding(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            items(WidgetKind.entries) { kind -> WidgetCard(kind, canPin, { onAdd(kind) }, preview) }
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

@Composable
private fun WidgetCard(kind: WidgetKind, canPin: Boolean, onAdd: () -> Unit, preview: @Composable (WidgetKind, Modifier) -> Unit) {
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
                Text(
                    stringResource(R.string.widgets_add),
                    style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Tokens.OnSelected),
                    modifier = Modifier.clip(CircleShape).background(Tokens.Selected).clickable(onClick = onAdd)
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                )
            }
        }
    }
}

/**
 * The widget drawn by its own code with sample data, at its home-screen size (narrower if the card is), in the
 * app's current theme, as the widget itself will be.
 */
@Composable
private fun WidgetPreview(kind: WidgetKind, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    // In the colours the app shows now: the widget on the home screen will use the same theme.
    val palette = WidgetPalette.fixed(LocalMindfulColors.current)
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val width = min(maxWidth, kind.size.width)
        // Narrower if the card is, but never shorter: the widget lays itself out for the room it gets.
        val size = DpSize(width, kind.size.height)
        val views by produceState<RemoteViews?>(null, kind, size, configuration, palette.light) {
            // Drawing a widget runs a whole composition; keep it off the main thread.
            value = withContext(Dispatchers.Default) { widgetPreview(context, kind, size, palette) }
        }
        AndroidView(
            factory = { FrameLayout(it) },
            update = { frame ->
                frame.removeAllViews()
                views?.let { frame.addView(applyWidgetPreview(it, frame)) }
            },
            modifier = Modifier.size(size),
        )
    }
}
