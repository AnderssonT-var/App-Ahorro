package com.tovel.ahorro.domain

import java.time.Instant
import java.time.LocalDate

enum class DepositType { CELL, MANUAL, QUICK, SCHEDULED }

enum class Frequency { WEEKLY, BIWEEKLY, MONTHLY }

/** Los 6 temas de color de la app de iPhone. Los dos primeros son gratis. */
enum class GoalTheme(val key: String, val isFree: Boolean, val defaultIcon: GoalIcon) {
    SAGE("sage", true, GoalIcon.ECO),
    OCEAN("ocean", true, GoalIcon.WATER),
    SUNRISE("sunrise", false, GoalIcon.SUNNY),
    BERRY("berry", false, GoalIcon.FAVORITE),
    AMBER("amber", false, GoalIcon.AUTO_AWESOME),
    GRAPHITE("graphite", false, GoalIcon.FLAG),
    ;

    companion object {
        fun fromKey(key: String?): GoalTheme = entries.firstOrNull { it.key == key } ?: SAGE
    }
}

enum class GoalIcon(val key: String) {
    SAVINGS("savings"),
    TARGET("target"),
    FLAG("flag"),
    CAR("directions_car"),
    FLIGHT("flight"),
    HOME("home"),
    MOTORCYCLE("two_wheeler"),
    SCHOOL("school"),
    HEALTH("medical_services"),
    GIFT("redeem"),
    FAVORITE("favorite"),
    WORK("work"),
    AUTO_AWESOME("auto_awesome"),
    BEACH("beach_access"),
    PHONE("smartphone"),
    PETS("pets"),
    ECO("eco"),
    WATER("water"),
    SUNNY("sunny"),
    ;

    companion object {
        /** Íconos que se muestran en el selector (los de tema también son válidos). */
        private val travelAndHome = listOf(SAVINGS, TARGET, FLAG, CAR, FLIGHT, HOME, MOTORCYCLE, SCHOOL)
        private val lifeAndExtras = listOf(HEALTH, GIFT, FAVORITE, WORK, AUTO_AWESOME, BEACH, PHONE, PETS)
        val pickable = travelAndHome + lifeAndExtras

        fun fromKey(key: String?): GoalIcon? = entries.firstOrNull { it.key == key }
    }
}

data class Cell(
    val id: Long,
    val position: Int,
    val amountCents: Long,
    val checkedDepositId: Long?,
) {
    val isChecked: Boolean get() = checkedDepositId != null
}

data class Deposit(
    val id: Long,
    val goalId: Long,
    val amountCents: Long,
    val type: DepositType,
    val date: LocalDate,
    val createdAt: Instant,
    val note: String? = null,
    val cellId: Long? = null,
    val scheduleId: Long? = null,
)

data class Schedule(
    val id: Long,
    val goalId: Long,
    val amountCents: Long,
    val frequency: Frequency,
    val startDate: LocalDate,
    /** Cantidad de ocurrencias ya registradas (la siguiente es la número [processedCount]). */
    val processedCount: Int,
    val enabled: Boolean,
    val note: String? = null,
)

data class Goal(
    val id: Long,
    val name: String,
    val targetCents: Long,
    val style: TableStyle,
    val template: GoalTemplate,
    val theme: GoalTheme,
    val icon: GoalIcon,
    val coverPath: String?,
    val motivation: String?,
    val deadline: LocalDate?,
    val archived: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant,
    /** Hitos cuya animación ya se mostró (bits de [Milestone]). */
    val milestonesSeen: Int,
    val cells: List<Cell> = emptyList(),
    val deposits: List<Deposit> = emptyList(),
    val schedules: List<Schedule> = emptyList(),
) {
    val savedCents: Long get() = deposits.sumOf { it.amountCents }
    val remainingCents: Long get() = (targetCents - savedCents).coerceAtLeast(0)

    /** Progreso entre 0 y 1, calculado con enteros para no perder precisión. */
    val progress: Float get() = if (targetCents <= 0) 0f else (savedCents.coerceAtMost(targetCents).toDouble() / targetCents).toFloat()
    val percent: Int get() = if (targetCents <= 0) 0 else ((savedCents.coerceAtMost(targetCents) * 100) / targetCents).toInt()
    val isCompleted: Boolean get() = targetCents in 1..savedCents
    val nextCell: Cell? get() = cells.sortedBy { it.position }.firstOrNull { !it.isChecked }
    val checkedCells: Int get() = cells.count { it.isChecked }
    val lastDepositDate: LocalDate? get() = deposits.maxOfOrNull { it.date }
}

/** Resumen ligero para la lista de Inicio y el widget. */
data class GoalSummary(
    val id: Long,
    val name: String,
    val targetCents: Long,
    val savedCents: Long,
    val theme: GoalTheme,
    val icon: GoalIcon,
    val coverPath: String?,
    val archived: Boolean,
    val totalCells: Int,
    val checkedCells: Int,
    val nextCellCents: Long?,
    val updatedAt: Instant,
) {
    val progress: Float get() = if (targetCents <= 0) 0f else (savedCents.coerceAtMost(targetCents).toDouble() / targetCents).toFloat()
    val percent: Int get() = if (targetCents <= 0) 0 else ((savedCents.coerceAtMost(targetCents) * 100) / targetCents).toInt()
    val isCompleted: Boolean get() = targetCents in 1..savedCents
}
