package so.mindful.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.time.Clock
import javax.inject.Singleton
import so.mindful.data.backup.SnapshotFile
import so.mindful.data.db.MindfulDatabase

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides @Singleton
    fun database(@ApplicationContext context: Context): MindfulDatabase =
        Room.databaseBuilder(context, MindfulDatabase::class.java, "mindful.db")
            .addMigrations(so.mindful.data.db.MIGRATION_1_2, so.mindful.data.db.MIGRATION_2_3, so.mindful.data.db.MIGRATION_3_4, so.mindful.data.db.MIGRATION_4_5, so.mindful.data.db.MIGRATION_5_6, so.mindful.data.db.MIGRATION_6_7)
            .build()

    @Provides @Singleton
    fun clock(): Clock = Clock.systemDefaultZone()

    @Provides @Singleton
    fun settingsStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("settings") }

    @Provides @Singleton @SnapshotFile
    fun snapshotFile(@ApplicationContext context: Context): File = File(context.filesDir, "pre-import-snapshot.json")
}
