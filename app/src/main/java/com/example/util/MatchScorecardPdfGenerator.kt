package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.example.data.model.CricketMatch
import com.example.data.model.InningsState
import com.example.domain.CricketEngine
import com.example.domain.DlsAndSeries
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Generates a crisp multi-innings A4 PDF scorecard using native android.graphics.pdf.PdfDocument
 * and shares it via FileProvider (zero third-party dependencies, zero storage permissions).
 */
object MatchScorecardPdfGenerator {

    private const val PAGE_WIDTH = 595   // A4 @ 72 dpi
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2

    fun shareScorecardPdf(context: Context, match: CricketMatch): Boolean {
        return try {
            val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            val safeName = match.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "match" }
            val file = File(dir, "creaselive_scorecard_${safeName}_${System.currentTimeMillis()}.pdf")

            val doc = PdfDocument()
            try {
                renderDocument(doc, match)
                FileOutputStream(file).use { out -> doc.writeTo(out) }
            } finally {
                doc.close()
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "${match.title} — Full Scorecard")
                putExtra(Intent.EXTRA_TEXT, CricketEngine.formatShareSummary(match))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share Scorecard PDF").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun renderDocument(doc: PdfDocument, match: CricketMatch) {
        val snap = match.snapshot
        val accentHex = DlsAndSeries.parseColorHexOrNull(snap.teamAColorHex) ?: 0xFF0F6E56L
        val accentColor = accentHex.toInt()
        val inkColor = Color.rgb(20, 26, 24)
        val mutedColor = Color.rgb(92, 102, 98)
        val lineColor = Color.rgb(220, 226, 223)
        val softBg = Color.rgb(245, 247, 246)

        val inningsList = listOfNotNull(snap.innings1, snap.innings2)
        val pagesNeeded = inningsList.ifEmpty { listOf(snap.innings1) }

        pagesNeeded.forEachIndexed { idx, inn ->
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, idx + 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            var y = MARGIN

            // Header bar (accented with custom team color)
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
            canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 66f), 8f, 8f, headerPaint)

            val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(210, 255, 255, 255)
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 16f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(230, 255, 255, 255)
                textSize = 9.5f
            }

            val topLabel = buildString {
                append("CREASELIVE SCORECARD")
                if (snap.seriesName.isNotBlank()) append("  •  ${snap.seriesName.uppercase(Locale.US)}")
            }
            canvas.drawText(ellipsize(topLabel, brandPaint, CONTENT_WIDTH - 24f), MARGIN + 14f, y + 18f, brandPaint)
            canvas.drawText(ellipsize(match.title, titlePaint, CONTENT_WIDTH - 24f), MARGIN + 14f, y + 38f, titlePaint)
            val meta = "${match.formatEnum.label} • ${match.venue} • ${match.resultText}"
            canvas.drawText(ellipsize(meta, subPaint, CONTENT_WIDTH - 24f), MARGIN + 14f, y + 54f, subPaint)
            y += 82f

            // Innings summary strip
            val innAccent = (DlsAndSeries.parseColorHexOrNull(match.teamColorHexFor(inn.battingTeam)) ?: accentHex).toInt()
            val stripBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = softBg }
            canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 34f), 6f, 6f, stripBg)
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = innAccent }
            canvas.drawCircle(MARGIN + 14f, y + 17f, 4.5f, dotPaint)

            val innTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkColor
                textSize = 12.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val ord = if (inn.inningsNumber == 1) "1st Innings" else "2nd Innings"
            canvas.drawText(ellipsize("$ord — ${inn.battingTeam}", innTitlePaint, 320f), MARGIN + 26f, y + 21f, innTitlePaint)

            val scoreText = "${inn.runs}/${inn.wickets} (${inn.oversText} ov • RR ${String.format(Locale.US, "%.2f", inn.currentRunRate)})"
            val scorePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = innAccent
                textSize = 11.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(scoreText, PAGE_WIDTH - MARGIN - 12f, y + 21f, scorePaint)
            y += 48f

            // Batting table
            y = drawBattingTable(canvas, inn, y, inkColor, mutedColor, lineColor)
            y += 14f

            // Bowling table
            if (y < PAGE_HEIGHT - 160f) {
                y = drawBowlingTable(canvas, inn, y, inkColor, mutedColor, lineColor)
                y += 12f
            }

            // Fall of wickets
            if (inn.fallOfWickets.isNotEmpty() && y < PAGE_HEIGHT - 90f) {
                val secPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = inkColor
                    textSize = 10f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                canvas.drawText("FALL OF WICKETS", MARGIN, y, secPaint)
                y += 13f
                val fowPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = mutedColor
                    textSize = 8.5f
                }
                val fowLine = inn.fallOfWickets.joinToString("   ") {
                    "${it.wicketNumber}-${it.score} (${it.batterName}, ${it.overText})"
                }
                val maxChars = 98
                fowLine.chunked(maxChars).take(3).forEach { chunk ->
                    canvas.drawText(chunk, MARGIN, y, fowPaint)
                    y += 12f
                }
            }

            // Footer
            val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedColor
                textSize = 8f
            }
            val footLeft = "Scored live on CreaseLive" + if (snap.dlsAppliedTarget > 0) " • DLS Target ${snap.dlsAppliedTarget} (${snap.dlsRevisedOvers} ov)" else ""
            canvas.drawText(footLeft, MARGIN, PAGE_HEIGHT - 20f, footerPaint)
            val pageRight = TextPaint(footerPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("Page ${idx + 1} of ${pagesNeeded.size}", PAGE_WIDTH - MARGIN, PAGE_HEIGHT - 20f, pageRight)

            doc.finishPage(page)
        }
    }

    private fun drawBattingTable(
        canvas: Canvas,
        inn: InningsState,
        startY: Float,
        inkColor: Int,
        mutedColor: Int,
        lineColor: Int
    ): Float {
        var y = startY
        val colName = MARGIN
        val colDesc = MARGIN + 150f
        val colR = PAGE_WIDTH - MARGIN - 160f
        val colB = PAGE_WIDTH - MARGIN - 122f
        val col4 = PAGE_WIDTH - MARGIN - 86f
        val col6 = PAGE_WIDTH - MARGIN - 54f
        val colSR = PAGE_WIDTH - MARGIN - 4f

        val hdrPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val hdrRight = TextPaint(hdrPaint).apply { textAlign = Paint.Align.RIGHT }
        val linePaint = Paint().apply { color = lineColor; strokeWidth = 0.8f }

        canvas.drawText("BATTER", colName, y, hdrPaint)
        canvas.drawText("DISMISSAL", colDesc, y, hdrPaint)
        canvas.drawText("R", colR, y, hdrRight)
        canvas.drawText("B", colB, y, hdrRight)
        canvas.drawText("4s", col4, y, hdrRight)
        canvas.drawText("6s", col6, y, hdrRight)
        canvas.drawText("SR", colSR, y, hdrRight)
        y += 5f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 14f

        val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = inkColor; textSize = 9.2f }
        val cellBold = TextPaint(cellPaint).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val cellBoldRight = TextPaint(cellBold).apply { textAlign = Paint.Align.RIGHT }
        val cellMuted = TextPaint(cellPaint).apply { color = mutedColor; textSize = 8.2f }
        val cellRight = TextPaint(cellPaint).apply { textAlign = Paint.Align.RIGHT; color = mutedColor }

        inn.batters.take(14).forEach { b ->
            canvas.drawText(ellipsize(b.name, cellBold, 144f), colName, y, cellBold)
            val status = if (b.isOut) b.dismissalText else "not out"
            canvas.drawText(ellipsize(status, cellMuted, colR - colDesc - 28f), colDesc, y, cellMuted)
            canvas.drawText("${b.runs}", colR, y, cellBoldRight)
            canvas.drawText("${b.balls}", colB, y, cellRight)
            canvas.drawText("${b.fours}", col4, y, cellRight)
            canvas.drawText("${b.sixes}", col6, y, cellRight)
            canvas.drawText(String.format(Locale.US, "%.1f", b.strikeRate), colSR, y, cellRight)
            y += 17f
            canvas.drawLine(MARGIN, y - 11f, PAGE_WIDTH - MARGIN, y - 11f, linePaint)
        }

        // Extras & Total row
        val extrasTxt = "Extras: ${inn.extrasTotal} (wd ${inn.wides}, nb ${inn.noBalls}, b ${inn.byes}, lb ${inn.legByes}, p ${inn.penalties})"
        canvas.drawText(ellipsize(extrasTxt, cellMuted, CONTENT_WIDTH - 100f), colName, y, cellMuted)
        canvas.drawText("TOTAL ${inn.runs}/${inn.wickets}", colSR, y, cellBoldRight)
        y += 8f
        return y
    }

    private fun drawBowlingTable(
        canvas: Canvas,
        inn: InningsState,
        startY: Float,
        inkColor: Int,
        mutedColor: Int,
        lineColor: Int
    ): Float {
        var y = startY
        val colName = MARGIN
        val colO = PAGE_WIDTH - MARGIN - 160f
        val colM = PAGE_WIDTH - MARGIN - 122f
        val colR = PAGE_WIDTH - MARGIN - 86f
        val colW = PAGE_WIDTH - MARGIN - 54f
        val colE = PAGE_WIDTH - MARGIN - 4f

        val hdrPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val hdrRight = TextPaint(hdrPaint).apply { textAlign = Paint.Align.RIGHT }
        val linePaint = Paint().apply { color = lineColor; strokeWidth = 0.8f }

        canvas.drawText("BOWLER", colName, y, hdrPaint)
        canvas.drawText("O", colO, y, hdrRight)
        canvas.drawText("M", colM, y, hdrRight)
        canvas.drawText("R", colR, y, hdrRight)
        canvas.drawText("W", colW, y, hdrRight)
        canvas.drawText("ECON", colE, y, hdrRight)
        y += 5f
        canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
        y += 14f

        val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = inkColor; textSize = 9.2f }
        val cellBold = TextPaint(cellPaint).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val cellBoldRight = TextPaint(cellBold).apply { textAlign = Paint.Align.RIGHT }
        val cellRight = TextPaint(cellPaint).apply { textAlign = Paint.Align.RIGHT; color = mutedColor }

        inn.bowlers.take(12).forEach { bw ->
            canvas.drawText(ellipsize(bw.name, cellBold, 220f), colName, y, cellBold)
            canvas.drawText(bw.oversText, colO, y, cellRight)
            canvas.drawText("${bw.maidens}", colM, y, cellRight)
            canvas.drawText("${bw.runsConceded}", colR, y, cellRight)
            canvas.drawText("${bw.wickets}", colW, y, cellBoldRight)
            canvas.drawText(String.format(Locale.US, "%.2f", bw.economy), colE, y, cellRight)
            y += 17f
            canvas.drawLine(MARGIN, y - 11f, PAGE_WIDTH - MARGIN, y - 11f, linePaint)
        }
        return y
    }

    private fun ellipsize(text: String, paint: TextPaint, maxWidth: Float): String {
        if (maxWidth <= 0f) return ""
        return TextUtils.ellipsize(text, paint, maxWidth, TextUtils.TruncateAt.END).toString()
    }
}
