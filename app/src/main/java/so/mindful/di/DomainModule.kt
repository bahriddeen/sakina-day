package so.mindful.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import so.mindful.planner.CategoryClassifier

@Module
@InstallIn(SingletonComponent::class)
object DomainModule {
    @Provides @Singleton
    fun categoryClassifier(): CategoryClassifier = CategoryClassifier.load()
}
