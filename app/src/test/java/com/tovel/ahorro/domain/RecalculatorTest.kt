package com.tovel.ahorro.domain

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecalculatorTest {
    private val usd = AppCurrency.USD
    private val now = Instant.parse("2026-12-04T12:00:00Z")
    private val day = LocalDate.of(2026, 12, 4)

    private fun goal(
        amounts: List<Long>,
        checked: Set<Int>,
        extraDeposits: List<Long> = emptyList(),
        style: TableStyle = TableStyle.SEQUENTIAL,
    ): Goal {
        val cells = amounts.mapIndexed { i, a ->
            Cell(
                id = i + 1L,
                position = i,
                amountCents = a,
                checkedDepositId = if (i in
                    checked
                ) {
                    100L + i
                } else {
                    null
                },
            )
        }
        val cellDeposits = cells.filter { it.isChecked }.map {
            Deposit(it.checkedDepositId!!, 1, it.amountCents, DepositType.CELL, day, now, cellId = it.id)
        }
        val manual = extraDeposits.mapIndexed { i, a -> Deposit(500L + i, 1, a, DepositType.MANUAL, day, now) }
        return Goal(
            id = 1, name = "Meta", targetCents = amounts.sum(), style = style, template = GoalTemplate.FREE,
            theme = GoalTheme.SAGE, icon = GoalIcon.SAVINGS, coverPath = null, motivation = null, deadline = null,
            archived = false, createdAt = now, updatedAt = now, milestonesSeen = 0,
            cells = cells, deposits = cellDeposits + manual,
        )
    }

    private fun ok(result: RecalculationResult) = (result as RecalculationResult.Ok).plan

    @Test
    fun increaseTarget_onlyPendingChange_andSumExactly() {
        val g = goal((1..10).map { it * 100L }, checked = setOf(0, 1, 2))
        val plan = ok(Recalculator.plan(g, 10_000, usd))
        assertEquals(7, plan.updated.size)
        val checkedIds = g.cells.filter { it.isChecked }.map { it.id }.toSet()
        assertTrue(plan.updated.none { it.first in checkedIds })
        assertEquals(10_000 - g.savedCents, plan.pendingTotal)
        assertTrue(plan.updated.all { it.second > 0 })
    }

    @Test
    fun decreaseTarget_keepsCheckedAndDeposits() {
        val g = goal((1..10).map { it * 100L }, checked = setOf(9), extraDeposits = listOf(250))
        val plan = ok(Recalculator.plan(g, 3_000, usd))
        assertEquals(3_000 - 1_000 - 250L, plan.pendingTotal)
    }

    @Test
    fun belowSaved_isRejected() {
        val g = goal(listOf(1_000, 2_000), checked = setOf(1))
        assertEquals(RecalculationResult.BelowSaved, Recalculator.plan(g, 1_999, usd))
    }

    @Test
    fun targetEqualsSaved_removesPending() {
        val g = goal(listOf(1_000, 2_000, 3_000), checked = setOf(1))
        val plan = ok(Recalculator.plan(g, 2_000, usd))
        assertEquals(listOf(1L, 3L), plan.removedCellIds)
        assertTrue(plan.updated.isEmpty())
    }

    @Test
    fun invalidTargets() {
        val g = goal(listOf(1_000), checked = emptySet())
        assertEquals(RecalculationResult.Invalid, Recalculator.plan(g, 0, usd))
        assertEquals(RecalculationResult.Invalid, Recalculator.plan(g, MAX_AMOUNT_CENTS + 1, usd))
    }

    @Test
    fun remainingSmallerThanPendingCount_reducesCells() {
        val g = goal(List(10) { 100L }, checked = setOf(0))
        val plan = ok(Recalculator.plan(g, 100 + 3, usd))
        assertEquals(3, plan.updated.size)
        assertEquals(6, plan.removedCellIds.size)
        assertEquals(3L, plan.pendingTotal)
    }

    @Test
    fun allChecked_andTargetRaised_addsNewCells() {
        val g = goal(listOf(100, 200), checked = setOf(0, 1))
        val plan = ok(Recalculator.plan(g, 1_300, usd))
        assertTrue(plan.addedAmounts.isNotEmpty())
        assertEquals(1_000L, plan.pendingTotal)
    }

    @Test
    fun patternStyle_staysExact() {
        val g = goal(TableGenerator.weighted(50_000, 20, TableStyle.PATTERN, usd), checked = setOf(0, 5, 7), style = TableStyle.PATTERN)
        val plan = ok(Recalculator.plan(g, 77_777, usd))
        assertEquals(77_777 - g.savedCents, plan.pendingTotal)
        assertTrue(plan.updated.all { it.second > 0 })
    }

    @Test
    fun recalculateTwice_isStable() {
        val g = goal((1..52).map { it * 100L }, checked = setOf(0, 1, 2, 3))
        val first = ok(Recalculator.plan(g, 200_000, usd))
        val updatedCells = g.cells.map { c -> first.updated.firstOrNull { it.first == c.id }?.let { c.copy(amountCents = it.second) } ?: c }
        val g2 = g.copy(cells = updatedCells, targetCents = 200_000)
        val second = ok(Recalculator.plan(g2, 200_000, usd))
        assertEquals(first.updated, second.updated)
    }
}
