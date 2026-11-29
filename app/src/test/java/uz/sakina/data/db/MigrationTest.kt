package uz.sakina.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Upgrading the database must keep existing data. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), MindfulDatabase::class.java)

    @Test fun v1ToV2KeepsOverridesAndAddsDoneMinutes() {
        helper.createDatabase("m.db", 1).use { db ->
            db.execSQL(
                "INSERT INTO activity (id, title, category, anchorPrayer, fixedMinuteOfDay, durationMin, ruleJson, startDate, endDate, sortOrder, createdAt, archived) " +
                    "VALUES (1, 'Gym', 'PHYSICAL', 'ISHA', NULL, 90, '{\"type\":\"daily\"}', '2026-10-01', NULL, 0, 0, 0)",
            )
            db.execSQL("INSERT INTO occurrence_override (activityId, date, status, doneAt, movedToDate, sortOrderOverride) VALUES (1, '2026-10-12', 'DONE', 0, NULL, NULL)")
        }
        val db = helper.runMigrationsAndValidate("m.db", 2, true, MIGRATION_1_2)
        db.query("SELECT status, doneMinutes FROM occurrence_override").use { c ->
            assertThat(c.moveToFirst()).isTrue()
            assertThat(c.getString(0)).isEqualTo("DONE")
            assertThat(c.isNull(1)).isTrue() // old sessions fall back to the activity's duration
        }
    }

    @Test fun v1ToV3KeepsActivitiesAsTheirOwnHabit() {
        helper.createDatabase("m3.db", 1).use { db ->
            db.execSQL(
                "INSERT INTO activity (id, title, category, anchorPrayer, fixedMinuteOfDay, durationMin, ruleJson, startDate, endDate, sortOrder, createdAt, archived) " +
                    "VALUES (1, 'Gym', 'PHYSICAL', 'ISHA', NULL, 90, '{\"type\":\"daily\"}', '2026-10-01', NULL, 0, 0, 0)",
            )
        }
        val db = helper.runMigrationsAndValidate("m3.db", 3, true, MIGRATION_1_2, MIGRATION_2_3)
        db.query("SELECT title, seriesId FROM activity").use { c ->
            assertThat(c.moveToFirst()).isTrue()
            assertThat(c.getString(0)).isEqualTo("Gym")
            assertThat(c.isNull(1)).isTrue()
        }
    }

    @Test fun v3ToV4AddsMiniAppTablesAndKeepsEverything() {
        helper.createDatabase("m4.db", 3).use { db ->
            db.execSQL(
                "INSERT INTO activity (id, title, category, anchorPrayer, fixedMinuteOfDay, durationMin, ruleJson, startDate, endDate, sortOrder, createdAt, archived, seriesId) " +
                    "VALUES (1, 'Gym', 'PHYSICAL', 'ISHA', NULL, 90, '{\"type\":\"daily\"}', '2026-10-01', NULL, 0, 0, 0, NULL)",
            )
            db.execSQL("INSERT INTO book (title, totalPages, currentPage, startedAt, finishedAt) VALUES ('Riyad', 500, 120, 0, NULL)")
        }
        val db = helper.runMigrationsAndValidate("m4.db", 4, true, MIGRATION_3_4)
        db.query("SELECT COUNT(*) FROM activity").use { c -> c.moveToFirst(); assertThat(c.getInt(0)).isEqualTo(1) }
        db.query("SELECT currentPage FROM book").use { c -> c.moveToFirst(); assertThat(c.getInt(0)).isEqualTo(120) }
        db.execSQL("INSERT INTO qazo_counter (prayer, baseline) VALUES ('FAJR', 10)")
        db.execSQL("INSERT INTO focus_session (mode, startedAt, endedAt, plannedMs, focusedMs, completed, label) VALUES ('FOCUS', 0, 1500000, 1500000, 1500000, 1, NULL)")
    }

    @Test fun v4ToV5AddsHabitOrderAndKeepsActivities() {
        helper.createDatabase("m5.db", 4).use { db ->
            db.execSQL(
                "INSERT INTO activity (id, title, category, anchorPrayer, fixedMinuteOfDay, durationMin, ruleJson, startDate, endDate, sortOrder, createdAt, archived, seriesId) " +
                    "VALUES (1, 'Gym', 'PHYSICAL', 'ISHA', NULL, 90, '{\"type\":\"daily\"}', '2026-10-01', NULL, 0, 0, 0, NULL)",
            )
        }
        val db = helper.runMigrationsAndValidate("m5.db", 5, true, MIGRATION_4_5)
        db.query("SELECT title, habitOrder FROM activity").use { c ->
            assertThat(c.moveToFirst()).isTrue()
            assertThat(c.getString(0)).isEqualTo("Gym")
            assertThat(c.isNull(1)).isTrue()
        }
    }

    @Test fun v5ToV6KeepsHabitsAndBooksAsTheyWere() {
        helper.createDatabase("m6.db", 5).use { db ->
            db.execSQL(
                "INSERT INTO activity (id, title, category, anchorPrayer, fixedMinuteOfDay, durationMin, ruleJson, startDate, endDate, sortOrder, createdAt, archived, seriesId, habitOrder) " +
                    "VALUES (1, 'Gym', 'PHYSICAL', 'ISHA', NULL, 90, '{\"type\":\"daily\"}', '2026-10-01', NULL, 0, 0, 0, NULL, 2)",
            )
            db.execSQL("INSERT INTO book (id, title, totalPages, currentPage, startedAt, finishedAt) VALUES (1, 'Riyad', 500, 120, 0, NULL)")
        }
        val db = helper.runMigrationsAndValidate("m6.db", 6, true, MIGRATION_5_6)
        db.query("SELECT kind, iconKey, habitOrder FROM activity").use { c ->
            assertThat(c.moveToFirst()).isTrue()
            assertThat(c.getString(0)).isEqualTo("BUILD") // existing habits are "build" habits
            assertThat(c.isNull(1)).isTrue()
            assertThat(c.getInt(2)).isEqualTo(2)
        }
        db.query("SELECT currentPage, colorKey FROM book").use { c -> c.moveToFirst(); assertThat(c.getInt(0)).isEqualTo(120); assertThat(c.isNull(1)).isTrue() }
        db.execSQL("INSERT INTO book_log (bookId, date, pages) VALUES (1, '2026-10-13', 12)")
        db.execSQL("INSERT INTO day_note (ownerType, ownerId, date, text, createdAt) VALUES ('BOOK', 1, '2026-10-13', 'Chapter on patience', 0)")
    }

    @Test fun v6ToV7AddsNotesTablesAndKeepsEverything() {
        helper.createDatabase("m7.db", 6).use { db ->
            db.execSQL("INSERT INTO book (id, title, totalPages, currentPage, startedAt, finishedAt) VALUES (1, 'Riyad', 500, 120, 0, NULL)")
            db.execSQL("INSERT INTO day_note (ownerType, ownerId, date, text, createdAt) VALUES ('BOOK', 1, '2026-10-13', 'Chapter on patience', 0)")
        }
        val db = helper.runMigrationsAndValidate("m7.db", 7, true, MIGRATION_6_7)
        db.query("SELECT text FROM day_note").use { c -> c.moveToFirst(); assertThat(c.getString(0)).isEqualTo("Chapter on patience") }
        db.execSQL("INSERT INTO notes_folder (name, createdAt) VALUES ('Ideas', 0)")
        db.execSQL("INSERT INTO notes_note (folderId, quick, title, preview, plain, body, files, pinned, locked, createdAt, editedAt, readOnly) VALUES (1, 0, 'Plan', '', '', '', '', 0, 0, 0, 0, 0)")
        db.query("SELECT COUNT(*) FROM notes_note").use { c -> c.moveToFirst(); assertThat(c.getInt(0)).isEqualTo(1) }
    }

    @Test fun v7ToV8KeepsEveryTaskTrackedAsAHabit() {
        helper.createDatabase("m8.db", 7).use { db ->
            db.execSQL(
                "INSERT INTO activity (id, title, category, anchorPrayer, fixedMinuteOfDay, durationMin, ruleJson, startDate, endDate, sortOrder, createdAt, archived, seriesId, habitOrder, kind, iconKey, colorKey, description, streakGoal) " +
                    "VALUES (1, 'Gym', 'PHYSICAL', 'ISHA', NULL, 90, '{\"type\":\"daily\"}', '2026-10-01', NULL, 0, 0, 0, NULL, 2, 'BUILD', 'material:gym', 'orange', NULL, 30)",
            )
        }
        val db = helper.runMigrationsAndValidate("m8.db", 8, true, MIGRATION_7_8)
        db.query("SELECT trackHabit, iconKey, streakGoal FROM activity").use { c ->
            assertThat(c.moveToFirst()).isTrue()
            assertThat(c.getInt(0)).isEqualTo(1) // still on the Habits tab
            assertThat(c.getString(1)).isEqualTo("material:gym")
            assertThat(c.getInt(2)).isEqualTo(30)
        }
    }

    @Test fun v8ToV9AddsTheAlarmTablesAndKeepsNotes() {
        helper.createDatabase("m9.db", 8).use { db ->
            db.execSQL("INSERT INTO notes_folder (name, createdAt) VALUES ('Ideas', 0)")
        }
        val db = helper.runMigrationsAndValidate("m9.db", 9, true, MIGRATION_8_9)
        db.query("SELECT name FROM notes_folder").use { c -> c.moveToFirst(); assertThat(c.getString(0)).isEqualTo("Ideas") }
        db.execSQL("INSERT INTO alarm_code (name, value) VALUES ('Soap', '4780000000014')")
        db.query("SELECT COUNT(*) FROM alarm").use { c -> c.moveToFirst(); assertThat(c.getInt(0)).isEqualTo(0) }
    }
}
