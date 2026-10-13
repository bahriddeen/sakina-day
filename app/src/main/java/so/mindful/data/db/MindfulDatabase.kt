package so.mindful.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v2: remember each session's minutes so editing a task's duration never rewrites past stats. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE occurrence_override ADD COLUMN doneMinutes INTEGER")
    }
}

/** v3: link the parts of a habit whose schedule changed, so its history stays together. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE activity ADD COLUMN seriesId INTEGER")
    }
}

@Database(
    entities = [ActivityEntity::class, OccurrenceOverrideEntity::class, PrayerLogEntity::class, BookEntity::class],
    version = 3,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class MindfulDatabase : RoomDatabase() {
    abstract fun activityDao(): ActivityDao
    abstract fun overrideDao(): OverrideDao
    abstract fun prayerLogDao(): PrayerLogDao
    abstract fun bookDao(): BookDao
}
