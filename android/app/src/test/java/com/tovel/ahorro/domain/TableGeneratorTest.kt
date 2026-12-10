package com.tovel.ahorro.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TableGeneratorTest {
    private val usd = AppCurrency.USD

    private fun assertValid(amounts: List<Long>, target: Long) {
        assertEquals("La tabla debe sumar exactamente la meta", target, amounts.sum())
        assertTrue("Ninguna casilla puede valer cero", amounts.all { it > 0 })
        assertTrue("Máximo 365 casillas", amounts.size <= TableGenerator.MAX_CELLS)
    }

    @Test
    fun weeks52_isExactlyOneToFiftyTwo() {
        val target = GoalTemplate.WEEKS_52.defaultTargetCents(usd)
        assertEquals(137_800L, target)
        val amounts = TableGenerator.weighted(target, 52, TableStyle.SEQUENTIAL, usd)
        assertEquals((1..52).map { it * 100L }, amounts)
    }

    @Test
    fun envelopes100_isExactlyOneToHundred() {
        val target = GoalTemplate.ENVELOPES_100.defaultTargetCents(usd)
        val amounts = TableGenerator.weighted(target, 100, TableStyle.SEQUENTIAL, usd)
        assertEquals((1..100).map { it * 100L }, amounts)
    }

    @Test
    fun days365_isOneToFiveWholeUnits() {
        val target = GoalTemplate.DAYS_365.defaultTargetCents(usd)
        assertEquals(109_500L, target)
        val amounts = TableGenerator.daily365(target, TableStyle.SEQUENTIAL, usd)
        assertEquals((0 until 365).map { (it / 73 + 1) * 100L }, amounts)
        val reversed = TableGenerator.daily365(target, TableStyle.REVERSE, usd)
        assertEquals(amounts.reversed(), reversed)
    }

    @Test
    fun everyTemplateAndStyle_hasOnlyWholeNumbers() {
        for (template in GoalTemplate.entries) {
            for (style in TableStyle.entries) {
                val target = template.defaultTargetCents(usd)
                val amounts = TableGenerator.weighted(target, template.defaultCells, style, usd)
                assertValid(amounts, target)
                assertTrue("$template $style tiene decimales: $amounts", amounts.all { it % 100 == 0L })
            }
        }
        for (amount in 1L..5_000L step 37) {
            for (count in listOf(1, 7, 20, 52, 100)) {
                for (style in TableStyle.entries) {
                    val t = amount * 100
                    val a = TableGenerator.weighted(t, count, style, usd)
                    assertValid(a, t)
                    assertTrue(a.all { it % 100 == 0L })
                }
            }
        }
    }

    @Test
    fun reverse_isHighToLow() {
        val a = TableGenerator.weighted(137_800, 52, TableStyle.REVERSE, usd)
        assertEquals((52 downTo 1).map { it * 100L }, a)
        val s = TableGenerator.sequential(150_000, usd, TableStyle.REVERSE)
        assertEquals(s.sortedDescending(), s)
    }

    @Test
    fun roundToUnit_roundsHalfUp() {
        assertEquals(100_100L, TableGenerator.roundToUnit(100_050))
        assertEquals(100_000L, TableGenerator.roundToUnit(100_049))
    }

    @Test
    fun sequential_likeIphone_addsRemainderAsLastCell() {
        // 1+2+…+54 = 1485; el resto (15) va en su propia casilla.
        val amounts = TableGenerator.sequential(150_000, usd)
        assertValid(amounts, 150_000)
        assertEquals(55, amounts.size)
        assertEquals(100L, amounts.first())
        assertTrue(amounts.contains(1_500L))
    }

    @Test
    fun sequential_withCents_isExact() {
        val amounts = TableGenerator.sequential(123_456, usd)
        assertValid(amounts, 123_456)
    }

    @Test
    fun sequential_hugeTarget_capsAt365Cells() {
        val target = 9_999_999_999_99L
        val amounts = TableGenerator.sequential(target, usd)
        assertValid(amounts, target)
        assertEquals(365, amounts.size)
    }

    @Test
    fun pattern_sumsExactly_withoutZeros_forManyTargetsAndCounts() {
        val targets = listOf(1_00L, 99L, 1_000_00L, 1_234_56L, 50_000_00L, 777_777_77L, 10_000_000_000_000L)
        val counts = listOf(1, 2, 7, 20, 52, 100, 365)
        for (t in targets) {
            for (c in counts) {
                val amounts = TableGenerator.weighted(t, c, TableStyle.PATTERN, usd)
                assertValid(amounts, t)
                val capacity = if (t >= 100) t / 100 else t
                assertEquals(minOf(c.toLong(), capacity).toInt(), amounts.size)
            }
        }
    }

    @Test
    fun pattern_amountsAreRoundAndVaried() {
        val amounts = TableGenerator.weighted(1_000_00, 20, TableStyle.PATTERN, usd)
        assertValid(amounts, 1_000_00)
        assertTrue("Debe haber montos distintos", amounts.toSet().size >= 4)
        // Todas menos, a lo sumo, una (la que absorbe el resto) son múltiplos de un paso redondo.
        val notRound = amounts.count { it % 100 != 0L }
        assertTrue(notRound <= 1)
    }

    @Test
    fun pattern_isDeterministic() {
        val a = TableGenerator.weighted(500_00, 30, TableStyle.PATTERN, usd)
        val b = TableGenerator.weighted(500_00, 30, TableStyle.PATTERN, usd)
        assertEquals(a, b)
    }

    @Test
    fun zeroDecimalCurrency_usesWholeUnits() {
        val clp = AppCurrency.CLP
        val target = 1_000_000_00L
        val amounts = TableGenerator.weighted(target, 52, TableStyle.PATTERN, clp)
        assertValid(amounts, target)
        assertTrue(amounts.all { it % 100 == 0L })
        val days = TableGenerator.weighted(GoalTemplate.DAYS_365.defaultTargetCents(clp), 365, TableStyle.SEQUENTIAL, clp)
        assertTrue(days.all { it % 100 == 0L })
    }

    @Test
    fun countIsCappedByAvailableCents() {
        val amounts = TableGenerator.weighted(5, 52, TableStyle.SEQUENTIAL, usd)
        assertValid(amounts, 5)
        assertEquals(5, amounts.size)
    }

    @Test
    fun allTemplates_allCurrencies_bothStyles_areValid() {
        for (currency in AppCurrency.entries) {
            for (template in GoalTemplate.entries) {
                for (style in TableStyle.entries) {
                    val target = template.defaultTargetCents(currency)
                    val amounts = TableGenerator.weighted(target, template.defaultCells, style, currency)
                    assertValid(amounts, target)
                }
            }
        }
    }
}
