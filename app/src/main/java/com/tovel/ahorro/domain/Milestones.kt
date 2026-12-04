package com.tovel.ahorro.domain

enum class Milestone(val percent: Int, val bit: Int) {
    HALF(50, 1),
    THREE_QUARTERS(75, 2),
    DONE(100, 4),
    ;

    fun reached(savedCents: Long, targetCents: Long): Boolean = targetCents > 0 && savedCents * 100 >= targetCents * percent

    fun amountCents(targetCents: Long): Long = Planning.ceilDiv(targetCents * percent, 100)

    companion object {
        /** El hito más alto alcanzado cuya animación todavía no se mostró. */
        fun newlyReached(savedCents: Long, targetCents: Long, seenMask: Int): Milestone? =
            entries.reversed().firstOrNull { it.reached(savedCents, targetCents) && (seenMask and it.bit) == 0 }

        /** Máscara con todos los hitos alcanzados (para marcar también los inferiores como vistos). */
        fun reachedMask(savedCents: Long, targetCents: Long): Int =
            entries.filter { it.reached(savedCents, targetCents) }.fold(0) { acc, m -> acc or m.bit }
    }
}
