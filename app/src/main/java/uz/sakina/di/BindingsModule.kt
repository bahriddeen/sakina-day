package uz.sakina.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import uz.sakina.sound.SoundPoolUiSounds
import uz.sakina.sound.UiSounds
import uz.sakina.ui.settings.AndroidLocationProvider
import uz.sakina.ui.settings.LocationProvider
import uz.sakina.ui.settings.ZoneSource

@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {
    @Binds
    abstract fun locationProvider(impl: AndroidLocationProvider): LocationProvider

    @Binds
    abstract fun uiSounds(impl: SoundPoolUiSounds): UiSounds

    companion object {
        @dagger.Provides
        fun zoneSource(): ZoneSource = ZoneSource { java.time.ZoneId.systemDefault() }
    }
}
