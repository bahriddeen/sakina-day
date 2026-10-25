package uz.sakina.more

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds

@Module
@InstallIn(SingletonComponent::class)
abstract class MoreModule {
    // Declared so the sets exist even before any mini-app contributes to them.
    @Multibinds abstract fun miniApps(): Set<MiniApp>
    @Multibinds abstract fun lifecycles(): Set<MiniAppLifecycle>
    @Multibinds abstract fun backups(): Set<MiniAppBackup>

}
