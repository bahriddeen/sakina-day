package so.mindful.notes.ui.editor

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.crypto.SecretKey
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import so.mindful.notes.NotesWriter
import so.mindful.notes.data.LockException
import so.mindful.notes.data.NoteLockSession
import so.mindful.notes.data.NoteTitle
import so.mindful.notes.data.NotesFolderEntity
import so.mindful.notes.data.NotesNoteEntity
import so.mindful.notes.data.NotesRepository
import so.mindful.notes.data.NotesSettingsEntity
import so.mindful.notes.doc.Attachment
import so.mindful.notes.doc.Block
import so.mindful.notes.doc.BlockType
import so.mindful.notes.doc.Caret
import so.mindful.notes.doc.DocEditor
import so.mindful.notes.doc.EditResult
import so.mindful.notes.doc.Find
import so.mindful.notes.doc.History
import so.mindful.notes.doc.LinkTrigger
import so.mindful.notes.doc.Markdown
import so.mindful.notes.doc.Match
import so.mindful.notes.doc.MathMode
import so.mindful.notes.doc.NoteDoc
import so.mindful.notes.doc.NoteMath
import so.mindful.notes.doc.NoteText
import so.mindful.notes.doc.Span
import so.mindful.notes.doc.SpanKind
import so.mindful.notes.doc.Spans
import so.mindful.notes.doc.TypingStyle
import so.mindful.notes.platform.NoteMedia

/** A note; none for a new one, which is created on its first word (in [folderId], or as a Quick Note). */
@Serializable
data class NoteEditorRoute(val noteId: Long? = null, val folderId: Long? = null, val quick: Boolean = false)

/**
 * Every text field starts with this invisible character, so Backspace at the start of a line still reaches us (the
 * keyboard deletes it) and can join the line with the one above. It never reaches the stored note.
 */
const val SENTINEL = '​'

/** Ask the screen to focus a line, with the caret at [offset] (or the whole [selection]). */
data class FocusRequest(val blockId: Long, val nonce: Int)

data class FindState(
    val query: String = "",
    val replacement: String = "",
    val matchCase: Boolean = false,
    val wholeWords: Boolean = false,
    val index: Int = 0,
    val replacing: Boolean = false,
)

private data class Snapshot(val doc: NoteDoc, val caret: Caret?)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NoteEditorViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val repo: NotesRepository,
    private val lock: NoteLockSession,
    private val writer: NotesWriter,
    @param:ApplicationContext private val context: Context,
) : ViewModel() {
    private val route = saved.toRoute<NoteEditorRoute>()
    private val noteId = MutableStateFlow(route.noteId)
    /** Made in this visit: left empty, it's thrown away. */
    private var createdHere = false

    var loaded by mutableStateOf(false); private set
    var lockedOut by mutableStateOf(false); private set
    var doc by mutableStateOf(NoteDoc()); private set
    var fields by mutableStateOf<Map<Long, TextFieldValue>>(emptyMap()); private set
    /** The focused line and its selection (in the line's text, without the hidden first character). */
    var focused by mutableStateOf<Long?>(null); private set
    var selection by mutableStateOf(TextRange.Zero); private set
    /** Styles for the next typed text, chosen on the toolbar with nothing selected; null follows the text. */
    var typing by mutableStateOf<Set<TypingStyle>?>(null); private set
    var focusRequest by mutableStateOf<FocusRequest?>(null); private set
    var linkRequest by mutableStateOf<LinkTrigger?>(null); private set
    var find by mutableStateOf<FindState?>(null); private set
    var canUndo by mutableStateOf(false); private set
    var canRedo by mutableStateOf(false); private set

    val note: StateFlow<NotesNoteEntity?> = noteId.flatMapLatest { id -> if (id == null) flowOf(null) else repo.observeNote(id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val settings: StateFlow<NotesSettingsEntity> = repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, NotesSettingsEntity())
    val folders: StateFlow<List<NotesFolderEntity>> = repo.folders.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val titles: StateFlow<List<NoteTitle>> = repo.titles.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val history = History<Snapshot>()
    private var lastTypingBlock: Long? = null
    private var lastTypingAt = 0L
    private var nonce = 0
    private var saveJob: Job? = null
    private val saveLock = Mutex()

    val currentId: Long? get() = noteId.value
    val folderId: Long? get() = note.value?.folderId ?: route.folderId

    init {
        viewModelScope.launch { load() }
        // "Lock Now" or the timeout: save, then hide the content again.
        viewModelScope.launch {
            lock.key.drop(1).collect { key ->
                if (key == null && note.value?.locked == true && !lockedOut) {
                    saveNow()
                    lockedOut = true
                    setDoc(NoteDoc(), rebuild = true)
                }
            }
        }
    }

    private suspend fun load() {
        val s = repo.currentSettings()
        val id = route.noteId
        if (id == null) {
            setDoc(NoteDoc.empty(s.startWith), rebuild = true)
            requestFocus(doc.blocks.first().id, 0)
        } else {
            val n = repo.note(id)
            if (n == null) {
                setDoc(NoteDoc.empty(s.startWith), rebuild = true)
            } else if (n.locked && lock.key.value == null) {
                lockedOut = true
            } else {
                setDoc(DocEditor.normalize(repo.docOf(n, lock.key.value) ?: NoteDoc.empty(s.startWith)).ensureText(), rebuild = true)
            }
        }
        loaded = true
    }

    private fun NoteDoc.ensureText() = if (blocks.isEmpty()) NoteDoc.empty() else this

    /** Opens a locked note; false when the password is wrong. */
    suspend fun unlock(password: String): Boolean {
        val key = repo.unlock(password) ?: return false
        lock.open(key)
        val n = noteId.value?.let { repo.note(it) } ?: return true
        setDoc(DocEditor.normalize(repo.docOf(n, key) ?: NoteDoc.empty()), rebuild = true)
        lockedOut = false
        return true
    }

    // ---- Fields ----

    private fun field(b: Block, sel: TextRange? = null): TextFieldValue {
        val s = sel ?: TextRange(b.text.length)
        return TextFieldValue(SENTINEL + b.text, TextRange(s.start + 1, s.end + 1))
    }

    private fun setDoc(d: NoteDoc, @Suppress("UNUSED_PARAMETER") rebuild: Boolean = false, keep: Long? = null) {
        doc = d
        val old = fields
        fields = d.blocks.filter { it.type.isText }.associate { b ->
            val existing = old[b.id]
            b.id to when {
                b.id == keep && existing != null -> existing
                // A line whose text didn't change keeps its caret and the keyboard's composing word.
                existing != null && existing.text == SENTINEL + b.text -> existing
                else -> field(b, if (b.id == focused) TextRange(selection.end.coerceAtMost(b.text.length)) else null)
            }
        }
    }

    private fun requestFocus(blockId: Long, offset: Int, end: Int = offset) {
        val b = doc.block(blockId) ?: return
        val s = TextRange(offset.coerceIn(0, b.text.length), end.coerceIn(0, b.text.length))
        fields = fields + (blockId to field(b, s))
        focused = blockId
        selection = s
        focusRequest = FocusRequest(blockId, ++nonce)
    }

    fun onFocus(blockId: Long, isFocused: Boolean) {
        if (isFocused) {
            if (focused != blockId) typing = null
            focused = blockId
            selection = fields[blockId]?.selection?.let { TextRange((it.start - 1).coerceAtLeast(0), (it.end - 1).coerceAtLeast(0)) } ?: TextRange.Zero
        } else if (focused == blockId) {
            focused = null
        }
    }

    /**
     * What the keyboard still holds for a line this screen just rewrote (split, joined, restyled). Until the field
     * shows the new text (the next frame), keys typed quickly land on the old text; they are replayed onto the line
     * that now has the caret instead of being lost or doubled.
     */
    private data class Stale(val blockId: Long, val text: String, val caret: Int, val at: Long)
    /** One per rewritten line: several lines can be behind at once when keys come fast. */
    private val stale = HashMap<Long, Stale>()

    fun onFieldChange(blockId: Long, v: TextFieldValue) {
        if (readOnly) return
        val now = System.nanoTime()
        stale.values.removeAll { now - it.at > 1_000_000_000L }
        val s = stale[blockId]
        if (s != null) {
            when {
                v.text == fields[blockId]?.text -> stale.remove(blockId) // the field has caught up
                replayStale(s, v) -> return
                else -> stale.remove(blockId)
            }
        }
        applyFieldChange(blockId, v)
    }

    private fun replayStale(s: Stale, v: TextFieldValue): Boolean {
        val t = v.text
        if (t == s.text) return true // only the old text again
        val target = focused ?: return false
        val cur = fields[target] ?: return false
        val before = s.text.substring(0, s.caret.coerceIn(0, s.text.length))
        val after = s.text.substring(s.caret.coerceIn(0, s.text.length))
        val c = cur.selection.end
        return when {
            t.length > s.text.length && t.startsWith(before) && t.endsWith(after) -> {
                val typed = t.substring(before.length, t.length - after.length)
                applyFieldChange(target, TextFieldValue(cur.text.substring(0, c) + typed + cur.text.substring(c), TextRange(c + typed.length)))
                // The keyboard still holds this, whatever the replayed key did to the line.
                stale[s.blockId] = s.copy(text = t, caret = s.caret + typed.length)
                true
            }
            t.length < s.text.length && t.endsWith(after) && before.startsWith(t.substring(0, t.length - after.length)) -> {
                val removed = s.text.length - t.length
                val from = (c - removed).coerceAtLeast(0)
                applyFieldChange(target, TextFieldValue(cur.text.substring(0, from) + cur.text.substring(c), TextRange(from)))
                stale[s.blockId] = s.copy(text = t, caret = s.caret - removed)
                true
            }
            else -> false
        }
    }

    private fun applyFieldChange(blockId: Long, v: TextFieldValue) {
        val b = doc.block(blockId) ?: return
        val raw = v.text
        if (!raw.startsWith(SENTINEL)) {
            if (raw == b.text) {
                applyStructural(DocEditor.backspaceAtStart(doc, blockId))
                stale[blockId] = Stale(blockId, raw, v.selection.end, System.nanoTime())
                return
            }
            edit(b, raw, TextRange(v.selection.start.coerceIn(0, raw.length), v.selection.end.coerceIn(0, raw.length)), v.copy(text = SENTINEL + raw, selection = TextRange(v.selection.start + 1, v.selection.end + 1), composition = null))
            return
        }
        val content = raw.substring(1)
        val sel = TextRange((v.selection.start - 1).coerceAtLeast(0), (v.selection.end - 1).coerceAtLeast(0))
        val clamped = v.copy(selection = TextRange(sel.start + 1, sel.end + 1))
        if (content == b.text) {
            // Only the caret or selection moved.
            if (focused == blockId && sel != selection) typing = null
            fields = fields + (blockId to clamped)
            focused = blockId
            selection = sel
            return
        }
        edit(b, content, sel, clamped)
    }

    private fun edit(b: Block, content: String, sel: TextRange, value: TextFieldValue) {
        val mode = mathMode
        val suggestion = if (mode == MathMode.SUGGEST) NoteMath.suggestion(doc, b.id) else null
        val before = Snapshot(doc, focused?.let { Caret(it, selection.end) })
        val r = DocEditor.edit(doc, b.id, content, sel.end, typing, suggestion)
        val typedEquals = content.length > b.text.length && sel.end > 0 && content.getOrNull(sel.end - 1) == '='
        val refreshed = NoteMath.refresh(r.doc, mode, justTyped = if (typedEquals) b.id else null)
        val structural = r.structural || refreshed.block(b.id)?.text != r.doc.block(b.id)?.text
        record(before, coalesce = !structural, blockId = b.id)
        if (!structural) {
            setDoc(refreshed, keep = b.id)
            fields = fields + (b.id to value)
            focused = b.id
            selection = sel
        } else {
            setDoc(refreshed, rebuild = true)
            requestFocus(r.caret.blockId, r.caret.offset)
            stale[b.id] = Stale(b.id, value.text, value.selection.end, System.nanoTime())
        }
        r.linkTrigger?.let { linkRequest = it }
        changed()
    }

    private fun applyStructural(r: EditResult, recordHistory: Boolean = true) {
        if (recordHistory) record(Snapshot(doc, focused?.let { Caret(it, selection.end) }), coalesce = false, blockId = null)
        setDoc(NoteMath.refresh(r.doc, mathMode), rebuild = true)
        requestFocus(r.caret.blockId, r.caret.offset)
        changed()
    }

    /** A change that keeps the caret where it is (styles, ticks, attachments). */
    private fun applyDoc(d: NoteDoc) {
        if (d == doc) return
        record(Snapshot(doc, focused?.let { Caret(it, selection.end) }), coalesce = false, blockId = null)
        setDoc(NoteMath.refresh(DocEditor.normalize(d), mathMode))
        changed()
    }

    private fun record(before: Snapshot, coalesce: Boolean, blockId: Long?) {
        val now = System.nanoTime()
        val sameBurst = coalesce && blockId == lastTypingBlock && now - lastTypingAt < 1_500_000_000L
        if (!sameBurst) history.record(before)
        lastTypingBlock = if (coalesce) blockId else null
        lastTypingAt = now
        canUndo = history.canUndo
        canRedo = history.canRedo
    }

    fun undo() = history.undo(Snapshot(doc, focused?.let { Caret(it, selection.end) }))?.let(::restore)
    fun redo() = history.redo(Snapshot(doc, focused?.let { Caret(it, selection.end) }))?.let(::restore)

    private fun restore(s: Snapshot) {
        lastTypingBlock = null
        setDoc(s.doc, rebuild = true)
        fields = s.doc.blocks.filter { it.type.isText }.associate { it.id to field(it) }
        s.caret?.let { c -> if (s.doc.block(c.blockId) != null) requestFocus(c.blockId, c.offset) }
        canUndo = history.canUndo
        canRedo = history.canRedo
        changed()
    }

    // ---- Formatting ----

    val readOnly: Boolean get() = note.value?.let { it.readOnly || it.deletedAt != null } == true
    val mathMode: MathMode get() = note.value?.math ?: settings.value.mathMode

    /** Styles at the caret (or over the whole selection), for the toolbar. */
    fun activeStyles(): Set<SpanKind> {
        val b = focused?.let(doc::block) ?: return emptySet()
        if (selection.collapsed) return (typing ?: Spans.stylesAt(b.spans, selection.end)).map { it.kind }.toSet()
        return SpanKind.entries.filter { it.isStyle && Spans.covers(b.spans, selection.min, selection.max, it) }.toSet()
    }

    fun toggleStyle(kind: SpanKind) {
        val id = focused ?: return
        val b = doc.block(id) ?: return
        if (selection.collapsed) {
            val now = typing ?: Spans.stylesAt(b.spans, selection.end)
            typing = if (now.any { it.kind == kind }) now.filterNot { it.kind == kind }.toSet() else now + TypingStyle(kind)
        } else {
            applyDoc(DocEditor.toggleSpan(doc, id, selection.min, selection.max, kind))
        }
    }

    fun setColor(color: String?) {
        val id = focused ?: return
        val b = doc.block(id) ?: return
        if (selection.collapsed) {
            val now = (typing ?: Spans.stylesAt(b.spans, selection.end)).filterNot { it.kind == SpanKind.COLOR }.toSet()
            typing = if (color == null) now else now + TypingStyle(SpanKind.COLOR, color)
        } else {
            applyDoc(DocEditor.setColor(doc, id, selection.min, selection.max, color))
        }
    }

    private fun targetIds(): List<Long> = listOfNotNull(focused ?: doc.blocks.lastOrNull { it.type.isText }?.id)

    fun setStyle(type: BlockType) = applyDoc(DocEditor.setStyle(doc, targetIds(), type))
    fun toggleList(type: BlockType) = applyDoc(DocEditor.toggleList(doc, targetIds(), type))
    fun indent(delta: Int) = applyDoc(DocEditor.indent(doc, targetIds(), delta))

    fun toggleChecked(blockId: Long) {
        record(Snapshot(doc, focused?.let { Caret(it, selection.end) }), coalesce = false, blockId = null)
        setDoc(DocEditor.toggleChecked(doc, blockId, settings.value.sortChecked))
        changed()
    }

    fun insertDivider() = insertBlocks(listOf(Block(0, BlockType.DIVIDER)))

    fun insertAttachment(a: Attachment) =
        insertBlocks(listOf(Block(0, if (a.kind == so.mindful.notes.doc.AttachmentKind.IMAGE) BlockType.IMAGE else BlockType.AUDIO, attachment = a)))

    private fun insertBlocks(blocks: List<Block>) {
        val caret = focused?.let { Caret(it, selection.end) } ?: doc.blocks.lastOrNull { it.type.isText }?.let { Caret(it.id, it.text.length) }
        applyStructural(DocEditor.insertBlocks(doc, caret, blocks))
    }

    fun addImage(uri: Uri, onFail: () -> Unit) = viewModelScope.launch {
        val a = NoteMedia.importImage(context, uri, repo.files)
        if (a == null) onFail() else insertAttachment(a)
    }

    fun removeBlock(blockId: Long) = applyDoc(DocEditor.removeBlock(doc, blockId))
    fun moveBlock(blockId: Long, by: Int) = applyDoc(DocEditor.moveBlock(doc, blockId, by))
    fun renameRecording(blockId: Long, name: String) =
        applyDoc(DocEditor.updateBlock(doc, blockId) { b -> b.copy(attachment = b.attachment?.copy(name = name.trim().ifEmpty { null })) })

    fun file(id: String): File = repo.files.file(id)

    fun newRecorder() = so.mindful.notes.platform.NoteRecorder(context, repo.files)

    /** Tap below the last line: write at the end of the note. */
    fun focusEnd() {
        if (readOnly) return
        val last = doc.blocks.lastOrNull { it.type.isText } ?: return
        requestFocus(last.id, last.text.length)
    }

    fun focusAt(blockId: Long, offset: Int) = requestFocus(blockId, offset)
    fun clearFocus() { focused = null; typing = null }

    // ---- Links ----

    fun dismissLinkRequest() { linkRequest = null }

    /** The link the caret is on: a note link or a web address (also plain "https://…" text). */
    fun linkAtCaret(): Pair<SpanKind, String>? {
        val b = focused?.let(doc::block) ?: return null
        Spans.linkAt(b.spans, selection.end)?.let { return it.kind to (it.value ?: return null) }
        return urlRe.findAll(b.text).firstOrNull { selection.end in it.range.first..(it.range.last + 1) }?.let { SpanKind.URL to it.value }
    }

    /** Replaces the typed ">>" (or the selection) with a link to note [targetId] named [title]. */
    fun insertNoteLink(trigger: LinkTrigger?, targetId: Long, title: String) {
        val t = trigger ?: focused?.let { LinkTrigger(it, selection.min, selection.max) } ?: return
        linkRequest = null
        val name = title.ifBlank { "…" }
        val r = DocEditor.replaceText(doc, t.blockId, t.start, t.end, name, listOf(Span(0, name.length, SpanKind.NOTE_LINK, targetId.toString())), plain = true)
        applyStructural(r)
    }

    /** "Create Note “X”" in the link picker: a new note titled X next to this one, then a link to it. */
    fun createAndLink(trigger: LinkTrigger?, title: String) = viewModelScope.launch {
        val id = repo.createNote(NoteDoc.ofText(title, settings.value.startWith), folderId)
        insertNoteLink(trigger, id, title)
    }

    fun insertWebLink(url: String, name: String) {
        val id = focused ?: doc.blocks.lastOrNull { it.type.isText }?.id ?: return
        val b = doc.block(id) ?: return
        val start = if (focused == id) selection.min else b.text.length
        val end = if (focused == id) selection.max else b.text.length
        val href = if ("://" in url) url.trim() else "https://${url.trim()}"
        val label = name.ifBlank { if (end > start) b.text.substring(start, end) else url.trim() }
        applyStructural(DocEditor.replaceText(doc, id, start, end, label, listOf(Span(0, label.length, SpanKind.URL, href)), plain = true))
    }

    fun removeLinkAtCaret() {
        val id = focused ?: return
        val b = doc.block(id) ?: return
        val l = Spans.linkAt(b.spans, selection.end) ?: return
        applyDoc(DocEditor.updateBlock(doc, id) { it.copy(spans = it.spans.filterNot { s -> s == l }) })
    }

    // ---- Find & Replace ----

    fun openFind() { find = FindState() }
    fun closeFind() { find = null }
    fun updateFind(f: FindState) { find = f.copy(index = if (f.query != find?.query) 0 else f.index) }

    fun matches(): List<Match> = find?.let { Find.matches(doc, it.query, it.matchCase, it.wholeWords) }.orEmpty()

    fun stepFind(by: Int) {
        val f = find ?: return
        val n = matches().size
        if (n == 0) return
        find = f.copy(index = ((f.index + by) % n + n) % n)
    }

    fun replaceCurrent() {
        val f = find ?: return
        val m = matches().getOrNull(f.index) ?: return
        applyDoc(Find.replace(doc, m, f.replacement))
    }

    fun replaceAll(): Int {
        val f = find ?: return 0
        val (d, n) = Find.replaceAll(doc, f.query, f.replacement, f.matchCase, f.wholeWords)
        applyDoc(d)
        return n
    }

    // ---- Note actions ----

    private fun withNote(block: suspend (Long) -> Unit) = viewModelScope.launch { saveNow(); noteId.value?.let { block(it) } }

    fun setPinned(pinned: Boolean) = withNote { repo.setPinned(listOf(it), pinned) }
    fun moveTo(folder: Long?) = withNote { repo.moveNotes(listOf(it), folder) }
    fun trash(onDone: () -> Unit) = viewModelScope.launch {
        saveNow()
        noteId.value?.let { repo.trash(listOf(it)) }
        onDone()
    }
    fun recover() = withNote { repo.recover(listOf(it)) }
    fun duplicate(onOpen: (Long) -> Unit) = viewModelScope.launch {
        saveNow()
        noteId.value?.let { repo.duplicate(it, lock.key.value) }?.let(onOpen)
    }
    fun setBackground(key: String?) = withNote { id -> repo.setOptions(id) { it.copy(background = key) } }
    fun setReadOnly(on: Boolean) = withNote { id -> repo.setOptions(id) { it.copy(readOnly = on) } }
    fun setMath(mode: MathMode?) = withNote { id -> repo.setOptions(id) { it.copy(math = mode) } }

    fun plainText(): String = NoteText.plain(doc)
    fun markdown(): String = Markdown.export(doc)
    fun title(): String = NoteText.summary(doc).title

    val hasPassword: Boolean get() = settings.value.hasPassword
    val sessionOpen: Boolean get() = lock.key.value != null

    /** Locks this note with the open session's key; false when the password is needed first. */
    fun lockWithSession(): Boolean {
        val key = lock.key.value ?: return false
        withNote { repo.lockNote(it, key) }
        return true
    }

    suspend fun lockWithPassword(password: String): Boolean {
        val key = repo.unlock(password) ?: return false
        lock.open(key)
        saveNow()
        noteId.value?.let { repo.lockNote(it, key) }
        return true
    }

    /** Sets the notes password (first time) and locks this note with it. */
    suspend fun createPasswordAndLock(password: String): Result<Unit> {
        val key: SecretKey = repo.setPassword(password).getOrElse { return Result.failure(it as? LockException ?: it) }
        lock.open(key)
        saveNow()
        noteId.value?.let { repo.lockNote(it, key) }
        return Result.success(Unit)
    }

    fun lockNow() = viewModelScope.launch { saveNow(); lock.lock() }

    fun removeLock() = viewModelScope.launch {
        val key = lock.key.value ?: return@launch
        saveNow()
        noteId.value?.let { repo.removeLock(it, key) }
    }

    // ---- Saving ----

    private fun changed() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch { delay(600); saveNow() }
    }

    /** Writes the note now: creates it on its first content, re-seals a locked one. */
    suspend fun saveNow() = saveLock.withLock {
        if (!loaded || lockedOut) return@withLock
        val d = doc
        val id = noteId.value
        if (id == null) {
            if (d.isBlank) return@withLock
            noteId.value = repo.createNote(d, route.folderId, route.quick)
            createdHere = true
        } else {
            val n = repo.note(id) ?: return@withLock
            if (n.deletedAt != null) return@withLock
            if (n.locked) lock.key.value?.let { repo.saveNote(id, d, it) } else repo.saveNote(id, d)
        }
    }

    override fun onCleared() {
        saveJob?.cancel()
        val discard = createdHere && doc.isBlank
        writer.scope.launch {
            saveNow()
            if (discard) noteId.value?.let { repo.deleteForever(listOf(it)) }
        }
    }

    private companion object {
        val urlRe = Regex("""https?://[^\s]+|www\.[^\s]+""")
    }
}
