package com.tovel.ahorro.data

import com.tovel.ahorro.data.db.CellEntity
import com.tovel.ahorro.data.db.DepositEntity
import com.tovel.ahorro.data.db.GoalEntity
import com.tovel.ahorro.data.db.GoalSummaryRow
import com.tovel.ahorro.data.db.GoalWithRelations
import com.tovel.ahorro.data.db.ScheduleEntity
import com.tovel.ahorro.domain.Cell
import com.tovel.ahorro.domain.Deposit
import com.tovel.ahorro.domain.Goal
import com.tovel.ahorro.domain.GoalIcon
import com.tovel.ahorro.domain.GoalSummary
import com.tovel.ahorro.domain.GoalTheme
import com.tovel.ahorro.domain.Schedule
import java.time.Instant
import java.time.LocalDate

fun GoalEntity.resolvedTheme(): GoalTheme = GoalTheme.fromKey(theme)
fun GoalEntity.resolvedIcon(): GoalIcon = GoalIcon.fromKey(icon) ?: resolvedTheme().defaultIcon

fun GoalWithRelations.toDomain(): Goal {
    val depositByCell = deposits.filter { it.cellId != null }.associateBy { it.cellId }
    return Goal(
        id = goal.id,
        name = goal.name,
        targetCents = goal.targetCents,
        style = goal.style,
        template = goal.template,
        theme = goal.resolvedTheme(),
        icon = goal.resolvedIcon(),
        coverPath = goal.coverPath,
        motivation = goal.motivation,
        deadline = goal.deadlineEpochDay?.let { LocalDate.ofEpochDay(it) },
        archived = goal.archived,
        createdAt = Instant.ofEpochMilli(goal.createdAt),
        updatedAt = Instant.ofEpochMilli(goal.updatedAt),
        milestonesSeen = goal.milestonesSeen,
        category = com.tovel.ahorro.domain.GoalCategory.fromKey(goal.category),
        cells = cells.sortedBy { it.position }.map { it.toDomain(depositByCell[it.id]?.id) },
        deposits = deposits.map { it.toDomain() }.sortedWith(compareByDescending<Deposit> { it.date }.thenByDescending { it.createdAt }),
        schedules = schedules.map { it.toDomain() },
        reminders = reminders.map { it.toDomain() }.sortedBy { it.minuteOfDay },
    )
}

fun com.tovel.ahorro.data.db.ReminderEntity.toDomain() = com.tovel.ahorro.domain.GoalReminder(id, goalId, daysMask, minuteOfDay, enabled)

fun CellEntity.toDomain(depositId: Long?) = Cell(id, position, amountCents, depositId)

fun DepositEntity.toDomain() = Deposit(
    id = id,
    goalId = goalId,
    amountCents = amountCents,
    type = type,
    date = LocalDate.ofEpochDay(epochDay),
    createdAt = Instant.ofEpochMilli(createdAt),
    note = note,
    cellId = cellId,
    scheduleId = scheduleId,
)

fun ScheduleEntity.toDomain() = Schedule(
    id = id,
    goalId = goalId,
    amountCents = amountCents,
    frequency = frequency,
    startDate = LocalDate.ofEpochDay(startEpochDay),
    processedCount = processedCount,
    enabled = enabled,
    note = note,
)

fun GoalSummaryRow.toDomain() = GoalSummary(
    id = goal.id,
    name = goal.name,
    targetCents = goal.targetCents,
    savedCents = savedCents,
    theme = goal.resolvedTheme(),
    icon = goal.resolvedIcon(),
    coverPath = goal.coverPath,
    archived = goal.archived,
    totalCells = totalCells,
    checkedCells = checkedCells,
    nextCellCents = nextCellCents,
    updatedAt = Instant.ofEpochMilli(goal.updatedAt),
    category = com.tovel.ahorro.domain.GoalCategory.fromKey(goal.category),
)
