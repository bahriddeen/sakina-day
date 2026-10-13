package so.mindful.more

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import dagger.multibindings.Multibinds
import javax.inject.Inject
import so.mindful.R
import so.mindful.ui.nav.SettingsRoute

/** The app's own settings, listed last in the hub. Its screens are part of the main graph. */
class SettingsMiniApp @Inject constructor() : MiniApp {
    override val id = "settings"
    override val order = 1000
    override val section = MiniAppSection.APP
    override val title = R.string.settings_title
    override val description = R.string.more_settings_description
    override val icon: ImageVector = Icons.Outlined.Settings
    override val route: Any = SettingsRoute
}

@Module
@InstallIn(SingletonComponent::class)
abstract class MoreModule {
    // Declared so the sets exist even before any mini-app contributes to them.
    @Multibinds abstract fun miniApps(): Set<MiniApp>
    @Multibinds abstract fun lifecycles(): Set<MiniAppLifecycle>
    @Multibinds abstract fun backups(): Set<MiniAppBackup>

    @Binds @IntoSet abstract fun settings(app: SettingsMiniApp): MiniApp
}
