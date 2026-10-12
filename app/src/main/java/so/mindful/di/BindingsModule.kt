package so.mindful.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import so.mindful.ui.settings.AndroidLocationProvider
import so.mindful.ui.settings.LocationProvider

@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {
    @Binds
    abstract fun locationProvider(impl: AndroidLocationProvider): LocationProvider
}
