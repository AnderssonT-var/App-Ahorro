package com.tovel.ahorro.domain

import java.time.LocalDate

data class ScheduledOccurrence(val scheduleId: Long, val goalId: Long, val index: Int, val date: LocalDate, val amountCents: Long)

/**
 * Depósitos programados semanales, quincenales o mensuales. Cada ocurrencia
 * se identifica por su índice: la n-ésima siempre cae en la misma fecha
 * (start + n semanas / meses), así que no hay deriva (31 → 28 → 28) y volver a
 * procesar nunca duplica.
 */
object ScheduleCalculator {
    const val MAX_CATCH_UP = 1_000

    fun occurrenceDate(schedule: Schedule, index: Int): LocalDate = when (schedule.frequency) {
        Frequency.WEEKLY -> schedule.startDate.plusWeeks(index.toLong())
        Frequency.BIWEEKLY -> schedule.startDate.plusWeeks(2L * index)
        Frequency.MONTHLY -> schedule.startDate.plusMonths(index.toLong())
    }

    fun nextDate(schedule: Schedule): LocalDate = occurrenceDate(schedule, schedule.processedCount)

    /** Ocurrencias vencidas hasta [today] (incluido) que aún no se registraron. */
    fun dueOccurrences(schedule: Schedule, today: LocalDate): List<ScheduledOccurrence> {
        if (!schedule.enabled || schedule.amountCents <= 0) return emptyList()
        val result = mutableListOf<ScheduledOccurrence>()
        var index = schedule.processedCount
        while (result.size < MAX_CATCH_UP) {
            val date = occurrenceDate(schedule, index)
            if (date.isAfter(today)) break
            result += ScheduledOccurrence(schedule.id, schedule.goalId, index, date, schedule.amountCents)
            index++
        }
        return result
    }

    /** Al crear o reactivar un programa no se cobran fechas pasadas: empieza en la próxima. */
    fun firstIndexFrom(schedule: Schedule, today: LocalDate): Int {
        var index = 0
        while (occurrenceDate(schedule, index).isBefore(today) && index < 100_000) index++
        return index
    }
}
