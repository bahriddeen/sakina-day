package uz.sakina.data.db

import android.content.Context
import androidx.room.migration.Migration
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.di.DataModule

/**
 * Every migration must reach the database the app actually opens. MigrationTest passes migrations to Room by
 * hand, so it can't notice one that was written and tested but never added to [DataModule]: the app would then
 * fail to open the database for everyone updating from an older version.
 */
@RunWith(AndroidJUnit4::class)
class MigrationRegistrationTest {
    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), MindfulDatabase::class.java)

    private val latest = DB_VERSION

    @Test fun theAppsOwnDatabaseOpensAVersionOneFileAndKeepsItsData(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase("mindful.db")
        helper.createDatabase("mindful.db", 1).use { db ->
            db.execSQL(
                "INSERT INTO activity (id, title, category, anchorPrayer, fixedMinuteOfDay, durationMin, ruleJson, startDate, endDate, sortOrder, createdAt, archived) " +
                    "VALUES (1, 'Gym', 'PHYSICAL', 'ISHA', NULL, 90, '{\"type\":\"daily\"}', '2026-10-01', NULL, 0, 0, 0)",
            )
        }
        // The same builder the app uses: a step missing from its migrations makes this throw.
        val db = DataModule.database(context)
        try {
            assertThat(db.activityDao().getAll().map { it.title }).containsExactly("Gym")
            assertThat(db.openHelper.readableDatabase.version).isEqualTo(latest)
        } finally {
            db.close()
            context.deleteDatabase("mindful.db")
        }
    }

    @Test fun everyMigrationIsInTheListAndTheyChainFromVersionOneToTheLatest() {
        // Every top-level MIGRATION_x_y in MindfulDatabase.kt.
        val declared = Class.forName("uz.sakina.data.db.MindfulDatabaseKt").declaredFields
            .filter { Migration::class.java.isAssignableFrom(it.type) }
            .map { f -> f.isAccessible = true; f.get(null) as Migration }
        assertThat(declared).isNotEmpty()
        assertThat(ALL_MIGRATIONS.toList()).containsExactlyElementsIn(declared)

        val steps = ALL_MIGRATIONS.map { it.startVersion to it.endVersion }.sortedBy { it.first }
        assertThat(steps).containsExactlyElementsIn((1 until latest).map { it to it + 1 }).inOrder()
    }

    @Test fun everyVersionHasItsExportedSchema() {
        val dir = listOf(File("schemas/uz.sakina.data.db.MindfulDatabase"), File("app/schemas/uz.sakina.data.db.MindfulDatabase")).first { it.exists() }
        for (v in 1..latest) assertThat(File(dir, "$v.json").exists()).isTrue()
    }
}
