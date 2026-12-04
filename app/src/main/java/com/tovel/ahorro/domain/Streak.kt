package com.tovel.ahorro.domain

import java.time.LocalDate

data class StreakInfo(val current: Int, val best: Int, val activeDays: Int)

/**
 * La racha cuenta días LOCALES consecutivos con al menos un depósito. Los
 * depósitos guardan su día local (LocalDate) al registrarse, así que un cambio
 * de zona horaria no mueve días ya guardados. La racha sigue viva si el último
 * día con ahorro es hoy o ayer (el día de hoy aún no termina).
 */
object Streak {
    fun compute(depositDays: Collection<LocalDate>, today: LocalDate): StreakInfo {
        val days = depositDays.filter { !it.isAfter(today) }.toSortedSet()
        if (days.isEmpty()) return StreakInfo(0, 0, 0)
        var best = 0
        var run = 0
        var previous: LocalDate? = null
        for (day in days) {
            run = if (previous != null && previous.plusDays(1) == day) run + 1 else 1
            best = maxOf(best, run)
            previous = day
        }
        val anchor = when {
            today in days -> today
            today.minusDays(1) in days -> today.minusDays(1)
            else -> null
        }
        var current = 0
        if (anchor != null) {
            var day: LocalDate = anchor
            while (day in days) {
                current++
                day = day.minusDays(1)
            }
        }
        return StreakInfo(current, best, days.size)
    }
}
