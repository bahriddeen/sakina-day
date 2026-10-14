package so.mindful.notes.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import so.mindful.R
import so.mindful.notes.data.LockError
import so.mindful.notes.data.LockException
import so.mindful.notes.data.NoteLockSession
import so.mindful.notes.data.NoteSort
import so.mindful.notes.data.NotesRepository
import so.mindful.notes.data.NotesSettingsEntity
import so.mindful.notes.doc.BlockType
import so.mindful.notes.doc.MathMode

@HiltViewModel
class NotesSettingsViewModel @Inject constructor(private val repo: NotesRepository, private val lock: NoteLockSession) : ViewModel() {
    val settings: StateFlow<NotesSettingsEntity> = repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotesSettingsEntity())

    fun update(change: (NotesSettingsEntity) -> NotesSettingsEntity) = viewModelScope.launch { repo.updateSettings(change) }

    /** Null when done, or the reason it was refused. */
    suspend fun password(ask: PasswordAsk, current: String, new: String): LockError? {
        val r = when (ask) {
            PasswordAsk.CREATE -> repo.setPassword(new).map { lock.open(it) }
            PasswordAsk.CHANGE -> repo.changePassword(current, new).map { lock.open(it) }
            PasswordAsk.REMOVE -> repo.removePassword(current).map { lock.lock() }
            else -> Result.success(Unit)
        }
        return (r.exceptionOrNull() as? LockException)?.error
    }
}

@Composable
fun NotesSettingsScreen(onBack: () -> Unit, onOpenMathGuide: () -> Unit, vm: NotesSettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    var password by remember { mutableStateOf<PasswordAsk?>(null) }
    val wrong = stringResource(R.string.notes_password_incorrect)
    val short = stringResource(R.string.notes_password_rule)
    NotesSettingsContent(s, onBack, vm::update, onOpenMathGuide, onPassword = { password = it })
    password?.let { ask ->
        PasswordDialog(ask, onSubmit = { cur, new ->
            when (vm.password(ask, cur, new)) {
                null -> null
                LockError.TOO_SHORT -> short
                else -> wrong
            }
        }, onDismiss = { password = null })
    }
}

@Composable
fun NotesSettingsContent(
    s: NotesSettingsEntity,
    onBack: () -> Unit,
    onUpdate: ((NotesSettingsEntity) -> NotesSettingsEntity) -> Unit,
    onOpenMathGuide: () -> Unit,
    onPassword: (PasswordAsk) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(NotesColors.Page)) {
        NotesTopBar(stringResource(R.string.notes_folders), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 32.dp)) {
            LargeTitle(stringResource(R.string.notes_settings))
            GroupCard {
                ChoiceRow(
                    stringResource(R.string.notes_start_with), s.startWith,
                    listOf(BlockType.TITLE to R.string.notes_style_title, BlockType.HEADING to R.string.notes_style_heading, BlockType.SUBHEADING to R.string.notes_style_subheading, BlockType.BODY to R.string.notes_style_body),
                ) { v -> onUpdate { it.copy(startWith = v) } }
                RowSeparator(16.dp)
                ChoiceRow(
                    stringResource(R.string.notes_sort_notes), s.sortBy,
                    listOf(NoteSort.EDITED to R.string.notes_sort_edited, NoteSort.CREATED to R.string.notes_sort_created, NoteSort.TITLE to R.string.notes_sort_title),
                ) { v -> onUpdate { it.copy(sortBy = v, sortDescending = v != NoteSort.TITLE) } }
                RowSeparator(16.dp)
                ChoiceRow(
                    stringResource(R.string.notes_order), s.sortDescending,
                    if (s.sortBy == NoteSort.TITLE) listOf(false to R.string.notes_ascending, true to R.string.notes_descending)
                    else listOf(true to R.string.notes_newest, false to R.string.notes_oldest),
                ) { v -> onUpdate { it.copy(sortDescending = v) } }
                RowSeparator(16.dp)
                ChoiceRow(
                    stringResource(R.string.notes_sort_checked), s.sortChecked,
                    listOf(false to R.string.notes_sort_checked_manual, true to R.string.notes_sort_checked_auto),
                ) { v -> onUpdate { it.copy(sortChecked = v) } }
            }
            GroupFooter(stringResource(R.string.notes_sort_checked_desc))

            GroupHeader(stringResource(R.string.notes_math_results))
            GroupCard {
                ChoiceRow(
                    stringResource(R.string.notes_math_results), s.mathMode,
                    listOf(MathMode.OFF to R.string.notes_math_off, MathMode.SUGGEST to R.string.notes_math_suggest, MathMode.INSERT to R.string.notes_math_insert),
                ) { v -> onUpdate { it.copy(mathMode = v) } }
                RowSeparator(16.dp)
                NotesRow(stringResource(R.string.notes_math_examples), onClick = onOpenMathGuide)
            }
            GroupFooter(
                stringResource(
                    when (s.mathMode) {
                        MathMode.OFF -> R.string.notes_math_off_desc
                        MathMode.SUGGEST -> R.string.notes_math_suggest_desc
                        MathMode.INSERT -> R.string.notes_math_insert_desc
                    },
                ),
            )

            GroupHeader(stringResource(R.string.notes_font_size))
            GroupCard {
                ChoiceRow(stringResource(R.string.notes_font), s.serif, listOf(false to R.string.notes_font_default, true to R.string.notes_font_serif)) { v -> onUpdate { it.copy(serif = v) } }
                RowSeparator(16.dp)
                var scale by remember(s.textScale) { mutableFloatStateOf(s.textScale) }
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    val family = if (s.serif) FontFamily.Serif else FontFamily.Default
                    Text(stringResource(R.string.notes_sample_title), style = NotesType.Body.copy(fontSize = (22 * scale).sp, fontWeight = FontWeight.Bold, fontFamily = family))
                    Text(stringResource(R.string.notes_sample_body), style = NotesType.Body.copy(fontSize = (17 * scale).sp, lineHeight = (25 * scale).sp, fontFamily = family), modifier = Modifier.padding(top = 6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                        Text("A", style = NotesType.Body.copy(fontSize = 13.sp))
                        Slider(
                            scale, { scale = it }, valueRange = 0.85f..1.45f, steps = 5,
                            onValueChangeFinished = { onUpdate { it.copy(textScale = scale) } },
                            colors = SliderDefaults.colors(thumbColor = NotesColors.Card, activeTrackColor = NotesColors.Accent, inactiveTrackColor = NotesColors.Fill, activeTickColor = NotesColors.Accent, inactiveTickColor = NotesColors.Tertiary),
                            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                        )
                        Text("A", style = NotesType.Body.copy(fontSize = 22.sp))
                    }
                }
            }
            GroupFooter(stringResource(R.string.notes_font_size_desc))

            GroupHeader(stringResource(R.string.notes_note_lock))
            GroupCard {
                if (!s.hasPassword) {
                    NotesRow(stringResource(R.string.notes_set_password), titleColor = NotesColors.Accent, chevron = false) { onPassword(PasswordAsk.CREATE) }
                } else {
                    NotesRow(stringResource(R.string.notes_change_password), chevron = false) { onPassword(PasswordAsk.CHANGE) }
                    RowSeparator(16.dp)
                    ChoiceRow(
                        stringResource(R.string.notes_lock_timeout), s.lockTimeoutSec,
                        listOf(0 to R.string.notes_timeout_immediately, 30 to R.string.notes_timeout_30s, 60 to R.string.notes_timeout_1m, 300 to R.string.notes_timeout_5m),
                    ) { v -> onUpdate { it.copy(lockTimeoutSec = v) } }
                    RowSeparator(16.dp)
                    NotesRow(stringResource(R.string.notes_remove_password), titleColor = NotesColors.Danger, chevron = false) { onPassword(PasswordAsk.REMOVE) }
                }
            }
            GroupFooter(stringResource(R.string.notes_lock_footer))
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** A setting with a few choices: the current one on the right, the rest in a menu. */
@Composable
fun <T> ChoiceRow(label: String, value: T, options: List<Pair<T, Int>>, onPick: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.fillMaxWidth().clickable { open = true }.padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = NotesType.Body, modifier = Modifier.weight(1f))
            Text(options.firstOrNull { it.first == value }?.let { stringResource(it.second) }.orEmpty(), style = NotesType.Body.copy(color = NotesColors.Secondary))
            Text("  ⌄", style = NotesType.Body.copy(color = NotesColors.Tertiary))
        }
        DropdownMenu(open, { open = false }, containerColor = NotesColors.Card, modifier = Modifier.align(Alignment.CenterEnd)) {
            for ((v, l) in options) {
                DropdownMenuItem(
                    text = { Text(stringResource(l), style = NotesType.Body) },
                    trailingIcon = if (v == value) ({ Icon(Icons.Outlined.Check, null, tint = NotesColors.Accent, modifier = Modifier.size(20.dp)) }) else null,
                    onClick = { open = false; onPick(v) },
                )
            }
        }
    }
}
