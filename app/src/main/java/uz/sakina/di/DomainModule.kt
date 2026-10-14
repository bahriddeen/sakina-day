package uz.sakina.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import uz.sakina.planner.CategoryClassifier

@Module
@InstallIn(SingletonComponent::class)
object DomainModule {
    @Provides @Singleton
    fun categoryClassifier(): CategoryClassifier = CategoryClassifier.load()
}
