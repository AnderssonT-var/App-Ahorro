package com.tovel.ahorro.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.tovel.ahorro.data.db.ALL_MIGRATIONS
import com.tovel.ahorro.data.db.AhorroDatabase
import com.tovel.ahorro.data.db.MIGRATION_1_2
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class MigrationTest {
    private val dbName = "migracion-test.db"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AhorroDatabase::class.java)

    @Test
    fun migrate1To2_keepsData_andAddsColumns() {
        helper.createDatabase(dbName, 1).apply {
            execSQL(
                """INSERT INTO goals (id, name, target_cents, style, template, theme, icon, cover_path, motivation,
                   deadline_epoch_day, archived, created_at, updated_at)
                   VALUES (1, 'Viaje', 137800, 'SEQUENTIAL', 'WEEKS_52', 'sage', 'flight', NULL, 'Playa', NULL, 0, 1, 1)""",
            )
            execSQL("INSERT INTO cells (id, goal_id, position, amount_cents) VALUES (1, 1, 0, 100)")
            execSQL(
                """INSERT INTO schedules (id, goal_id, amount_cents, frequency, start_epoch_day, processed_count, enabled)
                   VALUES (1, 1, 2000, 'WEEKLY', 20000, 2, 1)""",
            )
            execSQL(
                """INSERT INTO deposits (id, goal_id, amount_cents, type, epoch_day, created_at, note, cell_id, schedule_id, occurrence_index)
                   VALUES (1, 1, 100, 'CELL', 20000, 1, NULL, 1, NULL, NULL)""",
            )
            close()
        }
        val db = helper.runMigrationsAndValidate(dbName, 2, true, MIGRATION_1_2)
        db.query("SELECT milestones_seen FROM goals WHERE id = 1").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
        }
        db.query("SELECT note FROM schedules WHERE id = 1").use {
            it.moveToFirst()
            assertNull(it.getString(0))
        }
        db.close()
    }

    @Test
    fun migrate2To3_addsCategoryAndRemindersTable() {
        helper.createDatabase(dbName, 2).apply {
            execSQL(
                """INSERT INTO goals (id, name, target_cents, style, template, theme, icon, cover_path, motivation,
                   deadline_epoch_day, archived, created_at, updated_at, milestones_seen)
                   VALUES (1, 'Viaje', 137800, 'SEQUENTIAL', 'WEEKS_52', 'sage', 'flight', NULL, NULL, NULL, 0, 1, 1, 0)""",
            )
            close()
        }
        val db = helper.runMigrationsAndValidate(dbName, 3, true, com.tovel.ahorro.data.db.MIGRATION_2_3)
        db.query("SELECT category FROM goals WHERE id = 1").use {
            it.moveToFirst()
            assertEquals("other", it.getString(0))
        }
        db.execSQL("INSERT INTO reminders (goal_id, days_mask, minute_of_day, enabled) VALUES (1, 21, 1200, 1)")
        db.query("SELECT COUNT(*) FROM reminders").use {
            it.moveToFirst()
            assertEquals(1, it.getInt(0))
        }
        db.close()
    }

    @Test
    fun migratedDatabase_opensWithRoom_andMapsToDomain() {
        helper.createDatabase(dbName, 1).apply {
            execSQL(
                """INSERT INTO goals (id, name, target_cents, style, template, theme, icon, cover_path, motivation,
                   deadline_epoch_day, archived, created_at, updated_at)
                   VALUES (7, 'Moto', 50000, 'PATTERN', 'FREE', 'ocean', 'two_wheeler', NULL, NULL, NULL, 0, 1, 1)""",
            )
            execSQL("INSERT INTO cells (id, goal_id, position, amount_cents) VALUES (1, 7, 0, 50000)")
            close()
        }
        val room = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), AhorroDatabase::class.java, dbName)
            .addMigrations(*ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()
        val goal = runBlocking { room.goalDao().getGoal(7)!!.toDomain() }
        assertEquals("Moto", goal.name)
        assertEquals(50_000L, goal.targetCents)
        assertEquals(0, goal.milestonesSeen)
        room.close()
    }
}
