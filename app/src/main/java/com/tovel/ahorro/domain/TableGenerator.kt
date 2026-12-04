package com.tovel.ahorro.domain

import kotlin.random.Random

enum class TableStyle { SEQUENTIAL, PATTERN }

enum class GoalTemplate(val defaultCells: Int, val defaultTargetUnits: Long, val defaultStyle: TableStyle) {
    /** Semana n = n unidades: 1 + 2 + … + 52 = 1 378. */
    WEEKS_52(52, 1_378, TableStyle.SEQUENTIAL),

    /** Sobre n = n unidades: 1 + 2 + … + 100 = 5 050. */
    ENVELOPES_100(100, 5_050, TableStyle.SEQUENTIAL),

    /** Día n = n centavos: 0,01 + … + 3,65 = 667,95. */
    DAYS_365(365, 0, TableStyle.SEQUENTIAL),

    /** Meta libre: el usuario elige todo. */
    FREE(20, 1_000, TableStyle.SEQUENTIAL),
    ;

    /** Meta sugerida en centavos para esta plantilla y moneda. */
    fun defaultTargetCents(currency: AppCurrency): Long = when (this) {
        DAYS_365 -> {
            // 66 795 centavos en monedas con decimales; en las que no tienen, cada día vale unidades enteras.
            if (currency.fractionDigits ==
                0
            ) {
                66_795L * 100 * (currency.unitFactor / 100).coerceAtLeast(1)
            } else {
                66_795L * currency.unitFactor
            }
        }
        else -> defaultTargetUnits * currency.unitFactor * 100
    }
}

/**
 * Genera las casillas de una meta. Todas las tablas cumplen tres reglas:
 * suman EXACTAMENTE la meta, ninguna casilla vale cero y no hay más de
 * [MAX_CELLS] casillas.
 */
object TableGenerator {
    const val MAX_CELLS = 365
    const val MIN_CELLS = 1

    private val NICE_STEPS = longArrayOf(
        1, 5, 10, 25, 50, 100, 200, 500, 1_000, 2_000, 5_000, 10_000, 20_000, 50_000,
        100_000, 200_000, 500_000, 1_000_000, 2_000_000, 5_000_000, 10_000_000, 100_000_000, 1_000_000_000,
    )

    /** Patrón de pesos para tablas variadas (montos redondos y distintos). */
    private val PATTERN_WEIGHTS = intArrayOf(2, 4, 1, 4, 2, 6, 3, 4, 3, 5, 1, 8, 2, 4, 3, 6)

    /**
     * Tabla secuencial "$1, $2, $3…" (en unidades de moneda), como en la app de
     * iPhone: suma 1, 2, 3… hasta donde quepa y agrega el resto como última
     * casilla. Si eso supera [MAX_CELLS], reparte la meta en 365 casillas
     * proporcionales a 1..365.
     */
    @Suppress("UNUSED_PARAMETER")
    fun sequential(targetCents: Long, currency: AppCurrency): List<Long> {
        require(targetCents > 0) { "La meta debe ser mayor que cero" }
        val unit = 100L
        val amounts = mutableListOf<Long>()
        var sum = 0L
        var next = 1L
        while (sum + next * unit <= targetCents && amounts.size < MAX_CELLS) {
            amounts += next * unit
            sum += next * unit
            next++
        }
        val remainder = targetCents - sum
        if (remainder == 0L) return amounts
        if (amounts.size >= MAX_CELLS) return weighted(targetCents, MAX_CELLS, TableStyle.SEQUENTIAL, currency)
        amounts += remainder
        return amounts.sorted()
    }

    /** Genera [count] casillas con el estilo indicado que suman exactamente [targetCents]. */
    fun weighted(targetCents: Long, count: Int, style: TableStyle, currency: AppCurrency, seed: Int = count): List<Long> {
        require(targetCents > 0) { "La meta debe ser mayor que cero" }
        val minStep = currency.minimumStepCents
        val maxCells = (targetCents / minStep).coerceAtMost(MAX_CELLS.toLong()).toInt().coerceAtLeast(1)
        val cells = count.coerceIn(MIN_CELLS, maxCells)
        val weights = weightsFor(style, cells)
        val distributed = distribute(targetCents, weights, minStep)
        return if (style == TableStyle.PATTERN) distributed.shuffled(Random(seed)) else distributed
    }

    /** Pesos crecientes 1..n o el patrón variado repetido. */
    fun weightsFor(style: TableStyle, count: Int): IntArray = when (style) {
        TableStyle.SEQUENTIAL -> IntArray(count) { it + 1 }
        TableStyle.PATTERN -> IntArray(count) { PATTERN_WEIGHTS[it % PATTERN_WEIGHTS.size] }
    }

    /**
     * Reparte [total] centavos en casillas proporcionales a [weights]:
     * elige el paso "redondo" más grande que conserva la proporción, reparte
     * por el método del mayor residuo (ninguna casilla queda en cero) y suma el
     * sobrante que no cabe en el paso a la casilla más grande.
     */
    fun distribute(total: Long, weights: IntArray, minStep: Long = 1): List<Long> {
        require(total > 0 && weights.isNotEmpty())
        val n = weights.size
        val weightSum = weights.fold(0L) { acc, w -> acc + w }
        val minWeight = weights.min().toLong()
        // El paso no puede superar el valor ideal de la casilla más pequeña.
        val smallestIdeal = total.toBigInteger().multiply(minWeight.toBigInteger()).divide(weightSum.toBigInteger()).toLong()
        var step = NICE_STEPS.lastOrNull { it >= minStep && it <= smallestIdeal && it % minStep == 0L } ?: minStep
        if (step * n > total) step = minStep
        val totalSteps = total / step
        val leftover = total - totalSteps * step
        val units = LongArray(n)
        val fractions = DoubleArray(n)
        for (i in 0 until n) {
            val exact = totalSteps.toBigDecimal().multiply(weights[i].toBigDecimal())
                .divide(weightSum.toBigDecimal(), 12, java.math.RoundingMode.DOWN)
            units[i] = exact.toLong().coerceAtLeast(1)
            fractions[i] = exact.subtract(exact.toLong().toBigDecimal()).toDouble()
        }
        var diff = totalSteps - units.sum()
        val byFractionDesc = (0 until n).sortedWith(compareByDescending<Int> { fractions[it] }.thenBy { it })
        var cursor = 0
        while (diff > 0) {
            units[byFractionDesc[cursor % n]]++
            diff--
            cursor++
        }
        val byFractionAsc = (0 until n).sortedWith(compareBy<Int> { fractions[it] }.thenByDescending { units[it] })
        cursor = 0
        var guard = 0
        while (diff < 0 && guard < n * 1_000) {
            val index = byFractionAsc[cursor % n]
            if (units[index] > 1) {
                units[index]--
                diff++
            }
            cursor++
            guard++
        }
        val amounts = units.map { it * step }.toMutableList()
        if (leftover > 0) {
            val largest = amounts.indices.maxBy { amounts[it] }
            amounts[largest] += leftover
        }
        check(amounts.sum() == total && amounts.all { it > 0 })
        return amounts
    }

    /** Punto de entrada usado por el asistente al crear una meta. */
    fun generate(targetCents: Long, count: Int?, style: TableStyle, currency: AppCurrency): List<Long> = when {
        style == TableStyle.SEQUENTIAL && count == null -> sequential(targetCents, currency)
        else -> weighted(targetCents, count ?: GoalTemplate.FREE.defaultCells, style, currency)
    }
}
