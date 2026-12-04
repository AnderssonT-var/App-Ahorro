package com.tovel.ahorro.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [GoalEntity::class, CellEntity::class, DepositEntity::class, ScheduleEntity::class],
    version = AhorroDatabase.VERSION,
    exportSchema = true,
)
abstract class AhorroDatabase : RoomDatabase() {
    abstract fun goalDao(): GoalDao
    abstract fun cellDao(): CellDao
    abstract fun depositDao(): DepositDao
    abstract fun scheduleDao(): ScheduleDao

    companion object {
        const val VERSION = 2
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

val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2)
