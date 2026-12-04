package com.tovel.ahorro.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

sealed interface PaceStatus {
    data object NoDeadline : PaceStatus
    data object Completed : PaceStatus
    data class OnTrack(val weeklyCents: Long, val daysLeft: Long, val weeksLeft: Long) : PaceStatus
    data class Overdue(val remainingCents: Long, val daysLate: Long) : PaceStatus
}

object Planning {
    /** Ritmo semanal recomendado para llegar a la fecha límite (redondeado hacia arriba). */
    fun weeklyPace(remainingCents: Long, today: LocalDate, deadline: LocalDate?): PaceStatus {
        if (deadline == null) return PaceStatus.NoDeadline
        if (remainingCents <= 0) return PaceStatus.Completed
        val days = ChronoUnit.DAYS.between(today, deadline)
        if (days < 0) return PaceStatus.Overdue(remainingCents, -days)
        // El día de hoy cuenta: con 0 días queda una semana (hoy).
        val weeks = ((days + 1) + 6) / 7
        val weekly = ceilDiv(remainingCents, weeks.coerceAtLeast(1))
        return PaceStatus.OnTrack(weekly, days, weeks)
    }

    /**
     * Simulador: "si ahorro X por semana, termino el…". Devuelve null si el
     * monto semanal no es válido. Con la meta ya cumplida devuelve hoy.
     */
    fun simulateFinish(remainingCents: Long, weeklyCents: Long, today: LocalDate): SimulationResult? {
        if (weeklyCents <= 0) return null
        if (remainingCents <= 0) return SimulationResult(today, 0)
        val weeks = ceilDiv(remainingCents, weeklyCents)
        if (weeks > 52L * 200) return null
        return SimulationResult(today.plusWeeks(weeks), weeks)
    }

    fun ceilDiv(a: Long, b: Long): Long = -Math.floorDiv(-a, b)
}

data class SimulationResult(val finishDate: LocalDate, val weeks: Long)
