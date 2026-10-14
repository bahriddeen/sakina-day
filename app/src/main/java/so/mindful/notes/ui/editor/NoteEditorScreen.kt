package so.mindful.notes.ui.editor

import android.Manifest
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import so.mindful.notes.ui.MenuTile
import so.mindful.notes.ui.MenuItem
import so.mindful.notes.ui.IosMenu
import so.mindful.notes.ui.CircleBarIcon
import so.mindful.notes.platform.NoteExport
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import so.mindful.R
import so.mindful.notes.doc.AttachmentKind
import so.mindful.notes.doc.Block
import so.mindful.notes.doc.BlockType
import so.mindful.notes.doc.MathMode
import so.mindful.notes.doc.NoteMath
import so.mindful.notes.doc.NoteOverview
import so.mindful.notes.doc.NoteText
import so.mindful.notes.doc.SpanKind
import so.mindful.notes.platform.NoteMedia
import so.mindful.notes.platform.NotePlayer
import so.mindful.notes.ui.ActionSheet
import so.mindful.notes.ui.BarIcon
import so.mindful.notes.ui.BarText
import so.mindful.notes.ui.FolderPickerSheet
import so.mindful.notes.ui.NotesColors
import so.mindful.notes.ui.NotesConfirm
import so.mindful.notes.ui.NotesTopBar
import so.mindful.notes.ui.NotesType
import so.mindful.notes.ui.SheetAction
import so.mindful.notes.ui.TextPromptDialog

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun NoteEditorScreen(
    onBack: () -> Unit,
    onOpenNote: (Long) -> Unit,
    onNewNote: (Long?) -> Unit,
    onOpenMathGuide: () -> Unit,
    @Suppress("UNUSED_PARAMETER") key: NoteEditorRoute,
    vm: NoteEditorViewModel = hiltViewModel(),
) {
    val note by vm.note.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    val titles by vm.titles.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val requesters = remember { HashMap<Long, FocusRequester>() }
    fun requester(id: Long) = requesters.getOrPut(id) { FocusRequester() }

    var barMode by remember { mutableStateOf(BarMode.MAIN) }
    var shareSheet by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var linkSheet by remember { mutableStateOf(false) }
    var overview by remember { mutableStateOf(false) }
    var options by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var micDenied by remember { mutableStateOf(false) }
    var viewer by remember { mutableStateOf<File?>(null) }
    var blockMenu by remember { mutableStateOf<Block?>(null) }
    var renaming by remember { mutableStateOf<Block?>(null) }
    var cameraUri by rememberSaveable { mutableStateOf<String?>(null) }

    val imeVisible = WindowInsets.isImeVisible
    // Leaving the text puts the keyboard bar back to its main row.
    LaunchedEffect(vm.focused == null) { if (vm.focused == null) barMode = BarMode.MAIN }
    LaunchedEffect(vm.focusRequest) {
        val r = vm.focusRequest ?: return@LaunchedEffect
        withFrameNanos { }
        runCatching { requester(r.blockId).requestFocus() }
        keyboard?.show()
    }
    // Leaving the app saves straight away.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { scope.launch { vm.saveNow() } }

    val player = remember { NotePlayer() }
    var playing by remember { mutableStateOf<String?>(null) }
    var position by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) { onDispose { player.stop() } }
    LaunchedEffect(playing) {
        while (playing != null) {
            position = player.positionMs.toInt()
            if (!player.isPlaying && player.playingId == null) playing = null
            delay(200)
        }
    }

    val toastImage = stringResource(R.string.notes_image_error)
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { vm.addImage(it) { Toast.makeText(context, toastImage, Toast.LENGTH_SHORT).show() } }
    }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = cameraUri
        if (ok && uri != null) vm.addImage(Uri.parse(uri)) { Toast.makeText(context, toastImage, Toast.LENGTH_SHORT).show() }
    }
    val badMarkdown = stringResource(R.string.notes_import_failed)
    val importMarkdown = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull()
            }
            if (text.isNullOrBlank()) Toast.makeText(context, badMarkdown, Toast.LENGTH_SHORT).show() else vm.importMarkdown(text)
        }
    }
    val noteLayer = rememberGraphicsLayer()
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) recording = true else micDenied = true }
    val startRecording = {
        player.stop(); playing = null
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) recording = true
        else askMic.launch(Manifest.permission.RECORD_AUDIO)
    }
    val takePhoto = {
        runCatching {
            val uri = NoteMedia.cameraTarget(context)
            cameraUri = uri.toString()
            takePicture.launch(uri)
        }.onFailure { Toast.makeText(context, toastImage, Toast.LENGTH_SHORT).show() }
        Unit
    }

    val n = note
    val deleted = n?.deletedAt != null
    val readOnly = vm.readOnly
    val doc = vm.doc
    val numbers = remember(doc) { NoteText.listNumbers(doc) }
    val find = vm.find
    val matches = remember(doc, find) { vm.matches() }
    val current = find?.let { matches.getOrNull(it.index) }
    val focusedBlock = vm.focused?.let(doc::block)
    val suggestion = if (vm.mathMode == MathMode.SUGGEST && focusedBlock != null && vm.selection.collapsed && vm.selection.end == focusedBlock.text.length) NoteMath.suggestion(doc, focusedBlock.id) else null
    val folderName = n?.folderId?.let { id -> folders.firstOrNull { it.id == id }?.name }
    val scale = settings.textScale
    val serif = settings.serif
    val noteNotFound = stringResource(R.string.notes_note_not_found)

    val pageColor = NotesColors.page(n?.background)
    Column(Modifier.fillMaxSize().background(pageColor).navigationBarsPadding().imePadding()) {
        val editing = vm.focused != null && !readOnly
        // The reference app's bar: undo and redo while writing, share, ••• and Done.
        NotesTopBar(folderName ?: stringResource(if (deleted) R.string.notes_trash else R.string.notes_folders), onBack) {
            if (deleted) {
                BarText(stringResource(R.string.notes_recover), { vm.recover() }, bold = true)
            } else {
                if (editing) {
                    CircleBarIcon(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.notes_undo), { vm.undo() }, enabled = vm.canUndo)
                    CircleBarIcon(Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.notes_redo), { vm.redo() }, enabled = vm.canRedo)
                }
                BarIcon(Icons.Outlined.IosShare, stringResource(R.string.notes_share), { shareSheet = true })
                Box {
                    CircleBarIcon(Icons.Outlined.MoreHoriz, stringResource(R.string.notes_cd_more), { menu = true })
                    val mathLabel = stringResource(
                        when (n?.math) {
                            null -> R.string.notes_math_default; MathMode.OFF -> R.string.notes_math_off
                            MathMode.SUGGEST -> R.string.notes_math_suggest; MathMode.INSERT -> R.string.notes_math_insert
                        },
                    )
                    IosMenu(
                        menu, { menu = false },
                        tiles = listOf(
                            MenuTile(stringResource(R.string.notes_find), Icons.Outlined.Search) { vm.openFind() },
                            MenuTile(stringResource(if (n?.pinned == true) R.string.notes_unpin else R.string.notes_pin), Icons.Outlined.PushPin) { vm.setPinned(n?.pinned != true) },
                            MenuTile(stringResource(R.string.notes_duplicate_short), Icons.Outlined.ContentCopy) { vm.duplicate(onOpenNote) },
                        ),
                        groups = listOf(
                            listOf(
                                MenuItem(stringResource(R.string.notes_move_note), Icons.Outlined.Folder) { moving = true },
                                MenuItem(stringResource(R.string.notes_summarize), Icons.AutoMirrored.Outlined.ListAlt) { overview = true },
                                MenuItem(
                                    stringResource(R.string.notes_note_options), Icons.Outlined.Tune,
                                    children = listOf(
                                        MenuItem(stringResource(R.string.notes_background), Icons.Outlined.Palette) { options = true },
                                        MenuItem(stringResource(R.string.notes_read_only), checked = n?.readOnly == true) { vm.setReadOnly(n?.readOnly != true) },
                                    ),
                                ),
                                MenuItem(
                                    stringResource(R.string.notes_math_results), Icons.Outlined.Calculate, subtitle = mathLabel,
                                    children = listOf(
                                        MenuItem(stringResource(R.string.notes_math_default), checked = n?.math == null) { vm.setMath(null) },
                                        MenuItem(stringResource(R.string.notes_math_off), checked = n?.math == MathMode.OFF) { vm.setMath(MathMode.OFF) },
                                        MenuItem(stringResource(R.string.notes_math_suggest), checked = n?.math == MathMode.SUGGEST) { vm.setMath(MathMode.SUGGEST) },
                                        MenuItem(stringResource(R.string.notes_math_insert), checked = n?.math == MathMode.INSERT) { vm.setMath(MathMode.INSERT) },
                                        MenuItem(stringResource(R.string.notes_math_examples)) { onOpenMathGuide() },
                                    ),
                                ),
                                MenuItem(stringResource(R.string.notes_import_markdown), Icons.Outlined.FileOpen) {
                                    importMarkdown.launch(arrayOf("text/markdown", "text/x-markdown", "text/plain", "application/octet-stream"))
                                },
                            ),
                            listOf(MenuItem(stringResource(R.string.notes_delete), Icons.Outlined.Delete, danger = true) { deleting = true }),
                        ),
                    )
                }
            }
            if (editing) {
                BarText(stringResource(R.string.notes_done), { barMode = BarMode.MAIN; focusManager.clearFocus(); vm.clearFocus() }, bold = true)
            }
        }
        if (find != null) {
            FindBar(find, matches.size, vm::updateFind, vm::stepFind, vm::replaceCurrent, { vm.replaceAll() }, vm::closeFind)
        }
        when {
            !vm.loaded -> Spacer(Modifier.weight(1f))
            else -> Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    // Records the whole note (not only what's on screen) for "Share Screenshot".
                    .drawWithContent {
                        noteLayer.record {
                            drawRect(pageColor)
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(noteLayer)
                    }
                    .padding(horizontal = 20.dp),
            ) {
                if (deleted) Text(stringResource(R.string.notes_deleted_banner), style = NotesType.Footnote, modifier = Modifier.padding(bottom = 8.dp))
                for (b in doc.blocks) key(b.id) {
                    when (b.type) {
                        BlockType.DIVIDER -> DividerBlock(onLongClick = { if (!readOnly) blockMenu = b })
                        BlockType.IMAGE -> b.attachment?.let { a -> ImageBlock(b, vm.file(a.id), onOpen = { viewer = vm.file(a.id) }, onLongClick = { blockMenu = b }) }
                        BlockType.AUDIO -> b.attachment?.let { a ->
                            val isThis = playing == a.id
                            AudioBlock(
                                b, playing = isThis && player.isPlaying,
                                progress = if (isThis && a.durationMs > 0) (position.toFloat() / a.durationMs).coerceIn(0f, 1f) else 0f,
                                positionText = if (isThis) durationText(position.toLong()) else null,
                                onPlay = { player.toggle(vm.file(a.id), a.id) { playing = null }; playing = player.playingId; position = player.positionMs.toInt() },
                                onLongClick = { blockMenu = b },
                            )
                        }
                        else -> TextBlock(
                            block = b,
                            value = vm.fields[b.id] ?: TextFieldValue(SENTINEL + b.text),
                            number = numbers[b.id],
                            scale = scale,
                            serif = serif,
                            readOnly = readOnly,
                            hits = matches.filter { it.blockId == b.id }.map { it.start until it.end },
                            current = current?.takeIf { it.blockId == b.id }?.let { it.start until it.end },
                            ghost = if (b.id == focusedBlock?.id) suggestion else null,
                            focusRequester = requester(b.id),
                            onValueChange = { vm.onFieldChange(b.id, it) },
                            onFocus = { vm.onFocus(b.id, it) },
                            onToggleCheck = { vm.toggleChecked(b.id) },
                        )
                    }
                }
                // Tapping below the last line writes at the end, as on paper.
                Spacer(
                    Modifier.fillMaxWidth().height(260.dp)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { vm.focusEnd() },
                )
            }
        }
        if (vm.loaded) {
            vm.linkAtCaret()?.let { (kind, value) ->
                val label = if (kind == SpanKind.NOTE_LINK) {
                    val t = titles.firstOrNull { it.id.toString() == value }?.title
                    stringResource(R.string.notes_open_note, t ?: "…")
                } else stringResource(R.string.notes_open_link)
                LinkChip(
                    label,
                    onOpen = {
                        if (kind == SpanKind.NOTE_LINK) {
                            val id = value.toLongOrNull()
                            if (id != null && titles.any { it.id == id }) onOpenNote(id) else Toast.makeText(context, noteNotFound, Toast.LENGTH_SHORT).show()
                        } else {
                            val url = if ("://" in value) value else "https://$value"
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        }
                    },
                    onRemove = if (readOnly || focusedBlock?.spans?.none { it.kind == kind && vm.selection.end in it.start..it.end } != false) null else ({ vm.removeLinkAtCaret() }),
                )
            }
        }
        if (vm.loaded && !readOnly) {
            EditorBar(
                editing = editing,
                mode = barMode,
                onMode = { barMode = it },
                lineType = focusedBlock?.type,
                active = vm.activeStyles(),
                onList = vm::toggleList,
                onChecklist = { vm.toggleList(BlockType.CHECK) },
                onStyle = vm::setStyle,
                onToggle = vm::toggleStyle,
                onColor = vm::setColor,
                onLink = { linkSheet = true },
                onDivider = vm::insertDivider,
                onIndent = vm::indent,
                onTakePhoto = takePhoto,
                onChoosePhoto = { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onRecord = startRecording,
                onHideKeyboard = { keyboard?.hide() },
                onNewNote = { scope.launch { vm.saveNow(); onNewNote(vm.folderId) } },
            )
        }
    }

    if (shareSheet) {
        val summary = remember(doc) { so.mindful.notes.doc.NoteText.summary(doc) }
        val copied = stringResource(R.string.notes_copied)
        val title = summary.title
        ShareSheet(
            title = title,
            preview = summary.preview,
            onShare = { shareNote(context, vm.plainText(), title) },
            onScreenshot = { scope.launch { NoteExport.shareImage(context, noteLayer.toImageBitmap().asAndroidBitmap(), title) } },
            onCopy = { clipboard.setText(AnnotatedString(vm.plainText())); Toast.makeText(context, copied, Toast.LENGTH_SHORT).show() },
            onCopyMarkdown = { clipboard.setText(AnnotatedString(vm.markdown())); Toast.makeText(context, copied, Toast.LENGTH_SHORT).show() },
            onExportMarkdown = { scope.launch { NoteExport.shareMarkdown(context, doc, title) } },
            onExportPdf = { scope.launch { NoteExport.sharePdf(context, doc, title, vm.files) } },
            onExportHtml = { scope.launch { NoteExport.shareHtml(context, doc, title, vm.files) } },
            onDismiss = { shareSheet = false },
        )
    }

    vm.linkRequest?.let { trigger ->
        LinkSheet(
            titles, vm.currentId, allowUrl = false, initialName = "",
            onNote = { id, title -> vm.insertNoteLink(trigger, id, title) },
            onCreate = { vm.createAndLink(trigger, it) },
            onUrl = { _, _ -> },
            onDismiss = { vm.dismissLinkRequest() },
        )
    }
    if (linkSheet) {
        val selected = focusedBlock?.let { b -> if (vm.selection.collapsed) "" else b.text.substring(vm.selection.min, vm.selection.max.coerceAtMost(b.text.length)) }.orEmpty()
        LinkSheet(
            titles, vm.currentId, allowUrl = true, initialName = selected,
            onNote = { id, title -> linkSheet = false; vm.insertNoteLink(null, id, title) },
            onCreate = { linkSheet = false; vm.createAndLink(null, it) },
            onUrl = { url, name -> linkSheet = false; vm.insertWebLink(url, name) },
            onDismiss = { linkSheet = false },
        )
    }
    if (overview) OverviewSheet(remember(doc) { NoteOverview.of(doc) }, onDismiss = { overview = false })
    if (options) {
        NoteOptionsSheet(
            background = n?.background, readOnly = n?.readOnly == true, math = n?.math,
            onBackground = vm::setBackground, onReadOnly = vm::setReadOnly, onMath = vm::setMath,
            onMathGuide = { options = false; onOpenMathGuide() }, onDismiss = { options = false },
        )
    }
    if (moving) {
        FolderPickerSheet(
            stringResource(R.string.notes_move_note), folders, stringResource(R.string.notes_no_folder), n?.folderId,
            onPick = vm::moveTo, onDismiss = { moving = false },
        )
    }
    if (deleting) {
        NotesConfirm(
            stringResource(R.string.notes_delete_note), stringResource(R.string.notes_delete_note_desc), stringResource(R.string.notes_delete),
            onConfirm = { vm.trash(onBack) }, onDismiss = { deleting = false },
        )
    }
    if (recording) {
        val recorder = remember { vm.newRecorder() }
        val defaultName = stringResource(R.string.notes_new_recording)
        val failed = stringResource(R.string.notes_record_failed)
        RecordingSheet(
            recorder, defaultName,
            onDone = { a -> recording = false; a?.let(vm::insertAttachment) },
            onFailed = { recording = false; Toast.makeText(context, failed, Toast.LENGTH_SHORT).show() },
        )
    }
    if (micDenied) {
        NotesConfirm(
            stringResource(R.string.notes_mic_title), stringResource(R.string.notes_mic_needed), stringResource(R.string.notes_open_settings),
            destructive = false,
            onConfirm = {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
            },
            onDismiss = { micDenied = false },
        )
    }
    viewer?.let { ImageViewer(it, onDismiss = { viewer = null }) }
    blockMenu?.let { b ->
        val a = b.attachment
        val actions = buildList {
            if (a != null) add(SheetAction(stringResource(R.string.notes_share), Icons.Outlined.Share) { NoteMedia.share(context, vm.file(a.id), a.kind, a.name) })
            if (a?.kind == AttachmentKind.AUDIO && !readOnly) add(SheetAction(stringResource(R.string.notes_rename), Icons.Outlined.DriveFileRenameOutline) { renaming = b })
            if (!readOnly) {
                add(SheetAction(stringResource(R.string.notes_move_up), Icons.Outlined.ArrowUpward) { vm.moveBlock(b.id, -1) })
                add(SheetAction(stringResource(R.string.notes_move_down), Icons.Outlined.ArrowDownward) { vm.moveBlock(b.id, +1) })
                add(SheetAction(stringResource(R.string.notes_delete), Icons.Outlined.Delete, destructive = true) {
                    if (a?.id == playing) { player.stop(); playing = null }
                    vm.removeBlock(b.id)
                })
            }
        }
        ActionSheet(a?.name, actions, onDismiss = { blockMenu = null })
    }
    renaming?.let { b ->
        TextPromptDialog(
            stringResource(R.string.notes_rename_recording), b.attachment?.name.orEmpty(), stringResource(R.string.notes_save),
            onConfirm = { vm.renameRecording(b.id, it); renaming = null }, onDismiss = { renaming = null },
        )
    }
}

private fun shareNote(context: android.content.Context, text: String, title: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text).putExtra(Intent.EXTRA_SUBJECT, title)
    send.clipData = ClipData.newPlainText(title, text)
    context.startActivity(Intent.createChooser(send, title))
}
