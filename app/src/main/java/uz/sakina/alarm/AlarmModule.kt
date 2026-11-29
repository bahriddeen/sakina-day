package uz.sakina.alarm

import android.content.Context
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.io.File
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import uz.sakina.R
import uz.sakina.alarm.data.AlarmBackup
import uz.sakina.alarm.data.AlarmRearm
import uz.sakina.alarm.platform.AlarmController
import uz.sakina.alarm.platform.AndroidRingPlatform
import uz.sakina.alarm.platform.AppLanguage
import uz.sakina.alarm.platform.RingFile
import uz.sakina.alarm.platform.RingPlatform
import uz.sakina.alarm.ui.AlarmEditRoute
import uz.sakina.alarm.ui.AlarmEditScreen
import uz.sakina.alarm.ui.AlarmHealthRoute
import uz.sakina.alarm.ui.AlarmHealthScreen
import uz.sakina.alarm.ui.AlarmListRoute
import uz.sakina.alarm.ui.AlarmListScreen
import uz.sakina.alarm.ui.AlarmText
import uz.sakina.more.MiniApp
import uz.sakina.more.MiniAppBackup
import uz.sakina.more.MiniAppLifecycle
import uz.sakina.more.MiniAppStatus
import uz.sakina.ui.clock
import uz.sakina.ui.icons.Cupertino
import uz.sakina.ui.state.DayStateSource

/** Last in More, after Notes. Its card says when the next alarm rings. */
class AlarmMiniApp @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val file: RingFile,
    private val dayState: DayStateSource,
) : MiniApp {
    override val id = AlarmController.ALARM_ID
    override val order = 40
    override val title = R.string.alarm_title
    override val description = R.string.alarm_description
    override val icon: ImageVector = Cupertino.Alarm
    override val route: Any = AlarmListRoute

    /** Anew every minute, so "tomorrow" becomes "today" while More is open. */
    override fun status(): Flow<MiniAppStatus?> = combine(file.data, dayState.ticks) { d, now ->
        val next = d.next(now) ?: return@combine MiniAppStatus(null, R.string.alarm_status_none)
        val zone = ZoneId.systemDefault()
        MiniAppStatus(null, R.string.alarm_status_next, listOf(clock(next.at, zone), AlarmText(AppLanguage.of(context, d.language)).day(next.at, now, zone)))
    }

    override fun NavGraphBuilder.screens(nav: NavController) {
        composable<AlarmListRoute> {
            AlarmListScreen(
                onBack = { nav.popBackStack() },
                onOpen = { nav.navigate(AlarmEditRoute(it)) { launchSingleTop = true } },
                onOpenHealth = { nav.navigate(AlarmHealthRoute) { launchSingleTop = true } },
            )
        }
        composable<AlarmEditRoute> { AlarmEditScreen(onClose = { nav.popBackStack() }) }
        composable<AlarmHealthRoute> { AlarmHealthScreen(onBack = { nav.popBackStack() }) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AlarmModule {
    @Binds @IntoSet abstract fun miniApp(app: AlarmMiniApp): MiniApp
    @Binds @IntoSet abstract fun lifecycle(controller: AlarmController): MiniAppLifecycle
    @Binds @IntoSet abstract fun backup(backup: AlarmBackup): MiniAppBackup
    @Binds abstract fun rearm(controller: AlarmController): AlarmRearm
    @Binds abstract fun platform(impl: AndroidRingPlatform): RingPlatform

    companion object {
        /** In device-protected storage: readable after a restart, before the phone is unlocked. */
        @Provides @Singleton
        fun ringFile(@ApplicationContext context: Context): RingFile =
            RingFile(File(context.createDeviceProtectedStorageContext().filesDir, "alarm/ring.json"))
    }
}
