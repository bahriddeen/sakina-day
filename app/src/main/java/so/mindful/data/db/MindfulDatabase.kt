package so.mindful.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [ActivityEntity::class, OccurrenceOverrideEntity::class, PrayerLogEntity::class, BookEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class MindfulDatabase : RoomDatabase() {
    abstract fun activityDao(): ActivityDao
    abstract fun overrideDao(): OverrideDao
    abstract fun prayerLogDao(): PrayerLogDao
    abstract fun bookDao(): BookDao
}
