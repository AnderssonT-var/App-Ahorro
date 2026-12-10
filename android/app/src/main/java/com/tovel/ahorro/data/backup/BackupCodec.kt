package com.tovel.ahorro.data.backup

import com.tovel.ahorro.data.ImportedDeposit
import com.tovel.ahorro.data.ImportedGoal
import com.tovel.ahorro.data.db.CellEntity
import com.tovel.ahorro.data.db.DepositEntity
import com.tovel.ahorro.data.db.GoalEntity
import com.tovel.ahorro.data.db.ScheduleEntity
import com.tovel.ahorro.domain.DepositType
import com.tovel.ahorro.domain.Frequency
import com.tovel.ahorro.domain.Goal
import com.tovel.ahorro.domain.GoalTemplate
import com.tovel.ahorro.domain.GoalTheme
import com.tovel.ahorro.domain.MAX_AMOUNT_CENTS
import com.tovel.ahorro.domain.TableGenerator
import com.tovel.ahorro.domain.TableStyle
import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BackupFile(
    val app: String,
    val version: Int,
    @SerialName("exported_at") val exportedAt: String,
    val currency: String,
    val goals: List<BackupGoal>,
)

@Serializable
data class BackupGoal(
    val name: String,
    @SerialName("target_cents") val targetCents: Long,
    val style: String,
    val template: String,
    val theme: String,
    val icon: String,
    val motivation: String? = null,
    val deadline: String? = null,
    val archived: Boolean = false,
    @SerialName("created_at") val createdAt: String,
    @SerialName("milestones_seen") val milestonesSeen: Int = 0,
    val cells: List<Long>,
    val schedules: List<BackupSchedule> = emptyList(),
    val deposits: List<BackupDeposit> = emptyList(),
    val category: String = "other",
    val reminders: List<BackupReminder> = emptyList(),
)

@Serializable
data class BackupReminder(
    @SerialName("days_mask") val daysMask: Int,
    @SerialName("minute_of_day") val minuteOfDay: Int,
    val enabled: Boolean = true,
)

@Serializable
data class BackupSchedule(
    @SerialName("amount_cents") val amountCents: Long,
    val frequency: String,
    @SerialName("start_date") val startDate: String,
    @SerialName("processed_count") val processedCount: Int,
    val enabled: Boolean,
    val note: String? = null,
)

@Serializable
data class BackupDeposit(
    @SerialName("amount_cents") val amountCents: Long,
    val type: String,
    val date: String,
    @SerialName("created_at") val createdAt: String,
    val note: String? = null,
    @SerialName("cell_index") val cellIndex: Int? = null,
    @SerialName("schedule_index") val scheduleIndex: Int? = null,
    @SerialName("occurrence_index") val occurrenceIndex: Int? = null,
)

sealed interface BackupResult {
    data class Valid(val currency: String, val goals: List<ImportedGoal>) : BackupResult
    data class Invalid(val reason: Reason) : BackupResult

    enum class Reason { NOT_JSON, WRONG_APP, NEWER_VERSION, CORRUPT }
}

/**
 * Respaldo en JSON con versión. Al importar se valida todo antes de tocar la
 * base de datos: si algo no cuadra, no se importa nada.
 */
object BackupCodec {
    const val APP_ID = "com.tovel.ahorro"

    /** v2 (1.0.1): categoría, recordatorios por meta, retiros (montos negativos) y ahorro inicial. */
    const val VERSION = 2
    const val MAX_GOALS = 500
    const val MAX_DEPOSITS = 50_000

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(goals: List<Goal>, currency: String, now: Instant): String {
        val file = BackupFile(
            app = APP_ID,
            version = VERSION,
            exportedAt = now.toString(),
            currency = currency,
            goals = goals.map { goal ->
                val cellIndex = goal.cells.sortedBy { it.position }.mapIndexed { i, c -> c.id to i }.toMap()
                val scheduleIndex = goal.schedules.mapIndexed { i, s -> s.id to i }.toMap()
                BackupGoal(
                    name = goal.name,
                    targetCents = goal.targetCents,
                    style = goal.style.name,
                    template = goal.template.name,
                    theme = goal.theme.key,
                    icon = goal.icon.key,
                    motivation = goal.motivation,
                    deadline = goal.deadline?.toString(),
                    archived = goal.archived,
                    createdAt = goal.createdAt.toString(),
                    milestonesSeen = goal.milestonesSeen,
                    category = goal.category.key,
                    reminders = goal.reminders.map { BackupReminder(it.daysMask, it.minuteOfDay, it.enabled) },
                    cells = goal.cells.sortedBy { it.position }.map { it.amountCents },
                    schedules = goal.schedules.map {
                        BackupSchedule(it.amountCents, it.frequency.name, it.startDate.toString(), it.processedCount, it.enabled, it.note)
                    },
                    deposits = goal.deposits.sortedBy { it.createdAt }.map {
                        BackupDeposit(
                            amountCents = it.amountCents,
                            type = it.type.name,
                            date = it.date.toString(),
                            createdAt = it.createdAt.toString(),
                            note = it.note,
                            cellIndex = it.cellId?.let { id -> cellIndex[id] },
                            scheduleIndex = it.scheduleId?.let { id -> scheduleIndex[id] },
                        )
                    },
                )
            },
        )
        return json.encodeToString(BackupFile.serializer(), file)
    }

    fun decode(text: String): BackupResult {
        val file = try {
            json.decodeFromString(BackupFile.serializer(), text)
        } catch (_: Exception) {
            return BackupResult.Invalid(BackupResult.Reason.NOT_JSON)
        }
        if (file.app != APP_ID) return BackupResult.Invalid(BackupResult.Reason.WRONG_APP)
        if (file.version > VERSION) return BackupResult.Invalid(BackupResult.Reason.NEWER_VERSION)
        if (file.version < 1) return BackupResult.Invalid(BackupResult.Reason.CORRUPT)
        return try {
            require(file.goals.size <= MAX_GOALS)
            require(file.goals.sumOf { it.deposits.size } <= MAX_DEPOSITS)
            BackupResult.Valid(file.currency, file.goals.map { it.toImported() })
        } catch (_: Exception) {
            BackupResult.Invalid(BackupResult.Reason.CORRUPT)
        }
    }

    private fun BackupGoal.toImported(): ImportedGoal {
        require(name.isNotBlank() && name.length <= 200)
        require(targetCents in 1..MAX_AMOUNT_CENTS)
        require(cells.isNotEmpty() && cells.size <= TableGenerator.MAX_CELLS && cells.all { it in 1..MAX_AMOUNT_CENTS })
        val created = Instant.parse(createdAt).toEpochMilli()
        val goal = GoalEntity(
            name = name.trim().take(60),
            targetCents = targetCents,
            style = TableStyle.valueOf(style),
            template = GoalTemplate.valueOf(template),
            theme = GoalTheme.fromKey(theme).key,
            icon = icon,
            coverPath = null,
            motivation = motivation?.take(120),
            deadlineEpochDay = deadline?.let { LocalDate.parse(it).toEpochDay() },
            archived = archived,
            createdAt = created,
            updatedAt = created,
            milestonesSeen = milestonesSeen and 7,
            category = com.tovel.ahorro.domain.GoalCategory.fromKey(category).key,
        )
        val cellEntities = cells.mapIndexed { i, amount -> CellEntity(goalId = 0, position = i, amountCents = amount) }
        val scheduleEntities = schedules.map {
            require(it.amountCents in 1..MAX_AMOUNT_CENTS && it.processedCount >= 0)
            ScheduleEntity(
                goalId = 0,
                amountCents = it.amountCents,
                frequency = Frequency.valueOf(it.frequency),
                startEpochDay = LocalDate.parse(it.startDate).toEpochDay(),
                processedCount = it.processedCount,
                enabled = it.enabled,
                note = it.note?.take(140),
            )
        }
        val usedCells = mutableSetOf<Int>()
        val depositEntities = deposits.map {
            val type = DepositType.valueOf(it.type)
            if (type ==
                DepositType.WITHDRAWAL
            ) {
                require(-it.amountCents in 1..MAX_AMOUNT_CENTS)
            } else {
                require(it.amountCents in 1..MAX_AMOUNT_CENTS)
            }
            it.cellIndex?.let { index ->
                require(index in cells.indices && usedCells.add(index))
                require(type == DepositType.CELL)
            }
            if (type == DepositType.CELL) require(it.cellIndex != null)
            it.scheduleIndex?.let { index -> require(index in schedules.indices) }
            ImportedDeposit(
                deposit = DepositEntity(
                    goalId = 0,
                    amountCents = it.amountCents,
                    type = type,
                    epochDay = LocalDate.parse(it.date).toEpochDay(),
                    createdAt = Instant.parse(it.createdAt).toEpochMilli(),
                    note = it.note?.take(140),
                    cellId = null,
                    scheduleId = null,
                    occurrenceIndex = it.occurrenceIndex,
                ),
                cellIndex = it.cellIndex,
                scheduleIndex = it.scheduleIndex,
            )
        }
        val reminderEntities = reminders.map {
            require(it.daysMask and 0x7F != 0 && it.minuteOfDay in 0 until 24 * 60)
            com.tovel.ahorro.data.db.ReminderEntity(
                goalId = 0,
                daysMask = it.daysMask and 0x7F,
                minuteOfDay = it.minuteOfDay,
                enabled = it.enabled,
            )
        }
        return ImportedGoal(goal, cellEntities, scheduleEntities, depositEntities, reminderEntities)
    }
}
