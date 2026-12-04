package com.tovel.ahorro.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SchedulesTest {
    private fun schedule(freq: Frequency, start: LocalDate, processed: Int = 0, enabled: Boolean = true) =
        Schedule(1, 10, 25_00, freq, start, processed, enabled)

    @Test
    fun weekly_catchUp() {
        val start = LocalDate.of(2026, 11, 1)
        val due = ScheduleCalculator.dueOccurrences(schedule(Frequency.WEEKLY, start), LocalDate.of(2026, 11, 22))
        assertEquals(listOf(0, 1, 2, 3), due.map { it.index })
        assertEquals(LocalDate.of(2026, 11, 22), due.last().date)
    }

    @Test
    fun biweekly() {
        val start = LocalDate.of(2026, 11, 1)
        val due = ScheduleCalculator.dueOccurrences(schedule(Frequency.BIWEEKLY, start), LocalDate.of(2026, 11, 30))
        assertEquals(listOf(start, start.plusWeeks(2), start.plusWeeks(4)), due.map { it.date })
    }

    @Test
    fun monthly_noDriftAtMonthEnd() {
        val start = LocalDate.of(2026, 1, 31)
        val s = schedule(Frequency.MONTHLY, start)
        assertEquals(LocalDate.of(2026, 2, 28), ScheduleCalculator.occurrenceDate(s, 1))
        assertEquals(LocalDate.of(2026, 3, 31), ScheduleCalculator.occurrenceDate(s, 2))
        assertEquals(LocalDate.of(2026, 4, 30), ScheduleCalculator.occurrenceDate(s, 3))
    }

    @Test
    fun alreadyProcessed_isIdempotent() {
        val start = LocalDate.of(2026, 11, 1)
        val today = LocalDate.of(2026, 11, 22)
        val first = ScheduleCalculator.dueOccurrences(schedule(Frequency.WEEKLY, start), today)
        val second = ScheduleCalculator.dueOccurrences(schedule(Frequency.WEEKLY, start, processed = first.size), today)
        assertTrue(second.isEmpty())
    }

    @Test
    fun disabled_orFuture_producesNothing() {
        val start = LocalDate.of(2026, 12, 10)
        assertTrue(ScheduleCalculator.dueOccurrences(schedule(Frequency.WEEKLY, start), LocalDate.of(2026, 12, 4)).isEmpty())
        assertTrue(
            ScheduleCalculator.dueOccurrences(
                schedule(Frequency.WEEKLY, LocalDate.of(2026, 1, 1), enabled = false),
                LocalDate.of(2026, 12, 4),
            ).isEmpty(),
        )
    }

    @Test
    fun catchUpIsBounded() {
        val due = ScheduleCalculator.dueOccurrences(schedule(Frequency.WEEKLY, LocalDate.of(1900, 1, 1)), LocalDate.of(2026, 12, 4))
        assertEquals(ScheduleCalculator.MAX_CATCH_UP, due.size)
    }

    @Test
    fun firstIndexFrom_skipsPastDates() {
        val s = schedule(Frequency.WEEKLY, LocalDate.of(2026, 11, 1))
        val index = ScheduleCalculator.firstIndexFrom(s, LocalDate.of(2026, 11, 16))
        assertEquals(3, index)
        assertEquals(LocalDate.of(2026, 11, 22), ScheduleCalculator.occurrenceDate(s, index))
    }
}
