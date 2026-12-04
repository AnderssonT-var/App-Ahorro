package com.tovel.ahorro.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Recordatorio inteligente: solo si lleva [thresholdDays] días sin ahorrar y máximo uno al día. */
object ReminderPolicy {
    val THRESHOLD_OPTIONS = listOf(1, 2, 3, 5, 7)

    fun shouldRemind(
        enabled: Boolean,
        hasActiveGoals: Boolean,
        lastDepositDay: LocalDate?,
        firstGoalDay: LocalDate?,
        today: LocalDate,
        thresholdDays: Int,
        lastNotifiedDay: LocalDate?,
    ): Boolean {
        if (!enabled || !hasActiveGoals) return false
        if (lastNotifiedDay != null && !lastNotifiedDay.isBefore(today)) return false
        val reference = lastDepositDay ?: firstGoalDay ?: return false
        return ChronoUnit.DAYS.between(reference, today) >= thresholdDays
    }

    fun daysWithoutSaving(lastDepositDay: LocalDate?, firstGoalDay: LocalDate?, today: LocalDate): Long {
        val reference = lastDepositDay ?: firstGoalDay ?: return 0
        return ChronoUnit.DAYS.between(reference, today).coerceAtLeast(0)
    }
}
