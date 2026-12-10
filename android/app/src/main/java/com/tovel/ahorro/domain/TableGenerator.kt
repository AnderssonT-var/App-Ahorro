package com.tovel.ahorro.domain

import kotlin.random.Random

/** SEQUENTIAL = de menor a mayor, REVERSE = de mayor a menor, PATTERN = mezclado. */
enum class TableStyle { SEQUENTIAL, PATTERN, REVERSE }

enum class GoalTemplate(val defaultCells: Int, val defaultTargetUnits: Long, val defaultStyle: TableStyle) {
    /** Semana n = n unidades: 1 + 2 + … + 52 = 1 378. */
    WEEKS_52(52, 1_378, TableStyle.SEQUENTIAL),

    /** Sobre n = n unidades: 1 + 2 + … + 100 = 5 050. */
    ENVELOPES_100(100, 5_050, TableStyle.SEQUENTIAL),

    /** Un poquito cada día, de 1 a 5 unidades (73 días de cada monto): suma 1 095. */
    DAYS_365(365, 1_095, TableStyle.SEQUENTIAL),

    /** Meta libre: el usuario elige todo. */
    FREE(20, 1_000, TableStyle.SEQUENTIAL),
    ;

    /** Meta sugerida en centavos para esta plantilla y moneda. */
    fun defaultTargetCents(currency: AppCurrency): Long = defaultTargetUnits * currency.unitFactor * 100
}

/**
 * Genera las casillas de una meta. Todas las tablas cumplen cuatro reglas:
 * suman EXACTAMENTE la meta, ninguna casilla vale cero, no hay más de
 * [MAX_CELLS] casillas y TODAS son números enteros (sin decimales): la meta
 * se redondea a unidades con [roundToUnit] antes de generar.
 */
object TableGenerator {
    const val MAX_CELLS = 365
    const val MIN_CELLS = 1

    /** Una unidad de moneda en centavos: el paso mínimo de cualquier casilla. */
    const val UNIT = 100L

    /** Paso de las casillas: unidades enteras, salvo metas de menos de una unidad (casos raros al recalcular). */
    fun stepFor(targetCents: Long, currency: AppCurrency): Long =
        if (targetCents >= UNIT) maxOf(currency.minimumStepCents, UNIT) else currency.minimumStepCents

    /** Redondea un monto a unidades enteras (mitad hacia arriba). */
    fun roundToUnit(cents: Long): Long = ((cents + UNIT / 2) / UNIT) * UNIT

    /** Ordena la tabla según el estilo: de mayor a menor si es [TableStyle.REVERSE]. */
    fun ordered(amounts: List<Long>, style: TableStyle): List<Long> =
        if (style == TableStyle.REVERSE) amounts.sortedDescending() else amounts

    /** Reto de 365 días: pesos 1..5 (73 días cada uno), repartidos en unidades enteras. */
    fun daily365(targetCents: Long, style: TableStyle, currency: AppCurrency): List<Long> {
        require(targetCents > 0) { "La meta debe ser mayor que cero" }
        if (targetCents / UNIT < MAX_CELLS) return weighted(targetCents, MAX_CELLS, style, currency)
        val weights = IntArray(MAX_CELLS) { it / 73 + 1 }
        val base = distribute(targetCents, weights, UNIT)
        return when (style) {
            TableStyle.PATTERN -> base.shuffled(Random(MAX_CELLS))
            else -> ordered(base, style)
        }
    }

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
    fun sequential(targetCents: Long, currency: AppCurrency, style: TableStyle = TableStyle.SEQUENTIAL): List<Long> =
        ordered(sequentialAscending(targetCents, currency), style)

    @Suppress("UNUSED_PARAMETER")
    private fun sequentialAscending(targetCents: Long, currency: AppCurrency): List<Long> {
        require(targetCents > 0) { "La meta debe ser mayor que cero" }
        val unit = UNIT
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
        val minStep = stepFor(targetCents, currency)
        val maxCells = (targetCents / minStep).coerceAtMost(MAX_CELLS.toLong()).toInt().coerceAtLeast(1)
        val cells = count.coerceIn(MIN_CELLS, maxCells)
        val weights = weightsFor(style, cells)
        val distributed = distribute(targetCents, weights, minStep)
        return if (style == TableStyle.PATTERN) distributed.shuffled(Random(seed)) else ordered(distributed, style)
    }

    /** Pesos crecientes 1..n o el patrón variado repetido. */
    fun weightsFor(style: TableStyle, count: Int): IntArray = when (style) {
        TableStyle.SEQUENTIAL, TableStyle.REVERSE -> IntArray(count) { it + 1 }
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
        style != TableStyle.PATTERN && count == null -> sequential(targetCents, currency, style)
        else -> weighted(targetCents, count ?: GoalTemplate.FREE.defaultCells, style, currency)
    }
}
