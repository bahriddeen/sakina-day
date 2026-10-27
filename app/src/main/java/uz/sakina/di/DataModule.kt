package uz.sakina.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Singleton
import uz.sakina.data.backup.SnapshotFile
import uz.sakina.data.db.MindfulDatabase

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides @Singleton
    fun database(@ApplicationContext context: Context): MindfulDatabase =
        Room.databaseBuilder(context, MindfulDatabase::class.java, "mindful.db")
            .addMigrations(*uz.sakina.data.db.ALL_MIGRATIONS)
            .build()

    /** The phone's clock, in the phone's zone as it is now (`Clock.systemDefaultZone()` keeps the zone it started with). */
    @Provides @Singleton
    fun clock(): Clock = PhoneClock

    private object PhoneClock : Clock() {
        override fun getZone(): ZoneId = ZoneId.systemDefault()
        override fun withZone(zone: ZoneId): Clock = Clock.system(zone)
        override fun instant(): Instant = Instant.now()
        override fun millis(): Long = System.currentTimeMillis()
    }

    /** An unreadable settings file starts over with defaults rather than stopping the app (the database is untouched). */
    @Provides @Singleton
    fun settingsStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }) {
            context.preferencesDataStoreFile("settings")
        }

    @Provides @Singleton @SnapshotFile
    fun snapshotFile(@ApplicationContext context: Context): File = File(context.filesDir, "pre-import-snapshot.json")
}
