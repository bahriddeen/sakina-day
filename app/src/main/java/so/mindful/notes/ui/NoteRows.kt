package so.mindful.notes.ui

import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.util.LruCache
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import so.mindful.R
import so.mindful.notes.data.NoteRow

/** Decoded pictures, shrunk to what's shown, shared by lists and notes. */
object NoteImages {
    private val cache = object : LruCache<String, ImageBitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    /** The picture at [file] at most [maxPx] wide or tall, or null when it can't be read. */
    fun load(file: File, maxPx: Int): ImageBitmap? {
        val key = "${file.path}@$maxPx@${file.lastModified()}"
        cache.get(key)?.let { return it }
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxPx) sample *= 2
        val bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val scale = maxPx.toFloat() / maxOf(bmp.width, bmp.height)
        val fitted = if (scale < 1f) android.graphics.Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { setScale(scale, scale) }, true) else bmp
        return fitted.asImageBitmap().also { cache.put(key, it) }
    }
}

/** A picture loaded off the main thread; grey until ready. */
@Composable
fun NoteImage(file: File?, modifier: Modifier = Modifier, maxPx: Int = 1080, contentScale: ContentScale = ContentScale.Crop) {
    val image by produceState<ImageBitmap?>(null, file?.path, maxPx) {
        value = file?.let { f -> withContext(Dispatchers.IO) { runCatching { NoteImages.load(f, maxPx) }.getOrNull() } }
    }
    Box(modifier.background(NotesColors.Fill)) {
        image?.let { Image(it, null, contentScale = contentScale, modifier = Modifier.fillMaxSize()) }
    }
}

/** "14:05" today, the weekday this week, a short date before that. */
@Composable
fun noteDate(at: Instant, zone: ZoneId, today: LocalDate): String {
    val locale = LocalConfiguration.current.locales[0]
    val d = at.atZone(zone)
    val days = ChronoUnit.DAYS.between(d.toLocalDate(), today)
    return when {
        days <= 0 -> d.format(DateTimeFormatter.ofPattern("HH:mm"))
        days == 1L -> stringResource(R.string.notes_yesterday)
        days < 7 -> d.dayOfWeek.getDisplayName(TextStyle.FULL, locale).replaceFirstChar { it.titlecase(locale) }
        else -> d.format(DateTimeFormatter.ofPattern("dd.MM.yy"))
    }
}

/**
 * One note in a list: title, date and first line, the folder (in All Notes), and the first picture. [selected] is
 * non-null in selection mode.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteRowItem(
    row: NoteRow,
    date: String,
    folder: String?,
    thumb: File?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    note: String? = null,
) {
    Row(
        modifier.fillMaxWidth().background(NotesColors.Card).combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 26.dp, end = 14.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected != null) {
            Box(
                Modifier.padding(end = 12.dp).size(22.dp).clip(CircleShape)
                    .then(if (selected) Modifier.background(NotesColors.Accent) else Modifier.border(1.5.dp, NotesColors.Tertiary, CircleShape)),
                contentAlignment = Alignment.Center,
            ) { if (selected) Icon(Icons.Outlined.Check, null, tint = NotesColors.OnAccent, modifier = Modifier.size(15.dp)) }
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    row.title.ifBlank { stringResource(R.string.notes_new_note) },
                    style = NotesType.Headline, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Row(Modifier.padding(top = 2.dp)) {
                Text(date, style = NotesType.Subhead.copy(color = NotesColors.Ink), maxLines = 1)
                Text(
                    row.preview.ifBlank { stringResource(R.string.notes_no_text) },
                    style = NotesType.Subhead, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp),
                )
            }
            if (folder != null || note != null) {
                Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (folder != null) {
                        Icon(Icons.Outlined.Folder, null, tint = NotesColors.Secondary, modifier = Modifier.size(14.dp))
                        Text(folder, style = NotesType.Footnote, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp, end = 8.dp))
                    }
                    if (note != null) Text(note, style = NotesType.Footnote, maxLines = 1)
                }
            }
        }
        if (thumb != null) {
            Spacer(Modifier.width(10.dp))
            NoteImage(thumb, Modifier.size(52.dp).clip(RoundedCornerShape(6.dp)), maxPx = 200)
        }
    }
}

/** One swipe button. */
data class SwipeButton(val icon: ImageVector, val label: String, val color: Color, val onClick: () -> Unit)

/**
 * Swipe a row to show buttons: right for [start] (pin), left for [end] (delete, move, share). A long swipe left
 * runs the first [end] button straight away, like the reference app's swipe to delete.
 */
@Composable
fun SwipeRow(
    start: List<SwipeButton>,
    end: List<SwipeButton>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val button = with(density) { 74.dp.toPx() }
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val startW = button * start.size
    val endW = button * end.size
    fun settle(to: Float) = scope.launch { offset.animateTo(to) }
    Box(modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
        if (offset.value > 0) {
            Row(Modifier.fillMaxHeight().align(Alignment.CenterStart)) {
                for (b in start) SwipeAction(b, Modifier.width(with(density) { (offset.value / start.size).toDp() })) { settle(0f); b.onClick() }
            }
        } else if (offset.value < 0) {
            Row(Modifier.fillMaxHeight().align(Alignment.CenterEnd)) {
                for (b in end.asReversed()) SwipeAction(b, Modifier.width(with(density) { (-offset.value / end.size).toDp() })) { settle(0f); b.onClick() }
            }
        }
        Box(
            Modifier.offset { IntOffset(offset.value.roundToInt(), 0) }
                .then(
                    if (!enabled) Modifier else Modifier.pointerInput(start.size, end.size) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                val v = offset.value
                                when {
                                    v < -size.width * 0.6f && end.isNotEmpty() -> { settle(0f); end.first().onClick() }
                                    v < -endW / 2 -> settle(-endW)
                                    v > startW / 2 && start.isNotEmpty() -> settle(startW)
                                    else -> settle(0f)
                                }
                            },
                            onDragCancel = { settle(0f) },
                        ) { change, drag ->
                            change.consume()
                            val max = if (start.isEmpty()) 0f else startW * 1.3f
                            val min = if (end.isEmpty()) 0f else -size.width.toFloat()
                            scope.launch { offset.snapTo((offset.value + drag).coerceIn(min, max)) }
                        }
                    },
                ),
        ) { content() }
    }
}

@Composable
private fun SwipeAction(b: SwipeButton, modifier: Modifier, onClick: () -> Unit) {
    // Icons only, as in the reference app; the label is read out by TalkBack.
    Box(
        modifier.fillMaxHeight().background(b.color).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(b.icon, b.label, tint = Color.White, modifier = Modifier.size(26.dp)) }
}

@Composable
fun PinGlyph() = Icon(Icons.Outlined.PushPin, null, tint = NotesColors.Pin, modifier = Modifier.size(22.dp))

/**
 * Touch and hold on a note, as in the reference app: the note itself on a dimmed screen, and under it a menu with
 * Share · Move · Delete on top and the other actions below.
 */
@Composable
fun NotePreviewMenu(
    row: NoteRow,
    doc: so.mindful.notes.doc.NoteDoc?,
    fileFor: (String) -> File?,
    tiles: List<MenuTile>,
    items: List<MenuItem>,
    onDismiss: () -> Unit,
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable(interactionSource = null, indication = null, onClick = onDismiss)) {
            Column(Modifier.fillMaxWidth().align(Alignment.Center).padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val image = doc?.attachments?.firstOrNull { it.kind == so.mindful.notes.doc.AttachmentKind.IMAGE }
                Column(Modifier.fillMaxWidth().heightIn(max = 380.dp).clip(RoundedCornerShape(16.dp)).background(NotesColors.Card)) {
                    if (image != null) NoteImage(fileFor(image.id), Modifier.fillMaxWidth().height(170.dp), maxPx = 900)
                    Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Text(row.title.ifBlank { stringResource(R.string.notes_new_note) }, style = NotesType.LargeTitle.copy(fontSize = 26.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val body = remember(doc) { doc?.let { so.mindful.notes.doc.NoteText.plain(it).substringAfter('\n', "").trim() }.orEmpty() }
                        if (body.isNotEmpty()) Text(body, style = NotesType.Body.copy(lineHeight = 24.sp), maxLines = 9, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
                val menuBg = if (NotesColors.palette.isDark) Color(0xFF1F1F21) else Color.White
                Column(Modifier.width(290.dp).clip(RoundedCornerShape(16.dp)).background(menuBg)) {
                    Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
                        tiles.forEachIndexed { i, t ->
                            if (i > 0) Box(Modifier.width(0.7.dp).fillMaxHeight().background(NotesColors.Separator))
                            val c = if (t.danger) NotesColors.Danger else NotesColors.Ink
                            Column(Modifier.weight(1f).clickable { onDismiss(); t.onClick() }.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(t.icon, null, tint = c, modifier = Modifier.size(22.dp))
                                Text(t.label, style = NotesType.Footnote.copy(color = c, fontSize = 14.sp), maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                    items.forEach { item ->
                        androidx.compose.material3.HorizontalDivider(color = NotesColors.Separator, thickness = 0.7.dp)
                        Row(
                            Modifier.fillMaxWidth().clickable { onDismiss(); item.onClick() }.padding(horizontal = 20.dp, vertical = 15.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(item.label, style = NotesType.Body, modifier = Modifier.weight(1f))
                            item.icon?.let { Icon(it, null, tint = NotesColors.Ink, modifier = Modifier.size(22.dp)) }
                        }
                    }
                }
            }
        }
    }
}
