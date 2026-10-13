package so.mindful.data.db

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
}
