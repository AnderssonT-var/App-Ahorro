package com.tovel.ahorro.domain

import java.time.LocalDate

/** Las 9 insignias de «Logros». Se calculan con los datos que ya existen: no se guarda nada extra. */
enum class Badge { FIRST_STEP, STREAK_7, CELLS_10, HALFWAY, CELLS_50, GOAL_DONE, THOUSAND, AUTOPILOT, TEAM }

/** Estado de una insignia: [progress] de [target] (por ejemplo 6 de 7 días). */
data class BadgeState(val badge: Badge, val progress: Long, val target: Long) {
    val earned: Boolean get() = progress >= target
}

object Badges {
    /**
     * @param thousandCents el monto del «Club de los mil» en la moneda elegida (1 000 unidades × factor).
     */
    fun compute(goals: List<Goal>, joinedShared: Boolean, today: LocalDate, thousandCents: Long): List<BadgeState> {
        val marked = goals.sumOf { it.checkedCells }.toLong()
        val bestStreak = goals.maxOfOrNull { Streak.compute(it.savingDays, today).best }?.toLong() ?: 0L
        val bestPercent = goals.maxOfOrNull { it.percent }?.toLong() ?: 0L
        val saved = goals.filter { !it.archived }.sumOf { it.savedCents }.coerceAtLeast(0)
        val autopilot = goals.any { g -> g.schedules.any { it.enabled } }
        return listOf(
            BadgeState(Badge.FIRST_STEP, marked.coerceAtMost(1), 1),
            BadgeState(Badge.STREAK_7, bestStreak.coerceAtMost(7), 7),
            BadgeState(Badge.CELLS_10, marked.coerceAtMost(10), 10),
            BadgeState(Badge.HALFWAY, bestPercent.coerceAtMost(50), 50),
            BadgeState(Badge.CELLS_50, marked.coerceAtMost(50), 50),
            BadgeState(Badge.GOAL_DONE, bestPercent.coerceAtMost(100), 100),
            BadgeState(Badge.THOUSAND, saved.coerceAtMost(thousandCents), thousandCents),
            BadgeState(Badge.AUTOPILOT, if (autopilot) 1 else 0, 1),
            BadgeState(Badge.TEAM, if (joinedShared) 1 else 0, 1),
        )
    }
}
