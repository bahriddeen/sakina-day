package uz.sakina.focus

import uz.sakina.ui.icons.Cupertino
import androidx.compose.material.icons.Icons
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
import uz.sakina.R
import uz.sakina.data.db.MindfulDatabase
import uz.sakina.focus.data.FocusRepository
import uz.sakina.focus.data.FocusSessionEntity
import uz.sakina.focus.data.FocusSettingsEntity
import uz.sakina.focus.platform.FocusController
import uz.sakina.focus.ui.FocusRoute
import uz.sakina.focus.ui.FocusScreen
import uz.sakina.focus.ui.FocusSettingsRoute
import uz.sakina.focus.ui.FocusSettingsScreen
import uz.sakina.more.MiniApp
import uz.sakina.more.MiniAppBackup
import uz.sakina.more.MiniAppLifecycle
import uz.sakina.more.MiniAppStatus
import uz.sakina.util.MindfulJson

class FocusMiniApp @Inject constructor(private val repo: FocusRepository, private val dayState: uz.sakina.ui.state.DayStateSource) : MiniApp {
    override val id = FocusController.FOCUS_ID
    override val order = 20
    override val title = R.string.focus_title
    override val description = R.string.focus_description
    override val icon: ImageVector = Cupertino.Timer
    override val route: Any = FocusRoute

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    // The app's day (not the phone's), and a new one at the app's midnight while More is open.
    override fun status(): Flow<MiniAppStatus?> = dayState.day.flatMapLatest { (today, zone) ->
        combine(repo.sessionsSince(today.atStartOfDay(zone).toInstant()), repo.settings, repo.timer) { sessions, settings, timer ->
            val done = sessions.count { it.completed && it.session.mode == FocusMode.FOCUS }
            val minutes = (sessions.filter { it.session.mode == FocusMode.FOCUS }.sumOf { it.session.focusedMs } / 60_000).toInt()
            val text = when (timer) {
                is FocusTimer.Running -> R.string.focus_status_running
                is FocusTimer.Paused -> R.string.focus_status_paused
                is FocusTimer.Idle -> R.string.focus_status
            }
            MiniAppStatus(done.toFloat() / settings.dailyGoal, text, listOf(done, settings.dailyGoal, minutes))
        }
    }

    override fun NavGraphBuilder.screens(nav: NavController) {
        composable<FocusRoute> { FocusScreen(onBack = { nav.popBackStack() }, onOpenSettings = { nav.navigate(FocusSettingsRoute) }) }
        composable<FocusSettingsRoute> { FocusSettingsScreen(onBack = { nav.popBackStack() }) }
    }
}

@Serializable
data class FocusBackupData(val settings: FocusSettingsEntity? = null, val sessions: List<FocusSessionEntity> = emptyList())

/** Settings and session history; the live timer is not backed up (an import stops it). */
class FocusBackup @Inject constructor(private val db: MindfulDatabase, private val controller: FocusController) : MiniAppBackup {
    private val dao = db.focusDao()
    override val key = "focus"

    override suspend fun export(): JsonElement =
        MindfulJson.encodeToJsonElement(FocusBackupData.serializer(), FocusBackupData(dao.getSettings(), dao.getAllSessions()))

    override fun isValid(data: JsonElement): Boolean {
        val d = runCatching { MindfulJson.decodeFromJsonElement(FocusBackupData.serializer(), data) }.getOrNull() ?: return false
        return d.sessions.all { !it.endedAt.isBefore(it.startedAt) && it.focusedMs >= 0 }
    }

    override suspend fun restore(data: JsonElement?) = db.withTransaction {
        dao.deleteSessions(); dao.deleteSettings(); dao.deleteState()
        val d = data?.let { MindfulJson.decodeFromJsonElement(FocusBackupData.serializer(), it) } ?: return@withTransaction
        d.settings?.let { dao.upsertSettings(it) }
        dao.insertSessions(d.sessions)
    }

    override suspend fun afterRestore() = controller.restore()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class FocusModule {
    @Binds @IntoSet abstract fun miniApp(app: FocusMiniApp): MiniApp
    @Binds @IntoSet abstract fun lifecycle(controller: FocusController): MiniAppLifecycle
    @Binds @IntoSet abstract fun backup(backup: FocusBackup): MiniAppBackup
}
