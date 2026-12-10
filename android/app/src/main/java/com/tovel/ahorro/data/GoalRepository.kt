package com.tovel.ahorro.data

import androidx.room.withTransaction
import com.tovel.ahorro.core.TimeProvider
import com.tovel.ahorro.core.WidgetUpdater
import com.tovel.ahorro.data.covers.CoverStore
import com.tovel.ahorro.data.db.AhorroDatabase
import com.tovel.ahorro.data.db.CellEntity
import com.tovel.ahorro.data.db.DepositEntity
import com.tovel.ahorro.data.db.GoalEntity
import com.tovel.ahorro.data.db.ReminderEntity
import com.tovel.ahorro.data.db.ScheduleEntity
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.Deposit
import com.tovel.ahorro.domain.DepositType
import com.tovel.ahorro.domain.Frequency
import com.tovel.ahorro.domain.Goal
import com.tovel.ahorro.domain.GoalCategory
import com.tovel.ahorro.domain.GoalIcon
import com.tovel.ahorro.domain.GoalReminder
import com.tovel.ahorro.domain.GoalSummary
import com.tovel.ahorro.domain.GoalTemplate
import com.tovel.ahorro.domain.GoalTheme
import com.tovel.ahorro.domain.MAX_AMOUNT_CENTS
import com.tovel.ahorro.domain.RecalculationResult
import com.tovel.ahorro.domain.Recalculator
import com.tovel.ahorro.domain.ScheduleCalculator
import com.tovel.ahorro.domain.TableGenerator
import com.tovel.ahorro.domain.TableStyle
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

data class GoalDraft(
    val name: String,
    val targetCents: Long,
    val style: TableStyle,
    val template: GoalTemplate,
    val cellAmounts: List<Long>,
    val theme: GoalTheme,
    val icon: GoalIcon,
    val coverPath: String?,
    val motivation: String?,
    val deadline: LocalDate?,
    val category: GoalCategory = GoalCategory.OTHER,
    /** Lo que la persona ya tenía ahorrado al crear la meta (0 = nada). */
    val initialCents: Long = 0,
)

/** Resultado de un retiro de dinero. */
sealed interface WithdrawResult {
    data class Ok(val depositId: Long) : WithdrawResult
    data class TooMuch(val availableCents: Long) : WithdrawResult
}

data class GoalAppearance(
    val name: String,
    val theme: GoalTheme,
    val icon: GoalIcon,
    val coverPath: String?,
    val motivation: String?,
    val deadline: LocalDate?,
    val category: GoalCategory? = null,
)

sealed interface ToggleResult {
    data class Checked(val depositId: Long) : ToggleResult
    data class Unchecked(val removed: Deposit) : ToggleResult
    data object NotFound : ToggleResult
}

@Singleton
class GoalRepository @Inject constructor(
    private val db: AhorroDatabase,
    private val time: TimeProvider,
    private val widget: WidgetUpdater,
    private val covers: CoverStore,
) {
    private val goals = db.goalDao()
    private val cells = db.cellDao()
    private val deposits = db.depositDao()
    private val schedules = db.scheduleDao()
    private val reminders = db.reminderDao()

    /** Todas las metas con sus depósitos (para Logros). */
    val allGoalsFlow: Flow<List<Goal>> = goals.observeAll().map { rows -> rows.map { it.toDomain() } }

    val summaries: Flow<List<GoalSummary>> = goals.observeSummaries().map { rows -> rows.map { it.toDomain() } }
    val activeGoalCount: Flow<Int> = goals.observeActiveCount().distinctUntilChanged()

    fun goal(id: Long): Flow<Goal?> = goals.observeGoal(id).map { it?.toDomain() }

    suspend fun getGoal(id: Long): Goal? = goals.getGoal(id)?.toDomain()
    suspend fun allGoals(): List<Goal> = goals.getAll().map { it.toDomain() }
    suspend fun countActive(): Int = goals.countActive()

    suspend fun createGoal(draft: GoalDraft): Long {
        require(draft.cellAmounts.isNotEmpty() && draft.cellAmounts.all { it > 0 })
        require(draft.cellAmounts.size <= TableGenerator.MAX_CELLS)
        require(draft.targetCents in 1..MAX_AMOUNT_CENTS)
        val now = time.now().toEpochMilli()
        val id = db.withTransaction {
            val goalId = goals.insert(
                GoalEntity(
                    name = draft.name.trim().take(MAX_NAME),
                    targetCents = draft.targetCents,
                    style = draft.style,
                    template = draft.template,
                    theme = draft.theme.key,
                    icon = draft.icon.key,
                    coverPath = draft.coverPath,
                    motivation = draft.motivation?.trim()?.take(MAX_MOTIVATION)?.ifBlank { null },
                    deadlineEpochDay = draft.deadline?.toEpochDay(),
                    archived = false,
                    createdAt = now,
                    updatedAt = now,
                    category = draft.category.key,
                ),
            )
            cells.insertAll(draft.cellAmounts.mapIndexed { i, amount -> CellEntity(goalId = goalId, position = i, amountCents = amount) })
            if (draft.initialCents in 1..MAX_AMOUNT_CENTS) {
                deposits.insert(newDeposit(goalId, draft.initialCents, DepositType.INITIAL, time.today(), null))
            }
            goalId
        }
        widget.requestUpdate()
        return id
    }

    suspend fun updateAppearance(goalId: Long, appearance: GoalAppearance) {
        val current = goals.getGoal(goalId)?.goal ?: return
        if (current.coverPath != appearance.coverPath) covers.delete(current.coverPath)
        goals.update(
            current.copy(
                name = appearance.name.trim().take(MAX_NAME),
                theme = appearance.theme.key,
                icon = appearance.icon.key,
                coverPath = appearance.coverPath,
                motivation = appearance.motivation?.trim()?.take(MAX_MOTIVATION)?.ifBlank { null },
                deadlineEpochDay = appearance.deadline?.toEpochDay(),
                category = appearance.category?.key ?: current.category,
                updatedAt = time.now().toEpochMilli(),
            ),
        )
        widget.requestUpdate()
    }

    /** Marca o desmarca una casilla. Desmarcar devuelve el depósito borrado para poder deshacer. */
    suspend fun toggleCell(goalId: Long, cellId: Long): ToggleResult {
        val result = db.withTransaction {
            val cell = cells.get(cellId) ?: return@withTransaction ToggleResult.NotFound
            if (cell.goalId != goalId) return@withTransaction ToggleResult.NotFound
            val existing = deposits.forCell(cellId)
            if (existing != null) {
                deposits.delete(existing)
                touch(goalId)
                ToggleResult.Unchecked(existing.toDomain())
            } else {
                val id = deposits.insert(newDeposit(goalId, cell.amountCents, DepositType.CELL, time.today(), null, cellId = cellId))
                touch(goalId)
                ToggleResult.Checked(id)
            }
        }
        widget.requestUpdate()
        return result
    }

    /** Usado por el widget: marca la siguiente casilla pendiente. */
    suspend fun markNextCell(goalId: Long): Boolean {
        val done = db.withTransaction {
            val next = cells.nextPending(goalId) ?: return@withTransaction false
            deposits.insert(newDeposit(goalId, next.amountCents, DepositType.CELL, time.today(), null, cellId = next.id))
            touch(goalId)
            true
        }
        widget.requestUpdate()
        return done
    }

    suspend fun addDeposit(goalId: Long, amountCents: Long, type: DepositType, date: LocalDate, note: String?): Long {
        require(amountCents in 1..MAX_AMOUNT_CENTS)
        require(type == DepositType.MANUAL || type == DepositType.QUICK)
        val id = db.withTransaction {
            val id = deposits.insert(newDeposit(goalId, amountCents, type, date, note?.trim()?.take(MAX_NOTE)?.ifBlank { null }))
            touch(goalId)
            id
        }
        widget.requestUpdate()
        return id
    }

    /**
     * Retira dinero de una meta: se guarda como depósito negativo. Nunca deja el ahorro
     * por debajo de cero; las casillas marcadas no se tocan.
     */
    suspend fun withdraw(goalId: Long, amountCents: Long, date: LocalDate, note: String?): WithdrawResult {
        require(amountCents in 1..MAX_AMOUNT_CENTS)
        val result = db.withTransaction {
            val available = deposits.savedFor(goalId)
            if (amountCents > available) return@withTransaction WithdrawResult.TooMuch(available.coerceAtLeast(0))
            val id = deposits.insert(
                newDeposit(
                    goalId,
                    -amountCents,
                    DepositType.WITHDRAWAL,
                    date,
                    note?.trim()?.take(MAX_NOTE)?.ifBlank {
                        null
                    },
                ),
            )
            touch(goalId)
            WithdrawResult.Ok(id)
        }
        widget.requestUpdate()
        return result
    }

    // ---------- Recordatorios por meta ----------

    suspend fun reminderCount(goalId: Long): Int = reminders.countFor(goalId)

    suspend fun addReminder(goalId: Long, daysMask: Int, minuteOfDay: Int): Long {
        require(daysMask and 0x7F != 0 && minuteOfDay in 0 until 24 * 60)
        return reminders.insert(ReminderEntity(goalId = goalId, daysMask = daysMask and 0x7F, minuteOfDay = minuteOfDay, enabled = true))
    }

    suspend fun setReminderEnabled(reminderId: Long, enabled: Boolean) = reminders.setEnabled(reminderId, enabled)

    suspend fun deleteReminder(reminderId: Long) = reminders.delete(reminderId)

    /** Recordatorios activos de metas no archivadas, con el nombre de su meta. */
    suspend fun activeReminders(): List<Pair<GoalReminder, String>> {
        val names = goals.getAll().associate { it.goal.id to it.goal.name }
        return reminders.activeEnabled().mapNotNull { r -> names[r.goalId]?.let { r.toDomain() to it } }
    }

    suspend fun updateDeposit(depositId: Long, amountCents: Long, date: LocalDate, note: String?) {
        require(amountCents in 1..MAX_AMOUNT_CENTS)
        val current = deposits.get(depositId) ?: return
        // Las casillas conservan su monto: solo se edita fecha y nota. Los retiros siguen siendo negativos.
        val amount = when (current.type) {
            DepositType.CELL -> current.amountCents
            DepositType.WITHDRAWAL -> -amountCents
            else -> amountCents
        }
        db.withTransaction {
            deposits.update(
                current.copy(
                    amountCents = amount,
                    epochDay = date.toEpochDay(),
                    note = note?.trim()?.take(MAX_NOTE)?.ifBlank {
                        null
                    },
                ),
            )
            touch(current.goalId)
        }
        widget.requestUpdate()
    }

    suspend fun deleteDeposit(depositId: Long): Deposit? {
        val current = deposits.get(depositId) ?: return null
        db.withTransaction {
            deposits.delete(current)
            touch(current.goalId)
        }
        widget.requestUpdate()
        return current.toDomain()
    }

    /** Deshacer: vuelve a insertar un depósito borrado con su misma fecha. */
    suspend fun restoreDeposit(deposit: Deposit) {
        db.withTransaction {
            if (deposit.cellId != null &&
                (cells.get(deposit.cellId) == null || deposits.forCell(deposit.cellId) != null)
            ) {
                return@withTransaction
            }
            deposits.insertIgnore(
                DepositEntity(
                    id = deposit.id,
                    goalId = deposit.goalId,
                    amountCents = deposit.amountCents,
                    type = deposit.type,
                    epochDay = deposit.date.toEpochDay(),
                    createdAt = deposit.createdAt.toEpochMilli(),
                    note = deposit.note,
                    cellId = deposit.cellId,
                    scheduleId = null,
                    occurrenceIndex = null,
                ),
            )
            touch(deposit.goalId)
        }
        widget.requestUpdate()
    }

    suspend fun recalculate(goalId: Long, newTargetCents: Long, currency: AppCurrency): RecalculationResult {
        val goal = getGoal(goalId) ?: return RecalculationResult.Invalid
        val result = Recalculator.plan(goal, newTargetCents, currency)
        if (result is RecalculationResult.Ok) {
            val plan = result.plan
            db.withTransaction {
                plan.updated.forEach { (id, amount) -> cells.updateAmount(id, amount) }
                if (plan.removedCellIds.isNotEmpty()) cells.deleteIds(plan.removedCellIds)
                if (plan.addedAmounts.isNotEmpty()) {
                    val start = cells.maxPosition(goalId) + 1
                    cells.insertAll(
                        plan.addedAmounts.mapIndexed { i, a ->
                            CellEntity(goalId = goalId, position = start + i, amountCents = a)
                        },
                    )
                }
                val entity = goals.getGoal(goalId)!!.goal
                goals.update(entity.copy(targetCents = plan.newTargetCents, updatedAt = time.now().toEpochMilli()))
            }
            widget.requestUpdate()
        }
        return result
    }

    suspend fun setArchived(goalId: Long, archived: Boolean) {
        val current = goals.getGoal(goalId)?.goal ?: return
        goals.update(current.copy(archived = archived, updatedAt = time.now().toEpochMilli()))
        widget.requestUpdate()
    }

    /** Duplica la meta: misma configuración y casillas, sin depósitos. */
    suspend fun duplicate(goalId: Long, copyName: String): Long? {
        val source = goals.getGoal(goalId) ?: return null
        val now = time.now().toEpochMilli()
        val id = db.withTransaction {
            val newId = goals.insert(
                source.goal.copy(
                    id = 0,
                    name = copyName.take(MAX_NAME),
                    coverPath = null,
                    archived = false,
                    createdAt = now,
                    updatedAt = now,
                    milestonesSeen = 0,
                ),
            )
            cells.insertAll(
                source.cells.sortedBy {
                    it.position
                }.mapIndexed { i, c -> CellEntity(goalId = newId, position = i, amountCents = c.amountCents) },
            )
            newId
        }
        widget.requestUpdate()
        return id
    }

    suspend fun delete(goalId: Long) {
        val current = goals.getGoal(goalId)?.goal ?: return
        goals.delete(goalId)
        covers.delete(current.coverPath)
        widget.requestUpdate()
    }

    suspend fun markMilestonesSeen(goalId: Long, mask: Int) = goals.markMilestonesSeen(goalId, mask)

    // ---- Depósitos programados ----

    suspend fun addSchedule(goalId: Long, amountCents: Long, frequency: Frequency, startDate: LocalDate, note: String?): Long {
        require(amountCents in 1..MAX_AMOUNT_CENTS)
        val draft = ScheduleEntity(
            goalId = goalId,
            amountCents = amountCents,
            frequency = frequency,
            startEpochDay = startDate.toEpochDay(),
            processedCount = 0,
            enabled = true,
            note = note?.trim()?.take(MAX_NOTE)?.ifBlank { null },
        )
        val first = ScheduleCalculator.firstIndexFrom(draft.toDomain(), time.today())
        return schedules.insert(draft.copy(processedCount = first))
    }

    suspend fun updateSchedule(scheduleId: Long, amountCents: Long, frequency: Frequency, startDate: LocalDate, note: String?) {
        require(amountCents in 1..MAX_AMOUNT_CENTS)
        val current = schedules.get(scheduleId) ?: return
        val updated = current.copy(
            amountCents = amountCents,
            frequency = frequency,
            startEpochDay = startDate.toEpochDay(),
            note = note?.trim()?.take(MAX_NOTE)?.ifBlank { null },
        )
        // Cambiar fecha o frecuencia reinicia el calendario sin cobrar fechas pasadas.
        val first = if (current.frequency != frequency || current.startEpochDay != updated.startEpochDay) {
            ScheduleCalculator.firstIndexFrom(updated.copy(processedCount = 0).toDomain(), time.today())
        } else {
            current.processedCount
        }
        schedules.update(updated.copy(processedCount = first))
    }

    suspend fun setScheduleEnabled(scheduleId: Long, enabled: Boolean) {
        val current = schedules.get(scheduleId) ?: return
        val processed = if (enabled && !current.enabled) {
            ScheduleCalculator.firstIndexFrom(
                current.toDomain().copy(processedCount = 0),
                time.today(),
            ).coerceAtLeast(current.processedCount)
        } else {
            current.processedCount
        }
        schedules.update(current.copy(enabled = enabled, processedCount = processed))
    }

    suspend fun deleteSchedule(scheduleId: Long) = schedules.delete(scheduleId)

    /** Registra los depósitos programados vencidos. Idempotente: nunca duplica. Devuelve cuántos creó. */
    suspend fun processSchedules(today: LocalDate = time.today()): Int {
        var created = 0
        db.withTransaction {
            for (entity in schedules.activeEnabled()) {
                val due = ScheduleCalculator.dueOccurrences(entity.toDomain(), today)
                if (due.isEmpty()) continue
                for (occurrence in due) {
                    val id = deposits.insertIgnore(
                        DepositEntity(
                            goalId = occurrence.goalId,
                            amountCents = occurrence.amountCents,
                            type = DepositType.SCHEDULED,
                            epochDay = occurrence.date.toEpochDay(),
                            createdAt = time.now().toEpochMilli(),
                            note = entity.note,
                            cellId = null,
                            scheduleId = occurrence.scheduleId,
                            occurrenceIndex = occurrence.index,
                        ),
                    )
                    if (id != -1L) created++
                }
                schedules.setProcessed(entity.id, due.last().index + 1)
                touch(entity.goalId)
            }
        }
        if (created > 0) widget.requestUpdate()
        return created
    }

    suspend fun lastActiveDepositDay(): LocalDate? = deposits.lastActiveDepositDay()?.let { LocalDate.ofEpochDay(it) }

    suspend fun firstActiveGoalDay(): LocalDate? =
        goals.firstActiveCreatedAt()?.let { java.time.Instant.ofEpochMilli(it).atZone(time.zone()).toLocalDate() }

    /** Reemplaza todos los datos por los de un respaldo (en una sola transacción). */
    suspend fun replaceAll(goalsToImport: List<ImportedGoal>) {
        val oldCovers = goals.allCoverPaths()
        db.withTransaction {
            goals.deleteAll()
            for (g in goalsToImport) {
                val goalId = goals.insert(g.goal.copy(id = 0, coverPath = null))
                val cellIds = cells.insertAll(g.cells.mapIndexed { i, c -> c.copy(id = 0, goalId = goalId, position = i) })
                val scheduleIds = g.schedules.map { schedules.insert(it.copy(id = 0, goalId = goalId)) }
                g.reminders.forEach { reminders.insert(it.copy(id = 0, goalId = goalId)) }
                for (d in g.deposits) {
                    deposits.insert(
                        d.deposit.copy(
                            id = 0,
                            goalId = goalId,
                            cellId = d.cellIndex?.let { cellIds[it] },
                            scheduleId = d.scheduleIndex?.let { scheduleIds[it] },
                        ),
                    )
                }
            }
        }
        oldCovers.forEach { covers.delete(it) }
        widget.requestUpdate()
    }

    private suspend fun touch(goalId: Long) = goals.touch(goalId, time.now().toEpochMilli())

    private fun newDeposit(goalId: Long, amount: Long, type: DepositType, date: LocalDate, note: String?, cellId: Long? = null) =
        DepositEntity(
            goalId = goalId,
            amountCents = amount,
            type = type,
            epochDay = date.toEpochDay(),
            createdAt = time.now().toEpochMilli(),
            note = note,
            cellId = cellId,
            scheduleId = null,
            occurrenceIndex = null,
        )

    companion object {
        const val MAX_NAME = 60
        const val MAX_MOTIVATION = 120
        const val MAX_NOTE = 140
    }
}

/** Meta lista para insertar desde un respaldo; los depósitos referencian casillas/programas por índice. */
data class ImportedGoal(
    val goal: GoalEntity,
    val cells: List<CellEntity>,
    val schedules: List<ScheduleEntity>,
    val deposits: List<ImportedDeposit>,
    val reminders: List<ReminderEntity> = emptyList(),
)

data class ImportedDeposit(val deposit: DepositEntity, val cellIndex: Int?, val scheduleIndex: Int?)
