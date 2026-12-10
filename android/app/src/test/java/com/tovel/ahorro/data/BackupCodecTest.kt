package com.tovel.ahorro.data

import com.tovel.ahorro.data.backup.BackupCodec
import com.tovel.ahorro.data.backup.BackupResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCodecTest {
    private fun file(goals: String, version: Int = 1, app: String = "com.tovel.ahorro") =
        """{"app":"$app","version":$version,"exported_at":"2026-12-04T10:00:00Z","currency":"USD","goals":[$goals]}"""

    private val validGoal = """{"name":"Viaje","target_cents":300,"style":"SEQUENTIAL","template":"FREE","theme":"sage","icon":"flight",
        "created_at":"2026-12-01T10:00:00Z","cells":[100,200],
        "deposits":[{"amount_cents":100,"type":"CELL","date":"2026-12-02","created_at":"2026-12-02T10:00:00Z","cell_index":0}]}"""

    private fun reason(text: String) = (BackupCodec.decode(text) as BackupResult.Invalid).reason

    @Test
    fun valid() {
        val result = BackupCodec.decode(file(validGoal)) as BackupResult.Valid
        assertEquals(1, result.goals.size)
        assertEquals(0, result.goals.single().deposits.single().cellIndex)
    }

    @Test
    fun unknownFieldsAreIgnored() {
        assertTrue(BackupCodec.decode(file(validGoal.replace("\"name\"", "\"extra\":true,\"name\""))) is BackupResult.Valid)
    }

    @Test
    fun rejects_notJson_wrongApp_newerVersion() {
        assertEquals(BackupResult.Reason.NOT_JSON, reason("hola"))
        assertEquals(BackupResult.Reason.NOT_JSON, reason("{}"))
        assertEquals(BackupResult.Reason.WRONG_APP, reason(file(validGoal, app = "otra.app")))
        assertEquals(BackupResult.Reason.NEWER_VERSION, reason(file(validGoal, version = 99)))
        assertEquals(BackupResult.Reason.CORRUPT, reason(file(validGoal, version = 0)))
    }

    @Test
    fun rejects_corruptValues() {
        assertEquals(BackupResult.Reason.CORRUPT, reason(file(validGoal.replace("\"cells\":[100,200]", "\"cells\":[]"))))
        assertEquals(BackupResult.Reason.CORRUPT, reason(file(validGoal.replace("\"cells\":[100,200]", "\"cells\":[100,0]"))))
        assertEquals(BackupResult.Reason.CORRUPT, reason(file(validGoal.replace("\"target_cents\":300", "\"target_cents\":-5"))))
        assertEquals(BackupResult.Reason.CORRUPT, reason(file(validGoal.replace("\"cell_index\":0", "\"cell_index\":9"))))
        assertEquals(BackupResult.Reason.CORRUPT, reason(file(validGoal.replace("\"style\":\"SEQUENTIAL\"", "\"style\":\"RARO\""))))
        assertEquals(BackupResult.Reason.CORRUPT, reason(file(validGoal.replace("\"date\":\"2026-12-02\"", "\"date\":\"ayer\""))))
        assertEquals(BackupResult.Reason.CORRUPT, reason(file(validGoal.replace("\"name\":\"Viaje\"", "\"name\":\"  \""))))
        // Dos depósitos en la misma casilla.
        val dup = validGoal.replace(
            "\"cell_index\":0}]",
            "\"cell_index\":0},{\"amount_cents\":100,\"type\":\"CELL\",\"date\":\"2026-12-02\",\"created_at\":\"2026-12-02T10:00:00Z\",\"cell_index\":0}]",
        )
        assertEquals(BackupResult.Reason.CORRUPT, reason(file(dup)))
    }

    @Test
    fun tooManyCells_isRejected() {
        val cells = (1..366).joinToString(",") { "1" }
        assertEquals(BackupResult.Reason.CORRUPT, reason(file(validGoal.replace("[100,200]", "[$cells]"))))
    }

    @Test
    fun v2_categoryRemindersAndWithdrawals_roundTrip() {
        val now = java.time.Instant.parse("2026-12-09T12:00:00Z")
        val cells = listOf(com.tovel.ahorro.domain.Cell(1, 0, 500, 10), com.tovel.ahorro.domain.Cell(2, 1, 500, null))
        val deposits = listOf(
            com.tovel.ahorro.domain.Deposit(
                10,
                1,
                500,
                com.tovel.ahorro.domain.DepositType.CELL,
                java.time.LocalDate.of(2026, 12, 1),
                now,
                cellId = 1,
            ),
            com.tovel.ahorro.domain.Deposit(
                11,
                1,
                300,
                com.tovel.ahorro.domain.DepositType.INITIAL,
                java.time.LocalDate.of(2026, 12, 1),
                now,
            ),
            com.tovel.ahorro.domain.Deposit(
                12,
                1,
                -200,
                com.tovel.ahorro.domain.DepositType.WITHDRAWAL,
                java.time.LocalDate.of(2026, 12, 2),
                now,
                note = "Pasaje",
            ),
        )
        val goal = com.tovel.ahorro.domain.Goal(
            1, "Viaje", 1_000, com.tovel.ahorro.domain.TableStyle.REVERSE, com.tovel.ahorro.domain.GoalTemplate.FREE,
            com.tovel.ahorro.domain.GoalTheme.SAGE, com.tovel.ahorro.domain.GoalIcon.FLIGHT, null, null, null, false, now, now, 0,
            category = com.tovel.ahorro.domain.GoalCategory.TRAVEL, cells = cells, deposits = deposits,
            reminders = listOf(com.tovel.ahorro.domain.GoalReminder(1, 1, 0b10101, 1200, true)),
        )
        val text = BackupCodec.encode(listOf(goal), "USD", now)
        val result = BackupCodec.decode(text) as BackupResult.Valid
        val g = result.goals.single()
        org.junit.Assert.assertEquals("travel", g.goal.category)
        org.junit.Assert.assertEquals(com.tovel.ahorro.domain.TableStyle.REVERSE, g.goal.style)
        org.junit.Assert.assertEquals(1, g.reminders.size)
        org.junit.Assert.assertEquals(1200, g.reminders.single().minuteOfDay)
        org.junit.Assert.assertEquals(listOf(500L, 300L, -200L), g.deposits.map { it.deposit.amountCents })
    }
}
