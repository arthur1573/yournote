package com.yournote.yournote

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exports a note (title + content + timestamp) as a paginated A4 PDF.
 * Uses the platform PdfDocument API, so no third-party dependency is needed.
 */
object PdfExporter {

    private const val PAGE_WIDTH = 595  // A4 @ 72dpi (points)
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 48f
    private const val CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN
    private const val LINE_SPACING = 1.4f

    fun export(
        title: String,
        content: String,
        timestamp: Long,
        out: OutputStream,
        strings: Strings,
        imageDir: File? = null
    ) {
        val document = PdfDocument()
        try {
            var pageIndex = 1
            var page = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex).create()
            )
            var canvas: Canvas = page.canvas
            var y = MARGIN

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 22f
                typeface = Typeface.DEFAULT_BOLD
                color = Color.BLACK
            }
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 10f
                typeface = Typeface.DEFAULT
                color = Color.GRAY
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 12f
                typeface = Typeface.DEFAULT
                color = Color.BLACK
            }
            val dividerPaint = Paint().apply {
                strokeWidth = 0.8f
                color = Color.LTGRAY
            }

            fun ensureSpace(needed: Float) {
                if (y + needed > PAGE_HEIGHT - MARGIN) {
                    document.finishPage(page)
                    pageIndex++
                    page = document.startPage(
                        PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex).create()
                    )
                    canvas = page.canvas
                    y = MARGIN
                }
            }

            // Title (wrapped, bold)
            for (line in wrapText(title.ifBlank { strings.untitledNote }, titlePaint)) {
                ensureSpace(titlePaint.textSize * LINE_SPACING)
                canvas.drawText(line, MARGIN, y, titlePaint)
                y += titlePaint.textSize * LINE_SPACING
            }

            // Timestamp
            y += 6f
            val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                .format(Date(timestamp))
            ensureSpace(metaPaint.textSize * 2f)
            canvas.drawText("${strings.pdfSaved}: $dateStr", MARGIN, y, metaPaint)
            y += metaPaint.textSize * 2f

            // Divider
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, dividerPaint)
            y += 12f

            fun drawScaledImage(canvas: Canvas, bmp: Bitmap) {
                val scale = minOf(1f, CONTENT_WIDTH / bmp.width.toFloat())
                val w = bmp.width * scale
                val h = bmp.height * scale
                ensureSpace(h + 10f)
                canvas.drawBitmap(bmp, null, RectF(MARGIN, y, MARGIN + w, y + h), null)
                y += h + 10f
            }

            // Content (wrapped, auto paginated; inline images rendered)
            for (rawLine in content.split("\n")) {
                val mark = Regex("\\[img:([^\\]]+)\\]").find(rawLine)
                if (mark != null && imageDir != null) {
                    val file = File(imageDir, mark.groupValues[1])
                    if (file.exists()) {
                        val bmp = BitmapFactory.decodeFile(file.absolutePath)
                        if (bmp != null) {
                            drawScaledImage(canvas, bmp)
                            bmp.recycle()
                        }
                    }
                    // Text before/after the mark on the same line is kept.
                    val rest = rawLine.removeRange(mark.range.first, mark.range.last + 1)
                    for (line in wrapText(rest, bodyPaint)) {
                        ensureSpace(bodyPaint.textSize * LINE_SPACING)
                        canvas.drawText(line, MARGIN, y, bodyPaint)
                        y += bodyPaint.textSize * LINE_SPACING
                    }
                } else {
                    for (line in wrapText(rawLine, bodyPaint)) {
                        ensureSpace(bodyPaint.textSize * LINE_SPACING)
                        canvas.drawText(line, MARGIN, y, bodyPaint)
                        y += bodyPaint.textSize * LINE_SPACING
                    }
                }
            }

            document.finishPage(page)
            document.writeTo(out)
        } finally {
            document.close()
        }
    }

    private fun wrapText(text: String, paint: Paint): List<String> {
        if (text.isEmpty()) return listOf("")
        val lines = mutableListOf<String>()
        for (rawLine in text.split("\n")) {
            if (rawLine.isEmpty()) {
                lines.add("")
                continue
            }
            val current = StringBuilder()
            for (ch in rawLine) {
                if (current.isNotEmpty() && paint.measureText(current.toString() + ch) > CONTENT_WIDTH) {
                    lines.add(current.toString())
                    current.clear()
                }
                current.append(ch)
            }
            lines.add(current.toString())
        }
        return lines
    }
}
