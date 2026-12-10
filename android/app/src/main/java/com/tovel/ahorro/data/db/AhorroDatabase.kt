package com.tovel.ahorro.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [GoalEntity::class, CellEntity::class, DepositEntity::class, ScheduleEntity::class, ReminderEntity::class],
    version = AhorroDatabase.VERSION,
    exportSchema = true,
)
abstract class AhorroDatabase : RoomDatabase() {
    abstract fun goalDao(): GoalDao
    abstract fun cellDao(): CellDao
    abstract fun depositDao(): DepositDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun reminderDao(): ReminderDao

    companion object {
        const val VERSION = 3
        const val NAME = "ahorro.db"
    }
}

/** v1 → v2: hitos ya vistos por meta y nota en los depósitos programados. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE goals ADD COLUMN milestones_seen INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE schedules ADD COLUMN note TEXT")
    }
}

/** v2 → v3: categoría de cada meta y recordatorios por meta (días y hora). */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE goals ADD COLUMN category TEXT NOT NULL DEFAULT 'other'")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `reminders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `goal_id` INTEGER NOT NULL, " +
                "`days_mask` INTEGER NOT NULL, `minute_of_day` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, " +
                "FOREIGN KEY(`goal_id`) REFERENCES `goals`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminders_goal_id` ON `reminders` (`goal_id`)")
    }
}

val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
