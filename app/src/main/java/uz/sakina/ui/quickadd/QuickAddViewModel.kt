package uz.sakina.ui.quickadd

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.sakina.data.PlannerRepository
import uz.sakina.planner.Activity
import uz.sakina.planner.CategoryClassifier
import uz.sakina.planner.DayPlanner
import uz.sakina.planner.nextOccurrence
import uz.sakina.planner.parse.Draft
import uz.sakina.planner.parse.ParseResult
import uz.sakina.planner.parse.QuickAddContext
import uz.sakina.planner.parse.QuickAddResolver
import uz.sakina.planner.parse.SmartAddParser
import uz.sakina.planner.parse.Token
import uz.sakina.prayer.Prayer
import uz.sakina.sound.UiSound
import uz.sakina.sound.UiSounds
import uz.sakina.ui.state.DayStateSource

/** When the drafted task would next happen. [start] is null when there is no location. */
/** [zone]: the app's timezone, which [start] is shown in. */
data class QuickAddPreview(val date: LocalDate, val start: Instant?, val zone: java.time.ZoneId)

data class QuickAddState(
    val text: String = "",
    val presetPrayer: Prayer? = null,
    val presetDate: LocalDate? = null,
    val disabled: Set<IntRange> = emptySet(),
    val parse: ParseResult = ParseResult("", emptyList(), null, null, null, null, null, null),
    val draft: Draft? = null,
    val preview: QuickAddPreview? = null,
    /** The real today, for naming a typed date "Today" or "Tomorrow". */
    val today: LocalDate? = null,
) {
    val canLog: Boolean get() = draft != null
}

@HiltViewModel
class QuickAddViewModel @Inject constructor(
    private val planner: PlannerRepository,
    private val dayState: DayStateSource,
    classifier: CategoryClassifier,
    private val clock: Clock,
    private val sounds: UiSounds = UiSounds.None,
) : ViewModel() {
    private val resolver = QuickAddResolver(classifier)
    private val _state = MutableStateFlow(QuickAddState())
    val state: StateFlow<QuickAddState> = _state.asStateFlow()
    private var job: Job? = null

    fun open(prayer: Prayer?, date: LocalDate?) {
        _state.value = QuickAddState(presetPrayer = prayer, presetDate = date)
        recompute()
    }

    fun onTextChange(text: String) {
        // Disabled ranges refer to positions in the old text; drop them when the text changes.
        _state.update { it.copy(text = text, disabled = if (text == it.text) it.disabled else emptySet()) }
        recompute()
    }

    fun clearPresetPrayer() {
        _state.update { it.copy(presetPrayer = null) }
        recompute()
    }

    fun toggleToken(token: Token) {
        _state.update { s -> s.copy(disabled = if (token.range in s.disabled) s.disabled - setOf(token.range) else s.disabled + setOf(token.range)) }
        recompute()
    }

    private fun recompute() {
        job?.cancel()
        job = viewModelScope.launch {
            val s = _state.value
            val day = dayState.state.first()
            val today = s.presetDate ?: day.today
            val parse = SmartAddParser({ day.settings.weekStart.day }) { today }.parse(s.text, s.disabled)
            val title = parse.title.trim()
            val lastDuration = if (title.isNotEmpty()) planner.lastDurationFor(title) else null
            val lastCategory = if (title.isNotEmpty()) planner.lastCategoryFor(title) else null
            val ctx = QuickAddContext(
                today = today,
                nextPrayer = s.presetPrayer ?: day.next?.first,
                lastDurationFor = { lastDuration },
                lastCategoryFor = { lastCategory },
            )
            val draft = resolver.resolve(parse, ctx)
            val preview = draft?.let { preview(it, today) }
            _state.update { if (it.text == s.text && it.disabled == s.disabled && it.presetPrayer == s.presetPrayer) it.copy(parse = parse, draft = draft, preview = preview, today = day.today) else it }
        }
    }

    private suspend fun preview(draft: Draft, today: LocalDate): QuickAddPreview? {
        val date = draft.rule.nextOccurrence(maxOf(today, draft.startDate), draft.startDate, null) ?: return null
        val day = dayState.state.first()
        val existing = planner.observeActivities().first()
        val probe = toActivity(draft, id = -1, sortOrder = Int.MAX_VALUE)
        val plan = DayPlanner.plan(date, day.schedule(date), day.zone, existing + probe, emptyList())
        val start = (plan.blocks.flatMap { it.tasks } + plan.looseTasks).firstOrNull { it.activity.id == -1L }?.start
        return QuickAddPreview(date, start, day.zone)
    }

    private fun toActivity(draft: Draft, id: Long, sortOrder: Int) = Activity(
        id = id,
        title = draft.title,
        category = draft.category,
        anchor = draft.anchor,
        durationMin = draft.durationMin,
        rule = draft.rule,
        startDate = draft.startDate,
        endDate = draft.endDate,
        sortOrder = sortOrder,
        createdAt = clock.instant(),
        // A repeat typed in Quick add is a plain repeating task; "Track as a habit" is turned on in the editor.
        trackHabit = false,
    )

    /** Saves the current draft. Returns false when there is nothing valid to save. */
    suspend fun log(): Boolean {
        job?.join()
        val draft = _state.value.draft ?: return false.also { sounds.play(UiSound.ERROR) }
        sounds.play(UiSound.ADD)
        planner.saveActivity(toActivity(draft, id = 0, sortOrder = planner.nextSortOrder()))
        _state.value = QuickAddState()
        return true
    }
}
