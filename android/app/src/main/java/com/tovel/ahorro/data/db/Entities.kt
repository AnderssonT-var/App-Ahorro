package com.tovel.ahorro.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.tovel.ahorro.domain.DepositType
import com.tovel.ahorro.domain.Frequency
import com.tovel.ahorro.domain.GoalTemplate
import com.tovel.ahorro.domain.TableStyle

@Entity(tableName = "goals", indices = [Index("archived")])
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    @ColumnInfo(name = "target_cents") val targetCents: Long,
    val style: TableStyle,
    val template: GoalTemplate,
    val theme: String,
    val icon: String,
    @ColumnInfo(name = "cover_path") val coverPath: String?,
    val motivation: String?,
    @ColumnInfo(name = "deadline_epoch_day") val deadlineEpochDay: Long?,
    val archived: Boolean,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "milestones_seen", defaultValue = "0") val milestonesSeen: Int = 0,
    @ColumnInfo(defaultValue = "other") val category: String = "other",
)

@Entity(
    tableName = "cells",
    foreignKeys = [
        ForeignKey(
            entity = GoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goal_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("goal_id")],
)
data class CellEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "goal_id") val goalId: Long,
    val position: Int,
    @ColumnInfo(name = "amount_cents") val amountCents: Long,
)

@Entity(
    tableName = "schedules",
    foreignKeys = [
        ForeignKey(
            entity = GoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goal_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("goal_id")],
)
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "goal_id") val goalId: Long,
    @ColumnInfo(name = "amount_cents") val amountCents: Long,
    val frequency: Frequency,
    @ColumnInfo(name = "start_epoch_day") val startEpochDay: Long,
    @ColumnInfo(name = "processed_count") val processedCount: Int,
    val enabled: Boolean,
    val note: String? = null,
)

@Entity(
    tableName = "deposits",
    foreignKeys = [
        ForeignKey(entity = GoalEntity::class, parentColumns = ["id"], childColumns = ["goal_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = CellEntity::class, parentColumns = ["id"], childColumns = ["cell_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = ScheduleEntity::class, parentColumns = ["id"], childColumns = ["schedule_id"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [
        Index("goal_id"),
        Index("epoch_day"),
        Index(value = ["cell_id"], unique = true),
        Index(value = ["schedule_id", "occurrence_index"], unique = true),
    ],
)
data class DepositEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "goal_id") val goalId: Long,
    @ColumnInfo(name = "amount_cents") val amountCents: Long,
    val type: DepositType,
    @ColumnInfo(name = "epoch_day") val epochDay: Long,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    val note: String?,
    @ColumnInfo(name = "cell_id") val cellId: Long?,
    @ColumnInfo(name = "schedule_id") val scheduleId: Long?,
    @ColumnInfo(name = "occurrence_index") val occurrenceIndex: Int?,
)

@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(entity = GoalEntity::class, parentColumns = ["id"], childColumns = ["goal_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("goal_id")],
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "goal_id") val goalId: Long,
    @ColumnInfo(name = "days_mask") val daysMask: Int,
    @ColumnInfo(name = "minute_of_day") val minuteOfDay: Int,
    val enabled: Boolean,
)

data class GoalWithRelations(
    @Embedded val goal: GoalEntity,
    @Relation(parentColumn = "id", entityColumn = "goal_id") val cells: List<CellEntity>,
    @Relation(parentColumn = "id", entityColumn = "goal_id") val deposits: List<DepositEntity>,
    @Relation(parentColumn = "id", entityColumn = "goal_id") val schedules: List<ScheduleEntity>,
    @Relation(parentColumn = "id", entityColumn = "goal_id") val reminders: List<ReminderEntity> = emptyList(),
)

data class GoalSummaryRow(
    @Embedded val goal: GoalEntity,
    @ColumnInfo(name = "saved_cents") val savedCents: Long,
    @ColumnInfo(name = "total_cells") val totalCells: Int,
    @ColumnInfo(name = "checked_cells") val checkedCells: Int,
    @ColumnInfo(name = "next_cell_cents") val nextCellCents: Long?,
)
