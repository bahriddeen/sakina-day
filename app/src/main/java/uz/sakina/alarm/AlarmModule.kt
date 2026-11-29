package uz.sakina.alarm

import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.io.File
import javax.inject.Singleton
import uz.sakina.alarm.data.AlarmBackup
import uz.sakina.alarm.data.AlarmRearm
import uz.sakina.alarm.platform.AlarmController
import uz.sakina.alarm.platform.AndroidRingPlatform
import uz.sakina.alarm.platform.RingFile
import uz.sakina.alarm.platform.RingPlatform
import uz.sakina.more.MiniAppBackup
import uz.sakina.more.MiniAppLifecycle

@Module
@InstallIn(SingletonComponent::class)
abstract class AlarmModule {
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
