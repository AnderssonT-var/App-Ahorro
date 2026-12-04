package com.tovel.ahorro.pdf

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.Cell
import com.tovel.ahorro.domain.Deposit
import com.tovel.ahorro.domain.DepositType
import com.tovel.ahorro.domain.Goal
import com.tovel.ahorro.domain.GoalIcon
import com.tovel.ahorro.domain.GoalTemplate
import com.tovel.ahorro.domain.GoalTheme
import com.tovel.ahorro.domain.TableStyle
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "es")
class PdfReportTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val today = LocalDate.of(2026, 12, 4)

    private fun goal(name: String, deposits: Int) = Goal(
        id = 1, name = name, targetCents = 137_800, style = TableStyle.SEQUENTIAL, template = GoalTemplate.WEEKS_52,
        theme = GoalTheme.OCEAN, icon = GoalIcon.FLIGHT, coverPath = null, motivation = "Playa", deadline = today.plusDays(30),
        archived = false, createdAt = Instant.EPOCH, updatedAt = Instant.EPOCH, milestonesSeen = 0,
        cells = (1..52).map { Cell(it.toLong(), it - 1, it * 100L, null) },
        deposits = (1..deposits).map {
            Deposit(it.toLong(), 1, 100, DepositType.MANUAL, today.minusDays(it.toLong()), Instant.EPOCH, "nota $it")
        },
    )

    @Test
    fun singleGoal_onePage_withSignature() = runTest {
        val doc = RecordingReportDocument()
        val file = PdfReportGenerator(context) { doc }.generate(listOf(goal("Viaje", 3)), AppCurrency.USD, today)
        assertTrue(file.exists() && file.length() > 0)
        assertTrue(file.name.startsWith("Ahorro-Viaje-2026-12-04"))
        assertEquals(1, doc.pages.size)
        val text = doc.pages.single()
        assertTrue(text.any { it.contains("Reporte de ahorro") })
        assertTrue(text.contains("Viaje"))
        assertTrue(text.any { it.contains("Desarrollado por A.T.") && it.contains("Página 1") })
        assertEquals(3, text.count { it.startsWith("nota ") })
    }

    @Test
    fun manyDeposits_paginate_andEveryPageIsSigned() = runTest {
        val doc = RecordingReportDocument()
        PdfReportGenerator(context) { doc }.generate(listOf(goal("Diario", 365), goal("Otro", 10)), AppCurrency.USD, today)
        assertTrue("Debe haber varias páginas", doc.pages.size > 5)
        doc.pages.forEachIndexed { i, page -> assertTrue(page.any { it.contains("Página ${i + 1}") }) }
        assertEquals(375, doc.pages.flatten().count { it.startsWith("nota ") })
        // Cada página con depósitos repite el encabezado de la tabla.
        assertTrue(doc.pages.drop(1).all { page -> page.contains("Fecha") || page.none { it.startsWith("nota ") } })
    }

    @Test
    fun goalWithoutDeposits() = runTest {
        val doc = RecordingReportDocument()
        PdfReportGenerator(context) { doc }.generate(listOf(goal("Vacía", 0)), AppCurrency.USD, today)
        assertTrue(doc.pages.single().contains("Sin depósitos registrados."))
    }
}
