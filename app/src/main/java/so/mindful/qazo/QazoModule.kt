package so.mindful.qazo

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mosque
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.room.withTransaction
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import so.mindful.R
import so.mindful.data.db.MindfulDatabase
import so.mindful.more.MiniApp
import so.mindful.more.MiniAppBackup
import so.mindful.more.MiniAppLifecycle
import so.mindful.more.MiniAppStatus
import so.mindful.qazo.data.QazoCounterEntity
import so.mindful.qazo.data.QazoLogEntity
import so.mindful.qazo.data.QazoPeriodEntity
import so.mindful.qazo.data.QazoProfileEntity
import so.mindful.qazo.data.QazoReminderEntity
import so.mindful.qazo.data.QazoRepository
import so.mindful.qazo.data.QazoStats
import so.mindful.qazo.notify.QazoReminders
import so.mindful.qazo.ui.QazoProfileRoute
import so.mindful.qazo.ui.QazoProfileScreen
import so.mindful.qazo.ui.QazoRoute
import so.mindful.qazo.ui.QazoScreen
import so.mindful.qazo.ui.QazoSettingsRoute
import so.mindful.qazo.ui.QazoSettingsScreen
import so.mindful.util.MindfulJson

class QazoMiniApp @Inject constructor(private val repo: QazoRepository, private val clock: Clock) : MiniApp {
    override val id = QazoReminders.QAZO_ID
    override val order = 10
    override val title = R.string.qazo_title
    override val description = R.string.qazo_description
    override val icon: ImageVector = Icons.Outlined.Mosque
    override val route: Any = QazoRoute

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override fun status(): Flow<MiniAppStatus?> = flow { emit(LocalDate.now(clock)) }.flatMapLatest { today ->
        combine(repo.observe(), repo.observeLogSince(today, clock.zone)) { s, log ->
            when {
                !s.started -> MiniAppStatus(null, R.string.qazo_status_not_started)
                s.totalRemaining == 0 -> MiniAppStatus(null, R.string.qazo_status_done)
                else -> {
                    // Today against the daily goal, like Pomodoro's ring; all-time progress is on the Qazo screen.
                    val done = QazoStats.madeUpOn(log, clock.zone, today)
                    val goal = s.profile.dailyGoal
                    MiniAppStatus(
                        progress = (done.toFloat() / goal).coerceAtMost(1f),
                        text = R.string.qazo_status,
                        args = listOf(so.mindful.qazo.ui.grouped(s.totalRemaining), done, goal),
                    )
                }
            }
        }
    }

    override fun NavGraphBuilder.screens(nav: NavController) {
        composable<QazoRoute> {
            QazoScreen(
                onBack = { nav.popBackStack() },
                onOpenProfile = { nav.navigate(QazoProfileRoute) },
                onOpenSettings = { nav.navigate(QazoSettingsRoute) },
            )
        }
        composable<QazoProfileRoute> { QazoProfileScreen(onDone = { nav.popBackStack() }) }
        composable<QazoSettingsRoute> {
            QazoSettingsScreen(onBack = { nav.popBackStack() }, onOpenProfile = { nav.navigate(QazoProfileRoute) })
        }
    }
}

@Serializable
data class QazoBackupData(
    val profile: QazoProfileEntity? = null,
    val counters: List<QazoCounterEntity> = emptyList(),
    val log: List<QazoLogEntity> = emptyList(),
    val periods: List<QazoPeriodEntity> = emptyList(),
    val reminders: List<QazoReminderEntity> = emptyList(),
)

class QazoBackup @Inject constructor(private val db: MindfulDatabase, private val reminders: QazoReminders) : MiniAppBackup {
    private val dao = db.qazoDao()
    override val key = "qazo"

    override suspend fun export(): JsonElement = MindfulJson.encodeToJsonElement(
        QazoBackupData.serializer(),
        QazoBackupData(dao.getProfile(), dao.getCounters(), dao.getAllLogs(), dao.getPeriods(), dao.getReminders()),
    )

    override fun isValid(data: JsonElement): Boolean {
        val d = runCatching { MindfulJson.decodeFromJsonElement(QazoBackupData.serializer(), data) }.getOrNull() ?: return false
        return d.log.all { it.count > 0 } && d.periods.all { !it.endDate.isBefore(it.startDate) } &&
            d.reminders.all { it.minuteOfDay in 0 until 24 * 60 } && d.counters.map { it.prayer }.distinct().size == d.counters.size
    }

    override suspend fun restore(data: JsonElement?) = db.withTransaction {
        dao.deleteLogs(); dao.deleteCounters(); dao.deletePeriods(); dao.deleteReminders(); dao.deleteProfile()
        val d = data?.let { MindfulJson.decodeFromJsonElement(QazoBackupData.serializer(), it) } ?: return@withTransaction
        d.profile?.let { dao.upsertProfile(it) }
        dao.upsertCounters(d.counters)
        dao.insertLogs(d.log)
        dao.insertPeriods(d.periods)
        dao.insertReminders(d.reminders)
    }

    override suspend fun afterRestore() = reminders.reschedule()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class QazoModule {
    @Binds @IntoSet abstract fun miniApp(app: QazoMiniApp): MiniApp
    @Binds @IntoSet abstract fun lifecycle(reminders: QazoReminders): MiniAppLifecycle
    @Binds @IntoSet abstract fun backup(backup: QazoBackup): MiniAppBackup
}
