package uz.sakina.notify

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import uz.sakina.data.PlannerRepository
import uz.sakina.data.settings.SettingsRepository

/** While the app process lives, any change to settings, activities or nearby overrides re-plans the alarms. */
@Singleton
class RescheduleObserver @Inject constructor(
    private val scheduler: AlarmScheduler,
    private val settings: SettingsRepository,
    private val planner: PlannerRepository,
    private val dayState: uz.sakina.ui.state.DayStateSource,
    private val widget: uz.sakina.widget.WidgetUpdater,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun start() {
        // The days watched follow the app's today, so a process that lives for days still sees ticks and skips.
        val nearbyOverrides = dayState.day.flatMapLatest { (today, _) -> planner.observeOverrides(today.minusDays(2), today.plusDays(3)) }
        scope.launch {
            combine(settings.settings, planner.observeActivities(), nearbyOverrides) { _, _, _ -> Unit }
                .debounce(800)
                .collectLatest {
                    runCatching { scheduler.reschedule() }
                    widget.refresh()
                }
        }
    }
}
