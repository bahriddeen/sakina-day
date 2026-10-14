package so.mindful.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import so.mindful.sound.DoneSound
import so.mindful.sound.SoundPoolDoneSound
import so.mindful.ui.settings.AndroidLocationProvider
import so.mindful.ui.settings.LocationProvider
import so.mindful.ui.settings.ZoneSource

@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {
    @Binds
    abstract fun locationProvider(impl: AndroidLocationProvider): LocationProvider

    @Binds
    abstract fun doneSound(impl: SoundPoolDoneSound): DoneSound

    companion object {
        @dagger.Provides
        fun zoneSource(): ZoneSource = ZoneSource { java.time.ZoneId.systemDefault() }
    }
}
