package com.tovel.ahorro.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.annotation.VisibleForTesting
import androidx.compose.ui.graphics.toArgb
import com.tovel.ahorro.R
import com.tovel.ahorro.domain.AppCurrency
import com.tovel.ahorro.domain.DepositType
import com.tovel.ahorro.domain.Goal
import com.tovel.ahorro.domain.MoneyFormatter
import com.tovel.ahorro.ui.theme.GoalPalette
import java.io.File
import java.io.OutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Documento de varias páginas. En el teléfono es [PdfDocument]; en pruebas, uno que registra lo dibujado. */
interface ReportDocument {
    fun startPage(width: Int, height: Int, number: Int): Canvas
    fun finishPage()
    fun writeTo(out: OutputStream)
    fun close()
}

class AndroidReportDocument : ReportDocument {
    private val document = PdfDocument()
    private var page: PdfDocument.Page? = null

    override fun startPage(width: Int, height: Int, number: Int): Canvas {
        val started = document.startPage(PdfDocument.PageInfo.Builder(width, height, number).create())
        page = started
        return started.canvas
    }

    override fun finishPage() {
        page?.let { document.finishPage(it) }
        page = null
    }

    override fun writeTo(out: OutputStream) = document.writeTo(out)
    override fun close() = document.close()
}

/**
 * Reporte PDF de una meta o de todas, dibujado con PdfDocument de Android.
 * Se genera fuera del hilo principal y se guarda en la caché para compartirlo.
 */
class PdfReportGenerator(
    private val context: Context,
    private val documentFactory: () -> ReportDocument = defaultFactory,
) {
    companion object {
        /** Se puede reemplazar en pruebas (Robolectric no implementa PdfDocument). */
        @VisibleForTesting
        var defaultFactory: () -> ReportDocument = { AndroidReportDocument() }
    }

    private val pageWidth = 595
    private val pageHeight = 842
    private val margin = 40f
    private val locale: Locale = context.resources.configuration.locales[0]
    private val dateFormat = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)

    private val titlePaint = paint(22f, bold = true, color = 0xFF1B1C1D.toInt())
    private val h2Paint = paint(15f, bold = true, color = 0xFF1B1C1D.toInt())
    private val bodyPaint = paint(10.5f, color = 0xFF1B1C1D.toInt())
    private val mutedPaint = paint(9.5f, color = 0xFF74777B.toInt())
    private val boldBody = paint(10.5f, bold = true, color = 0xFF1B1C1D.toInt())
    private val linePaint = Paint().apply {
        color = 0x14000000
        strokeWidth = 1f
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFECEFF2.toInt() }

    suspend fun generate(goals: List<Goal>, currency: AppCurrency, today: LocalDate): File = withContext(Dispatchers.IO) {
        val document = documentFactory()
        val writer = PageWriter(document)
        writer.newPage()
        writer.drawHeader(goals, currency, today)
        goals.forEachIndexed { index, goal ->
            if (index > 0) writer.space(18f)
            writer.drawGoal(goal, currency, today)
        }
        writer.finish()
        val dir = File(context.cacheDir, "reportes").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val name = if (goals.size == 1) {
            context.getString(R.string.pdf_file_name_goal, sanitize(goals.first().name), today.toString())
        } else {
            context.getString(R.string.pdf_file_name_all, today.toString())
        }
        val file = File(dir, "$name.pdf")
        file.outputStream().use { document.writeTo(it) }
        document.close()
        file
    }

    private fun sanitize(name: String): String = name.replace(Regex("[^\\p{L}\\p{Nd} _-]"), "").trim().ifEmpty { "meta" }.take(40)

    private inner class PageWriter(private val document: ReportDocument) {
        private var open = false
        private var canvas: Canvas? = null
        private var y = margin
        private var pageNumber = 0

        fun newPage() {
            finishPage()
            pageNumber++
            canvas = document.startPage(pageWidth, pageHeight, pageNumber)
            open = true
            y = margin
        }

        private fun finishPage() {
            if (!open) return
            val c = canvas!!
            val footer = context.getString(R.string.pdf_footer, pageNumber)
            c.drawText(footer, margin, pageHeight - 24f, mutedPaint)
            document.finishPage()
            open = false
        }

        fun finish() = finishPage()

        fun ensure(height: Float) {
            if (y + height > pageHeight - 56f) newPage()
        }

        fun space(h: Float) {
            y += h
        }

        fun drawHeader(goals: List<Goal>, currency: AppCurrency, today: LocalDate) {
            val c = canvas!!
            y += 22f
            c.drawText(context.getString(R.string.pdf_title), margin, y, titlePaint)
            y += 18f
            c.drawText(context.getString(R.string.pdf_generated, today.format(dateFormat)), margin, y, mutedPaint)
            y += 20f
            val saved = goals.sumOf { it.savedCents }
            val target = goals.sumOf { it.targetCents }
            c.drawText(
                context.getString(
                    R.string.pdf_summary,
                    MoneyFormatter.format(saved, currency, locale),
                    MoneyFormatter.format(target, currency, locale),
                ),
                margin,
                y,
                boldBody,
            )
            y += 14f
            c.drawText(context.resources.getQuantityString(R.plurals.pdf_goal_count, goals.size, goals.size), margin, y, mutedPaint)
            y += 12f
            c.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 14f
        }

        fun drawGoal(goal: Goal, currency: AppCurrency, today: LocalDate) {
            ensure(130f)
            var c = canvas!!
            val tint = GoalPalette.of(goal.theme).tint.toArgb()
            y += 16f
            c.drawText(goal.name, margin, y, h2Paint)
            y += 16f
            goal.motivation?.let {
                c.drawText("“$it”", margin, y, mutedPaint)
                y += 14f
            }
            val line = context.getString(
                R.string.pdf_goal_line,
                MoneyFormatter.format(goal.savedCents, currency, locale),
                MoneyFormatter.format(goal.targetCents, currency, locale),
                MoneyFormatter.format(goal.remainingCents, currency, locale),
            )
            c.drawText(line, margin, y, bodyPaint)
            y += 12f
            val barTop = y
            val barRect = RectF(margin, barTop, pageWidth - margin - 50f, barTop + 9f)
            c.drawRoundRect(barRect, 5f, 5f, trackPaint)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tint }
            if (goal.progress > 0f) {
                c.drawRoundRect(
                    RectF(barRect.left, barRect.top, barRect.left + barRect.width() * goal.progress, barRect.bottom),
                    5f,
                    5f,
                    fill,
                )
            }
            c.drawText("${goal.percent}%", pageWidth - margin - 40f, barTop + 9f, boldBody)
            y += 24f
            val cellsText = context.getString(R.string.pdf_cells, goal.checkedCells, goal.cells.size)
            val deadlineText = goal.deadline?.let { context.getString(R.string.pdf_deadline, it.format(dateFormat)) } ?: ""
            c.drawText("$cellsText   $deadlineText", margin, y, mutedPaint)
            y += 18f
            if (goal.deposits.isEmpty()) {
                c.drawText(context.getString(R.string.pdf_no_deposits), margin, y, mutedPaint)
                y += 14f
                return
            }
            val cellNumber = goal.cells.mapIndexed { i, cell -> cell.id to i + 1 }.toMap()
            drawTableHeader()
            for (deposit in goal.deposits) {
                ensure(16f)
                if (canvas !== c) {
                    c = canvas!!
                    drawTableHeader()
                }
                c.drawText(deposit.date.format(dateFormat), margin, y, bodyPaint)
                val type = when (deposit.type) {
                    DepositType.CELL -> cellNumber[deposit.cellId]?.let { context.getString(R.string.deposit_cell_n, it) }
                        ?: context.getString(R.string.deposit_type_cell)
                    DepositType.MANUAL -> context.getString(R.string.deposit_type_manual)
                    DepositType.QUICK -> context.getString(R.string.deposit_type_quick)
                    DepositType.SCHEDULED -> context.getString(R.string.deposit_type_scheduled)
                    DepositType.WITHDRAWAL -> context.getString(R.string.deposit_type_withdrawal)
                    DepositType.INITIAL -> context.getString(R.string.deposit_type_initial)
                }
                c.drawText(type, margin + 110f, y, bodyPaint)
                deposit.note?.let { c.drawText(ellipsize(it, 34), margin + 220f, y, mutedPaint) }
                val amount = MoneyFormatter.format(deposit.amountCents, currency, locale)
                c.drawText(amount, pageWidth - margin - boldBody.measureText(amount), y, boldBody)
                y += 15f
            }
        }

        private fun drawTableHeader() {
            val c = canvas!!
            ensure(20f)
            c.drawText(context.getString(R.string.pdf_col_date), margin, y, mutedPaint)
            c.drawText(context.getString(R.string.pdf_col_type), margin + 110f, y, mutedPaint)
            c.drawText(context.getString(R.string.pdf_col_note), margin + 220f, y, mutedPaint)
            val amountLabel = context.getString(R.string.pdf_col_amount)
            c.drawText(amountLabel, pageWidth - margin - mutedPaint.measureText(amountLabel), y, mutedPaint)
            y += 6f
            c.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 13f
        }
    }

    private fun ellipsize(text: String, max: Int) = if (text.length <= max) text else text.take(max - 1) + "…"

    private fun paint(size: Float, bold: Boolean = false, color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }
}
