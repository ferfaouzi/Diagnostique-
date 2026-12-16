package com.autoexpert.reports

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.OutputStream

/**
 * Renders a [ReportDocument] to an A4 PDF with Android's built-in PdfDocument (no network,
 * no third-party library). StaticLayout handles line wrapping and right-to-left Arabic.
 */
object PdfReportWriter {
    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 40f

    fun write(doc: ReportDocument, out: OutputStream) {
        val pdf = PdfDocument()
        val width = (PAGE_W - 2 * MARGIN).toInt()
        val align = if (doc.rtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
        var pageNo = 0
        var page: PdfDocument.Page? = null
        var y = 0f

        fun paint(style: LineStyle) = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            when (style) {
                LineStyle.TITLE -> { textSize = 20f; typeface = Typeface.DEFAULT_BOLD; color = Color.rgb(0x1E, 0x3A, 0x5F) }
                LineStyle.HEADING -> { textSize = 12f; typeface = Typeface.DEFAULT_BOLD; color = Color.rgb(0x26, 0x2B, 0x33) }
                LineStyle.TEXT, LineStyle.BULLET -> { textSize = 10.5f; color = Color.rgb(0x26, 0x2B, 0x33) }
                LineStyle.SMALL -> { textSize = 9f; color = Color.rgb(0x55, 0x5B, 0x66) }
                LineStyle.ALERT -> { textSize = 10.5f; typeface = Typeface.DEFAULT_BOLD; color = Color.rgb(0xB0, 0x1E, 0x1E) }
                LineStyle.OK -> { textSize = 10.5f; color = Color.rgb(0x1B, 0x6E, 0x3A) }
            }
        }

        fun finishPage() {
            page?.let { p ->
                val c = p.canvas
                val fp = paint(LineStyle.SMALL)
                val footerText = "${doc.footer}  –  $pageNo"
                val footer = StaticLayout.Builder.obtain(footerText, 0, footerText.length, fp, width).setAlignment(align).build()
                c.save(); c.translate(MARGIN, PAGE_H - MARGIN + 6); footer.draw(c); c.restore()
                pdf.finishPage(p)
            }
        }

        fun newPage() {
            finishPage()
            pageNo++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
            y = MARGIN
            val c = page!!.canvas
            val band = android.graphics.Paint().apply { color = Color.rgb(0x1E, 0x3A, 0x5F) }
            c.drawRect(0f, 0f, PAGE_W.toFloat(), 8f, band)
        }

        fun draw(text: String, style: LineStyle, indent: Float = 0f) {
            val p = paint(style)
            val prefix = if (style == LineStyle.BULLET) "• " else ""
            val content = prefix + text
            val layout = StaticLayout.Builder.obtain(content, 0, content.length, p, (width - indent).toInt())
                .setAlignment(align).setLineSpacing(1.5f, 1f).build()
            if (page == null || y + layout.height > PAGE_H - MARGIN - 20) newPage()
            val c = page!!.canvas
            c.save()
            c.translate(MARGIN + if (doc.rtl) 0f else indent, y)
            layout.draw(c)
            c.restore()
            y += layout.height + if (style == LineStyle.HEADING) 4f else 2f
        }

        newPage()
        draw(doc.title, LineStyle.TITLE)
        draw(doc.subtitle, LineStyle.SMALL)
        y += 8f
        for (s in doc.sections) {
            y += 6f
            if (y > PAGE_H - MARGIN - 80) newPage()
            val c = page!!.canvas
            val line = android.graphics.Paint().apply { color = Color.rgb(0x2F, 0x6F, 0xB2); strokeWidth = 1.2f }
            c.drawLine(MARGIN, y, PAGE_W - MARGIN, y, line)
            y += 4f
            draw(s.title, LineStyle.HEADING)
            s.lines.forEach { l -> draw(l.text, l.style, if (l.style == LineStyle.SMALL || l.style == LineStyle.BULLET) 10f else 0f) }
        }
        finishPage()
        pdf.writeTo(out)
        pdf.close()
    }
}
