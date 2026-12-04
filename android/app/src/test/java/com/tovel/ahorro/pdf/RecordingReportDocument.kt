package com.tovel.ahorro.pdf

import android.graphics.Canvas
import android.graphics.Paint
import java.io.OutputStream

/** Documento de prueba: guarda el texto dibujado en cada página. */
class RecordingReportDocument : ReportDocument {
    val pages = mutableListOf<MutableList<String>>()

    private inner class RecordingCanvas(private val sink: MutableList<String>) : Canvas() {
        override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
            sink += text
        }
    }

    override fun startPage(width: Int, height: Int, number: Int): Canvas {
        val texts = mutableListOf<String>()
        pages += texts
        return RecordingCanvas(texts)
    }

    override fun finishPage() = Unit
    override fun writeTo(out: OutputStream) = out.write("%PDF-1.4 prueba".toByteArray())
    override fun close() = Unit
}
