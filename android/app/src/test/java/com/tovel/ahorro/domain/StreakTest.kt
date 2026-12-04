package com.tovel.ahorro.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class StreakTest {
    private val today = LocalDate.of(2026, 12, 4)

    @Test
    fun empty() {
        assertEquals(StreakInfo(0, 0, 0), Streak.compute(emptyList(), today))
    }

    @Test
    fun consecutiveDaysEndingToday() {
        val days = (0..4).map { today.minusDays(it.toLong()) }
        assertEquals(StreakInfo(5, 5, 5), Streak.compute(days, today))
    }

    @Test
    fun streakStaysAliveUntilDayEnds() {
        val days = (1..3).map { today.minusDays(it.toLong()) }
        assertEquals(3, Streak.compute(days, today).current)
    }

    @Test
    fun gapBreaksStreak_bestIsKept() {
        val days = listOf(today.minusDays(10), today.minusDays(9), today.minusDays(8), today.minusDays(7), today.minusDays(2))
        val info = Streak.compute(days, today)
        assertEquals(0, info.current)
        assertEquals(4, info.best)
        assertEquals(5, info.activeDays)
    }

    @Test
    fun duplicatesOnSameDayCountOnce() {
        val info = Streak.compute(listOf(today, today, today.minusDays(1)), today)
        assertEquals(StreakInfo(2, 2, 2), info)
    }

    @Test
    fun dayChange_atMidnight() {
        val days = listOf(today.minusDays(1), today)
        // Justo después de medianoche el "hoy" es el día siguiente: la racha sigue (último fue ayer).
        assertEquals(2, Streak.compute(days, today.plusDays(1)).current)
        // Un día más tarde ya se rompió.
        assertEquals(0, Streak.compute(days, today.plusDays(2)).current)
    }

    @Test
    fun timeZoneChange_usesLocalDaysStoredAtDepositTime() {
        // Depósito a las 23:30 en Guayaquil (UTC-5) = 04:30 UTC del día siguiente.
        val instant = Instant.parse("2026-12-04T04:30:00Z")
        val guayaquil = ZoneId.of("America/Guayaquil")
        val tokyo = ZoneId.of("Asia/Tokyo")
        val storedDay = instant.atZone(guayaquil).toLocalDate()
        assertEquals(LocalDate.of(2026, 12, 3), storedDay)
        // El usuario viaja a Tokio: el día guardado no cambia y "hoy" se calcula con la zona actual.
        val todayInTokyo = Instant.parse("2026-12-04T10:00:00Z").atZone(tokyo).toLocalDate()
        assertEquals(LocalDate.of(2026, 12, 4), todayInTokyo)
        assertEquals(1, Streak.compute(listOf(storedDay), todayInTokyo).current)
    }

    @Test
    fun futureDaysAreIgnored() {
        assertEquals(1, Streak.compute(listOf(today, today.plusDays(1)), today).current)
    }
}
