package uz.sakina.notes.ui

import uz.sakina.ui.icons.Cupertino
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.sakina.R
import uz.sakina.notes.NoteLists
import uz.sakina.notes.data.NoteRow
import uz.sakina.notes.data.NoteSort
import uz.sakina.notes.data.NotesRepository
import uz.sakina.notes.doc.Block
import uz.sakina.notes.doc.BlockType
import uz.sakina.notes.doc.DocEditor
import uz.sakina.notes.doc.Markdown
import uz.sakina.notes.doc.NoteDoc
import uz.sakina.notes.doc.NoteMath

// ---- Math Examples ----

/** Everything Math Results understands, each example worked out live by the same code the notes use. */
@Composable
fun MathGuideScreen(onBack: () -> Unit) {
    val bread = stringResource(R.string.notes_math_bread)
    val milk = stringResource(R.string.notes_math_milk)
    val coffee = stringResource(R.string.notes_math_coffee)
    val rent = stringResource(R.string.notes_math_rent)
    val food = stringResource(R.string.notes_math_food)
    val sections = listOf(
        R.string.notes_math_arith to listOf("12 × 4 + 6 =", "(3 + 5) / 2 =", "2^8 =", "10 ÷ 4 ="),
        R.string.notes_math_vars to listOf("$rent = 400", "$food = 150", "$rent + $food ="),
        R.string.notes_math_total to listOf("$bread 3.50", "$milk 1.20", "$coffee 4", "total ="),
        R.string.notes_math_money to listOf("$12.50 × 3 =", "€40 - €12.5 ="),
        R.string.notes_math_percent to listOf("20% of 85 =", "120 + 15% =", "80 - 25% ="),
        R.string.notes_math_functions to listOf("sqrt(144) =", "round(7.6) =", "sin 30 =", "2 × pi × 3 ="),
    )
    Column(Modifier.fillMaxSize().background(NotesColors.Page)) {
        NotesTopBar(stringResource(R.string.notes_back), onBack)
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            item { LargeTitle(stringResource(R.string.notes_math_examples)) }
            item {
                GroupCard {
                    Text(stringResource(R.string.notes_math_how_text), style = NotesType.Body.copy(fontSize = 15.sp), modifier = Modifier.padding(16.dp))
                }
            }
            for ((title, lines) in sections) {
                item { GroupHeader(stringResource(title)) }
                item {
                    val doc = remember(lines) { NoteDoc(lines.mapIndexed { i, l -> Block(i + 1L, BlockType.BODY, l) }) }
                    val answers = remember(doc) { NoteMath.answers(doc) }
                    GroupCard {
                        Column(Modifier.padding(16.dp)) {
                            for (b in doc.blocks) {
                                Text(
                                    buildAnnotatedString {
                                        append(b.text)
                                        answers[b.id]?.let { withStyle(SpanStyle(color = NotesColors.Accent, fontWeight = FontWeight.Medium)) { append(" $it") } }
                                    },
                                    style = NotesType.Body.copy(fontFeatureSettings = "tnum"),
                                    modifier = Modifier.padding(vertical = 2.dp),
                                )
                            }
                        }
                    }
                    if (title == R.string.notes_math_total) GroupFooter(stringResource(R.string.notes_math_total_hint))
                }
            }
        }
    }
}

// ---- Share into Notes ----

@HiltViewModel
class AddToNoteViewModel @Inject constructor(private val repo: NotesRepository, private val clock: Clock, dayState: uz.sakina.ui.state.DayStateSource) : ViewModel() {
    val notes: StateFlow<List<NoteRow>> = repo.rows.map { rows -> NoteLists.sorted(rows, NoteSort.EDITED, true).take(60) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    /** The app's today and timezone for "Today", "Yesterday" and times on rows; rolls over at the app's midnight. */
    val day: StateFlow<uz.sakina.ui.state.AppDay> = dayState.day
        .stateIn(viewModelScope, SharingStarted.Eagerly, uz.sakina.ui.state.AppDay(LocalDate.now(clock), clock.zone))

    /** Adds the text at the end of note [id] (or a new Quick Note when null) and returns the note's id. */
    suspend fun add(id: Long?, text: String): Long {
        if (id == null) {
            val s = repo.currentSettings()
            val lines = Markdown.parse(text)
            val doc = NoteDoc(lines.mapIndexed { i, l -> Block(i + 1L, if (i == 0 && l.type == BlockType.BODY) s.startWith else l.type, l.text, l.spans, l.indent, l.checked) })
            return repo.createNote(DocEditor.normalize(doc), null, quick = true)
        }
        val n = repo.note(id) ?: return add(null, text)
        val doc = repo.docOf(n) ?: return add(null, text)
        var next = doc.nextId()
        val added = Markdown.parse(text).map { l -> Block(next++, l.type, l.text, l.spans, l.indent, l.checked) }
        val trimmed = if (doc.blocks.lastOrNull()?.let { it.type == BlockType.BODY && it.text.isEmpty() } == true) doc.blocks.dropLast(1) else doc.blocks
        repo.saveNote(id, DocEditor.normalize(NoteDoc(trimmed + added)))
        return id
    }
}

/** "Add to Note" for text shared from another app: pick a note, or start a new one. */
@Composable
fun AddToNoteScreen(text: String, onDone: (Long) -> Unit, onBack: () -> Unit, vm: AddToNoteViewModel = hiltViewModel()) {
    val notes by vm.notes.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val appDay by vm.day.collectAsStateWithLifecycle()
    val today = appDay.today
    Column(Modifier.fillMaxSize().background(NotesColors.Page)) {
        NotesTopBar(stringResource(R.string.notes_cancel), onBack)
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            item { LargeTitle(stringResource(R.string.notes_add_to_note)) }
            item {
                GroupCard {
                    Text(text.take(400), style = NotesType.Subhead, maxLines = 6, modifier = Modifier.padding(16.dp))
                }
            }
            item { GroupHeader(stringResource(R.string.notes_choose_note)) }
            item {
                GroupCard {
                    Row {
                        NotesRow(
                            stringResource(R.string.notes_new_note), titleColor = NotesColors.Accent,
                            leading = { Icon(Cupertino.BoltFill, null, tint = NotesColors.Accent, modifier = Modifier.size(22.dp)) },
                        ) { scope.launch { onDone(vm.add(null, text)) } }
                    }
                    notes.forEach { r ->
                        RowSeparator(16.dp)
                        NoteRowItem(r, noteDate(r.editedAt, appDay.zone, today), null, null, onClick = { scope.launch { onDone(vm.add(r.id, text)) } }, onLongClick = null)
                    }
                }
            }
        }
    }
}

