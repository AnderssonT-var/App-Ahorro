package com.tovel.ahorro.domain

/** Resultado de recalcular: casillas pendientes a actualizar, crear o borrar. */
data class RecalculationPlan(
    val updated: List<Pair<Long, Long>>,
    val removedCellIds: List<Long>,
    val addedAmounts: List<Long>,
    val newTargetCents: Long,
) {
    val pendingTotal: Long get() = updated.sumOf { it.second } + addedAmounts.sum()
}

sealed interface RecalculationResult {
    data class Ok(val plan: RecalculationPlan) : RecalculationResult
    data object BelowSaved : RecalculationResult
    data object Invalid : RecalculationResult
}

/**
 * "Recalcular": al cambiar la meta, solo se redistribuyen las casillas
 * pendientes. Las marcadas y todos los depósitos no se tocan. Las pendientes
 * pasan a sumar exactamente lo que falta (meta nueva − ahorrado).
 */
object Recalculator {
    fun plan(goal: Goal, newTargetCents: Long, currency: AppCurrency): RecalculationResult {
        if (newTargetCents <= 0 || newTargetCents > MAX_AMOUNT_CENTS) return RecalculationResult.Invalid
        val saved = goal.savedCents
        if (newTargetCents < saved) return RecalculationResult.BelowSaved
        val pending = goal.cells.filter { !it.isChecked }.sortedBy { it.position }
        val remaining = newTargetCents - saved
        if (remaining == 0L) {
            return RecalculationResult.Ok(RecalculationPlan(emptyList(), pending.map { it.id }, emptyList(), newTargetCents))
        }
        val checkedCount = goal.cells.size - pending.size
        val room = (TableGenerator.MAX_CELLS - checkedCount).coerceAtLeast(1)
        val desired = if (pending.isEmpty()) {
            if (goal.style != TableStyle.PATTERN) {
                TableGenerator.sequential(remaining, currency).size
            } else {
                GoalTemplate.FREE.defaultCells
            }
        } else {
            pending.size
        }
        val maxBySteps = (remaining / TableGenerator.stepFor(remaining, currency)).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val count = desired.coerceAtMost(room).coerceAtMost(maxBySteps).coerceAtLeast(1)
        val amounts = TableGenerator.weighted(remaining, count, goal.style, currency, seed = goal.id.toInt() + count)
        val updated = pending.take(count).mapIndexed { i, cell -> cell.id to amounts[i] }
        val removed = pending.drop(count).map { it.id }
        val added = if (count > pending.size) amounts.drop(pending.size) else emptyList()
        return RecalculationResult.Ok(RecalculationPlan(updated, removed, added, newTargetCents))
    }
}
