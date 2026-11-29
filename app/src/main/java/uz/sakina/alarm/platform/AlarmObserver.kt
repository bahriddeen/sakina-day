package uz.sakina.alarm.platform

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import uz.sakina.alarm.data.AlarmRepository
import uz.sakina.data.settings.SettingsRepository

/** While the app runs, a change to the alarms, the codes, the city, the prayer settings or the language reaches the copy. */
@Singleton
class AlarmObserver @Inject constructor(
    private val controller: AlarmController,
    private val repo: AlarmRepository,
    private val settings: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @OptIn(FlowPreview::class)
    fun start() {
        scope.launch {
            combine(repo.alarms, repo.codes, settings.settings.map { it.prayerSettings() to it.language }) { a, c, s -> Triple(a, c, s) }
                .distinctUntilChanged()
                .debounce(500)
                .collectLatest { runCatching { controller.sync() } }
        }
    }
}
