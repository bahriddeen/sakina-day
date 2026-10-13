package so.mindful.notify

import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import so.mindful.data.PlannerRepository
import so.mindful.data.settings.SettingsRepository

/** While the app process lives, any change to settings, activities or nearby overrides re-plans the alarms. */
@Singleton
class RescheduleObserver @Inject constructor(
    private val scheduler: AlarmScheduler,
    private val settings: SettingsRepository,
    private val planner: PlannerRepository,
    private val clock: Clock,
    private val widget: so.mindful.widget.WidgetUpdater,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @OptIn(FlowPreview::class)
    fun start() {
        val today = LocalDate.now(clock.withZone(ZoneId.systemDefault()))
        scope.launch {
            combine(settings.settings, planner.observeActivities(), planner.observeOverrides(today.minusDays(2), today.plusDays(3))) { _, _, _ -> Unit }
                .debounce(800)
                .collectLatest {
                    runCatching { scheduler.reschedule() }
                    widget.refresh()
                }
        }
    }
}
