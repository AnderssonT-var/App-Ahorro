package com.tovel.ahorro.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class PlanningTest {
    private val today = LocalDate.of(2026, 12, 4)

    @Test
    fun pace_noDeadline() {
        assertEquals(PaceStatus.NoDeadline, Planning.weeklyPace(1_000, today, null))
    }

    @Test
    fun pace_completed() {
        assertEquals(PaceStatus.Completed, Planning.weeklyPace(0, today, today.plusDays(10)))
    }

    @Test
    fun pace_roundsUpPerWeek() {
        // 10 semanas exactas desde hoy (70 días incluyendo hoy = 69 días de diferencia).
        val status = Planning.weeklyPace(1_000_01, today, today.plusDays(69)) as PaceStatus.OnTrack
        assertEquals(10L, status.weeksLeft)
        assertEquals(10_001L, status.weeklyCents)
    }

    @Test
    fun pace_deadlineToday_isOneWeek() {
        val status = Planning.weeklyPace(500, today, today) as PaceStatus.OnTrack
        assertEquals(1L, status.weeksLeft)
        assertEquals(500L, status.weeklyCents)
    }

    @Test
    fun pace_overdue() {
        val status = Planning.weeklyPace(500, today, today.minusDays(3))
        assertEquals(PaceStatus.Overdue(500, 3), status)
    }

    @Test
    fun simulator_finishDate() {
        val result = Planning.simulateFinish(remainingCents = 100_00, weeklyCents = 30_00, today = today)!!
        assertEquals(4L, result.weeks)
        assertEquals(today.plusWeeks(4), result.finishDate)
    }

    @Test
    fun simulator_exactDivision() {
        val result = Planning.simulateFinish(90_00, 30_00, today)!!
        assertEquals(3L, result.weeks)
    }

    @Test
    fun simulator_invalidAndDone() {
        assertNull(Planning.simulateFinish(100, 0, today))
        assertNull(Planning.simulateFinish(100, -5, today))
        assertEquals(today, Planning.simulateFinish(0, 100, today)!!.finishDate)
        assertNull(Planning.simulateFinish(MAX_AMOUNT_CENTS, 1, today))
    }
}
