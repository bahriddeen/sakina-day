package uz.sakina.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import uz.sakina.alarm.data.AlarmCode
import uz.sakina.alarm.data.AlarmDao
import uz.sakina.alarm.data.AlarmEntity
import uz.sakina.focus.data.FocusDao
import uz.sakina.focus.data.FocusSessionEntity
import uz.sakina.focus.data.FocusSettingsEntity
import uz.sakina.focus.data.FocusStateEntity
import uz.sakina.notes.data.NotesDao
import uz.sakina.notes.data.NotesFolderEntity
import uz.sakina.notes.data.NotesNoteEntity
import uz.sakina.notes.data.NotesSettingsEntity
import uz.sakina.qazo.data.QazoCounterEntity
import uz.sakina.qazo.data.QazoDao
import uz.sakina.qazo.data.QazoLogEntity
import uz.sakina.qazo.data.QazoPeriodEntity
import uz.sakina.qazo.data.QazoProfileEntity
import uz.sakina.qazo.data.QazoReminderEntity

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

/** v4: tables for the More hub's mini-apps (Qazo tracker, Pomodoro). Adds tables only; existing data is untouched. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `qazo_profile` (`id` INTEGER NOT NULL, `birthDate` TEXT, `gender` TEXT, `pubertyAge` INTEGER, `startAge` INTEGER, `avgHayzDays` INTEGER, `includeWitr` INTEGER NOT NULL, `dailyGoal` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `qazo_counter` (`prayer` TEXT NOT NULL, `baseline` INTEGER NOT NULL, PRIMARY KEY(`prayer`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `qazo_log` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `prayer` TEXT NOT NULL, `kind` TEXT NOT NULL, `count` INTEGER NOT NULL, `at` INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_qazo_log_at` ON `qazo_log` (`at`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `qazo_period` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `kind` TEXT NOT NULL, `startDate` TEXT NOT NULL, `endDate` TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `qazo_reminder` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `minuteOfDay` INTEGER NOT NULL, `enabled` INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `focus_settings` (`id` INTEGER NOT NULL, `focusMin` INTEGER NOT NULL, `shortBreakMin` INTEGER NOT NULL, `longBreakMin` INTEGER NOT NULL, `roundsUntilLongBreak` INTEGER NOT NULL, `dailyGoal` INTEGER NOT NULL, `autoStartBreaks` INTEGER NOT NULL, `autoStartFocus` INTEGER NOT NULL, `sound` INTEGER NOT NULL, `vibrate` INTEGER NOT NULL, `keepScreenOn` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `focus_state` (`id` INTEGER NOT NULL, `status` TEXT NOT NULL, `mode` TEXT NOT NULL, `round` INTEGER NOT NULL, `startedAt` INTEGER, `endsAt` INTEGER, `remainingMs` INTEGER, `plannedMs` INTEGER, `label` TEXT, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `focus_session` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `mode` TEXT NOT NULL, `startedAt` INTEGER NOT NULL, `endedAt` INTEGER NOT NULL, `plannedMs` INTEGER NOT NULL, `focusedMs` INTEGER NOT NULL, `completed` INTEGER NOT NULL, `label` TEXT)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_session_startedAt` ON `focus_session` (`startedAt`)")
    }
}

/** v5: the user's own order for the Habits list. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE activity ADD COLUMN habitOrder INTEGER")
    }
}

/** v6: habit look and kind (icon, colour, description, streak goal, build/quit), book look, pages per day, day notes. */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE activity ADD COLUMN kind TEXT NOT NULL DEFAULT 'BUILD'")
        db.execSQL("ALTER TABLE activity ADD COLUMN iconKey TEXT")
        db.execSQL("ALTER TABLE activity ADD COLUMN colorKey TEXT")
        db.execSQL("ALTER TABLE activity ADD COLUMN description TEXT")
        db.execSQL("ALTER TABLE activity ADD COLUMN streakGoal INTEGER")
        db.execSQL("ALTER TABLE book ADD COLUMN iconKey TEXT")
        db.execSQL("ALTER TABLE book ADD COLUMN colorKey TEXT")
        db.execSQL("ALTER TABLE book ADD COLUMN description TEXT")
        db.execSQL("CREATE TABLE IF NOT EXISTS `book_log` (`bookId` INTEGER NOT NULL, `date` TEXT NOT NULL, `pages` INTEGER NOT NULL, PRIMARY KEY(`bookId`, `date`), FOREIGN KEY(`bookId`) REFERENCES `book`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        db.execSQL("CREATE TABLE IF NOT EXISTS `day_note` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `ownerType` TEXT NOT NULL, `ownerId` INTEGER NOT NULL, `date` TEXT NOT NULL, `text` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_day_note_ownerType_ownerId_date` ON `day_note` (`ownerType`, `ownerId`, `date`)")
    }
}

/** v7: the Notes mini-app (folders, notes, settings). Adds tables only. */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `notes_folder` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `parentId` INTEGER, `name` TEXT NOT NULL, `iconKey` TEXT, `colorKey` TEXT, `sortBy` TEXT, `sortDescending` INTEGER, `createdAt` INTEGER NOT NULL, `deletedAt` INTEGER)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_folder_parentId` ON `notes_folder` (`parentId`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `notes_note` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `folderId` INTEGER, `quick` INTEGER NOT NULL, `title` TEXT NOT NULL, `preview` TEXT NOT NULL, `plain` TEXT NOT NULL, `body` TEXT NOT NULL, `thumb` TEXT, `files` TEXT NOT NULL, `pinned` INTEGER NOT NULL, `locked` INTEGER NOT NULL, `sealed` TEXT, `createdAt` INTEGER NOT NULL, `editedAt` INTEGER NOT NULL, `deletedAt` INTEGER, `deletedWithFolder` INTEGER, `background` TEXT, `readOnly` INTEGER NOT NULL, `math` TEXT)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_note_folderId` ON `notes_note` (`folderId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_note_deletedAt` ON `notes_note` (`deletedAt`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `notes_settings` (`id` INTEGER NOT NULL, `startWith` TEXT NOT NULL, `sortBy` TEXT NOT NULL, `sortDescending` INTEGER NOT NULL, `sortChecked` INTEGER NOT NULL, `mathMode` TEXT NOT NULL, `serif` INTEGER NOT NULL, `textScale` REAL NOT NULL, `lockSalt` TEXT, `lockCheck` TEXT, `lockTimeoutSec` INTEGER NOT NULL, PRIMARY KEY(`id`))")
    }
}

/** v8: "Track as a habit". Every task so far stays tracked, so the Habits tab doesn't change on upgrade. */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE activity ADD COLUMN trackHabit INTEGER NOT NULL DEFAULT 1")
    }
}

/** v9: the Alarm mini-app (alarms, saved codes). Adds tables only. */
val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `alarm` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `enabled` INTEGER NOT NULL, `minuteOfDay` INTEGER, `anchor` TEXT, `offsetMin` INTEGER NOT NULL, `days` INTEGER NOT NULL, `label` TEXT NOT NULL, `sound` TEXT NOT NULL, `snooze` INTEGER NOT NULL, `snoozeMin` INTEGER NOT NULL, `snoozeLimit` INTEGER NOT NULL, `hard` INTEGER NOT NULL, `tasks` TEXT NOT NULL, `checkMin` INTEGER NOT NULL, `wayOut` INTEGER NOT NULL, `volume` INTEGER NOT NULL, `riseSec` INTEGER NOT NULL, `vibrate` INTEGER NOT NULL, `since` INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `alarm_code` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `value` TEXT NOT NULL)")
    }
}

/** The schema version. Bump it with a new MIGRATION_x_y in [ALL_MIGRATIONS] and a case in MigrationTest. */
const val DB_VERSION = 9

/**
 * Every migration, oldest first. DataModule registers exactly this list; MigrationRegistrationTest checks that it
 * holds every MIGRATION_x_y above and chains 1 → latest. Add a new migration here.
 */
val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)

@Database(
    entities = [
        ActivityEntity::class, OccurrenceOverrideEntity::class, PrayerLogEntity::class, BookEntity::class,
        // Mini-apps (schema v4): each keeps its own tables and DAO.
        QazoProfileEntity::class, QazoCounterEntity::class, QazoLogEntity::class, QazoPeriodEntity::class, QazoReminderEntity::class,
        FocusSettingsEntity::class, FocusStateEntity::class, FocusSessionEntity::class,
        BookLogEntity::class, NoteEntity::class,
        // Notes mini-app (schema v7).
        NotesFolderEntity::class, NotesNoteEntity::class, NotesSettingsEntity::class,
        // Alarm mini-app (schema v9).
        AlarmEntity::class, AlarmCode::class,
    ],
    version = DB_VERSION,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class MindfulDatabase : RoomDatabase() {
    abstract fun activityDao(): ActivityDao
    abstract fun overrideDao(): OverrideDao
    abstract fun prayerLogDao(): PrayerLogDao
    abstract fun bookDao(): BookDao
    abstract fun qazoDao(): QazoDao
    abstract fun focusDao(): FocusDao
    abstract fun noteDao(): NoteDao
    abstract fun notesDao(): NotesDao
    abstract fun alarmDao(): AlarmDao
}
