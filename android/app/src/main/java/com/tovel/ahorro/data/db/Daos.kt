package com.tovel.ahorro.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GoalDao {
    @Query(
        """
        SELECT g.*,
            (SELECT COALESCE(SUM(d.amount_cents), 0) FROM deposits d WHERE d.goal_id = g.id) AS saved_cents,
            (SELECT COUNT(*) FROM cells c WHERE c.goal_id = g.id) AS total_cells,
            (SELECT COUNT(*) FROM deposits d WHERE d.goal_id = g.id AND d.cell_id IS NOT NULL) AS checked_cells,
            (SELECT c.amount_cents FROM cells c WHERE c.goal_id = g.id
                AND NOT EXISTS (SELECT 1 FROM deposits d WHERE d.cell_id = c.id)
                ORDER BY c.position LIMIT 1) AS next_cell_cents
        FROM goals g
        ORDER BY g.archived ASC, g.updated_at DESC
        """,
    )
    fun observeSummaries(): Flow<List<GoalSummaryRow>>

    @Transaction
    @Query("SELECT * FROM goals WHERE id = :id")
    fun observeGoal(id: Long): Flow<GoalWithRelations?>

    @Transaction
    @Query("SELECT * FROM goals WHERE id = :id")
    suspend fun getGoal(id: Long): GoalWithRelations?

    @Transaction
    @Query("SELECT * FROM goals ORDER BY archived ASC, updated_at DESC")
    suspend fun getAll(): List<GoalWithRelations>

    @Transaction
    @Query("SELECT * FROM goals ORDER BY archived ASC, updated_at DESC")
    fun observeAll(): Flow<List<GoalWithRelations>>

    @Query("SELECT COUNT(*) FROM goals WHERE archived = 0")
    suspend fun countActive(): Int

    @Query("SELECT COUNT(*) FROM goals WHERE archived = 0")
    fun observeActiveCount(): Flow<Int>

    @Query("SELECT MIN(created_at) FROM goals WHERE archived = 0")
    suspend fun firstActiveCreatedAt(): Long?

    @Insert
    suspend fun insert(goal: GoalEntity): Long

    @Update
    suspend fun update(goal: GoalEntity)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM goals")
    suspend fun deleteAll()

    @Query("UPDATE goals SET updated_at = :now WHERE id = :id")
    suspend fun touch(id: Long, now: Long)

    @Query("UPDATE goals SET milestones_seen = milestones_seen | :mask WHERE id = :id")
    suspend fun markMilestonesSeen(id: Long, mask: Int)

    @Query("SELECT cover_path FROM goals WHERE cover_path IS NOT NULL")
    suspend fun allCoverPaths(): List<String>
}

@Dao
interface CellDao {
    @Insert
    suspend fun insertAll(cells: List<CellEntity>): List<Long>

    @Query("SELECT * FROM cells WHERE goal_id = :goalId ORDER BY position")
    suspend fun forGoal(goalId: Long): List<CellEntity>

    @Query("SELECT * FROM cells WHERE id = :id")
    suspend fun get(id: Long): CellEntity?

    @Query("UPDATE cells SET amount_cents = :amount WHERE id = :id")
    suspend fun updateAmount(id: Long, amount: Long)

    @Query("DELETE FROM cells WHERE id IN (:ids)")
    suspend fun deleteIds(ids: List<Long>)

    @Query("SELECT COALESCE(MAX(position), -1) FROM cells WHERE goal_id = :goalId")
    suspend fun maxPosition(goalId: Long): Int

    @Query(
        """
        SELECT c.* FROM cells c WHERE c.goal_id = :goalId
        AND NOT EXISTS (SELECT 1 FROM deposits d WHERE d.cell_id = c.id)
        ORDER BY c.position LIMIT 1
        """,
    )
    suspend fun nextPending(goalId: Long): CellEntity?
}

@Dao
interface DepositDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(deposit: DepositEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(deposit: DepositEntity): Long

    @Update
    suspend fun update(deposit: DepositEntity)

    @Delete
    suspend fun delete(deposit: DepositEntity)

    @Query("SELECT * FROM deposits WHERE id = :id")
    suspend fun get(id: Long): DepositEntity?

    @Query("SELECT * FROM deposits WHERE cell_id = :cellId")
    suspend fun forCell(cellId: Long): DepositEntity?

    @Query("SELECT MAX(d.epoch_day) FROM deposits d JOIN goals g ON g.id = d.goal_id WHERE g.archived = 0 AND d.amount_cents > 0")
    suspend fun lastActiveDepositDay(): Long?

    @Query("SELECT COALESCE(SUM(amount_cents), 0) FROM deposits WHERE goal_id = :goalId")
    suspend fun savedFor(goalId: Long): Long
}

@Dao
interface ReminderDao {
    @Insert
    suspend fun insert(reminder: ReminderEntity): Long

    @Query("UPDATE reminders SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT r.* FROM reminders r JOIN goals g ON g.id = r.goal_id WHERE r.enabled = 1 AND g.archived = 0")
    suspend fun activeEnabled(): List<ReminderEntity>

    @Query("SELECT COUNT(*) FROM reminders WHERE goal_id = :goalId")
    suspend fun countFor(goalId: Long): Int
}

@Dao
interface ScheduleDao {
    @Insert
    suspend fun insert(schedule: ScheduleEntity): Long

    @Update
    suspend fun update(schedule: ScheduleEntity)

    @Query("DELETE FROM schedules WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM schedules WHERE id = :id")
    suspend fun get(id: Long): ScheduleEntity?

    @Query("SELECT s.* FROM schedules s JOIN goals g ON g.id = s.goal_id WHERE s.enabled = 1 AND g.archived = 0")
    suspend fun activeEnabled(): List<ScheduleEntity>

    @Query("UPDATE schedules SET processed_count = :count WHERE id = :id")
    suspend fun setProcessed(id: Long, count: Int)
}
