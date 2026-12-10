package com.tovel.ahorro.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemindersBadgesTest {
    private val zone = ZoneId.of("America/Guayaquil")

    @Test
    fun nextAfter_findsNextChosenDayAndTime() {
        val mask = GoalReminder.maskOf(listOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY))
        val r = GoalReminder(1, 1, mask, 20 * 60, true)
        // Miércoles 9 dic 2026, 21:00 → el viernes 11 a las 20:00.
        val wed = ZonedDateTime.of(2026, 12, 9, 21, 0, 0, 0, zone)
        assertEquals(ZonedDateTime.of(2026, 12, 11, 20, 0, 0, 0, zone), r.nextAfter(wed))
        // Miércoles 19:59 → ese mismo día a las 20:00.
        assertEquals(ZonedDateTime.of(2026, 12, 9, 20, 0, 0, 0, zone), r.nextAfter(wed.withHour(19).withMinute(59)))
        assertNull(GoalReminder(2, 1, 0, 600, true).nextAfter(wed))
        assertEquals(listOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY), r.days)
    }

    private fun goal(cells: Int, checked: Int, extra: Long = 0, days: List<LocalDate> = emptyList()): Goal {
        val c = List(cells) { Cell(it.toLong() + 1, it, 100L, if (it < checked) it.toLong() + 1 else null) }
        val deps = c.filter { it.isChecked }.mapIndexed { i, cell ->
            Deposit(
                cell.id,
                1,
                cell.amountCents,
                DepositType.CELL,
                days.getOrElse(i) {
                    LocalDate.of(2026, 1, 1)
                },
                Instant.EPOCH,
                cellId = cell.id,
            )
        } +
            if (extra !=
                0L
            ) {
                listOf(
                    Deposit(
                        999,
                        1,
                        extra,
                        if (extra <
                            0
                        ) {
                            DepositType.WITHDRAWAL
                        } else {
                            DepositType.MANUAL
                        },
                        LocalDate.of(2026, 1, 2),
                        Instant.EPOCH,
                    ),
                )
            } else {
                emptyList()
            }
        return Goal(
            1, "Meta", cells * 100L, TableStyle.SEQUENTIAL, GoalTemplate.FREE, GoalTheme.SAGE, GoalIcon.FLAG,
            null, null, null, false, Instant.EPOCH, Instant.EPOCH, 0, cells = c, deposits = deps,
        )
    }

    @Test
    fun badges_followProgress() {
        val today = LocalDate.of(2026, 12, 9)
        val week = (0L..6L).map { today.minusDays(it) }
        val g = goal(cells = 20, checked = 12, days = week)
        val states = Badges.compute(listOf(g), joinedShared = false, today = today, thousandCents = 100_000).associateBy { it.badge }
        assertTrue(states.getValue(Badge.FIRST_STEP).earned)
        assertTrue(states.getValue(Badge.STREAK_7).earned)
        assertTrue(states.getValue(Badge.CELLS_10).earned)
        assertTrue(states.getValue(Badge.HALFWAY).earned)
        assertFalse(states.getValue(Badge.GOAL_DONE).earned)
        assertEquals(12L, states.getValue(Badge.CELLS_50).progress)
        assertFalse(states.getValue(Badge.TEAM).earned)
    }

    @Test
    fun withdrawal_isNegative_andLowersProgress() {
        val g = goal(cells = 10, checked = 5, extra = -200)
        assertEquals(300L, g.savedCents)
        assertEquals(30, g.percent)
        assertEquals(5, g.savingDays.size)
    }
}
