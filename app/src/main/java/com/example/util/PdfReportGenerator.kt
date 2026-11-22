package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.model.CALCULATION_MODE_FIXED_DAILY
import com.example.data.model.MessSummary
import com.example.data.model.Utility
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportGenerator {

    data class SavedPdfResult(
        val cacheFile: File,
        val uri: Uri,
        val savedToDownloads: Boolean,
        val fileName: String
    )

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val LEFT_MARGIN = 32f
    private const val RIGHT_MARGIN = 563f
    private const val CONTENT_WIDTH = RIGHT_MARGIN - LEFT_MARGIN // 531pt
    private const val MAX_CONTENT_Y = 780f

    private fun buildLayout(
        text: String,
        paint: TextPaint,
        maxWidth: Float,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): StaticLayout {
        val safeWidth = maxWidth.toInt().coerceAtLeast(1)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            StaticLayout.Builder.obtain(text, 0, text.length, paint, safeWidth)
                .setAlignment(alignment)
                .setLineSpacing(1.5f, 1.1f)
                .setIncludePad(false)
                .build()
        } else {
            @Suppress("DEPRECATION")
            StaticLayout(text, paint, safeWidth, alignment, 1.1f, 1.5f, false)
        }
    }

    private fun drawWrapped(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        maxWidth: Float,
        paint: TextPaint,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): Float {
        if (text.isEmpty()) return 0f
        val layout = buildLayout(text, paint, maxWidth, alignment)
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    private fun measureWrappedHeight(
        text: String,
        maxWidth: Float,
        paint: TextPaint
    ): Float {
        if (text.isEmpty()) return 0f
        return buildLayout(text, paint, maxWidth).height.toFloat()
    }

    private fun drawFooter(canvas: Canvas, messName: String, generatedAt: String, pageNum: Int, normalType: Typeface) {
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(210, 218, 214)
            strokeWidth = 0.8f
        }
        canvas.drawLine(LEFT_MARGIN, 804f, RIGHT_MARGIN, 804f, linePaint)

        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8f
            typeface = normalType
        }
        drawWrapped(
            canvas,
            "$messName • Generated: $generatedAt",
            LEFT_MARGIN,
            811f,
            CONTENT_WIDTH - 65f,
            footerPaint
        )
        drawWrapped(
            canvas,
            "Page $pageNum",
            RIGHT_MARGIN - 60f,
            811f,
            60f,
            footerPaint,
            Layout.Alignment.ALIGN_OPPOSITE
        )
    }

    /**
     * Generates a clean, multi-page, non-clipping monthly PDF report for the entire mess
     * with serial numbers, full wrapped text, and both Cash + Rice Pot final settlements.
     */
    fun generateMonthlyReport(
        context: Context,
        messName: String,
        month: String,
        summary: MessSummary,
        utilities: List<Utility>
    ): File {
        val reportsDir = File(context.cacheDir, "reports")
        if (!reportsDir.exists()) reportsDir.mkdirs()

        val fileName = "Meal_Management_Report_${month.replace("-", "_")}.pdf"
        val pdfFile = File(reportsDir, fileName)

        val document = PdfDocument()
        val boldType = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val normalType = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        val generatedAt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

        fun drawMonthlyTableHeader(canvas: Canvas, y: Float): Float {
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(13, 104, 59) }
            canvas.drawRect(LEFT_MARGIN, y, RIGHT_MARGIN, y + 24f, headerPaint)

            val hText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 8f
                typeface = boldType
            }
            drawWrapped(canvas, "SL", 36f, y + 7f, 20f, hText)
            drawWrapped(canvas, "MEMBER", 58f, y + 7f, 104f, hText)
            drawWrapped(canvas, "MEALS", 164f, y + 7f, 36f, hText)
            drawWrapped(canvas, "POTS (D/E)", 202f, y + 7f, 60f, hText)
            drawWrapped(canvas, "COST", 264f, y + 7f, 52f, hText)
            drawWrapped(canvas, "JOMA TK", 318f, y + 7f, 54f, hText)
            drawWrapped(canvas, "CASH RESULT", 374f, y + 7f, 94f, hText)
            drawWrapped(canvas, "RICE RESULT", 470f, y + 7f, 90f, hText)
            return y + 24f
        }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        // Header Banner
        paint.color = Color.rgb(13, 104, 59)
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 88f, paint)

        textPaint.color = Color.WHITE
        textPaint.textSize = 19f
        textPaint.typeface = boldType
        val titleH = drawWrapped(canvas, messName, LEFT_MARGIN, 20f, CONTENT_WIDTH, textPaint)

        textPaint.textSize = 10.5f
        textPaint.typeface = normalType
        val modeLabel = if (summary.calculationMode == CALCULATION_MODE_FIXED_DAILY) {
            "Fixed Package"
        } else {
            "Bazaar Rate"
        }
        drawWrapped(
            canvas,
            "Monthly Mess Statement • Month: $month • Mode: $modeLabel • $generatedAt",
            LEFT_MARGIN,
            24f + titleH,
            CONTENT_WIDTH,
            textPaint
        )

        // Executive Summary Cards
        var yPos = 102f
        paint.color = Color.rgb(240, 246, 243)
        canvas.drawRoundRect(LEFT_MARGIN, yPos, RIGHT_MARGIN, yPos + 58f, 8f, 8f, paint)
        paint.style = Paint.Style.STROKE
        paint.color = Color.rgb(203, 222, 212)
        paint.strokeWidth = 1f
        canvas.drawRoundRect(LEFT_MARGIN, yPos, RIGHT_MARGIN, yPos + 58f, 8f, 8f, paint)
        paint.style = Paint.Style.FILL

        val kpiCols = listOf(42f, 174f, 306f, 438f)
        val kpiLabels = listOf("TOTAL MEALS", "TOTAL BAZAAR", "MEAL RATE", "RICE STOCK LEFT")
        val kpiValues = listOf(
            String.format(Locale.US, "%.1f", summary.totalMeals),
            String.format(Locale.US, "Tk %.1f", summary.totalBazaarCost),
            String.format(Locale.US, "Tk %.2f", summary.mealRate),
            String.format(Locale.US, "%.1f pots", summary.remainingMessPots)
        )
        for (i in 0..3) {
            textPaint.color = Color.rgb(71, 85, 105)
            textPaint.textSize = 8f
            textPaint.typeface = boldType
            drawWrapped(canvas, kpiLabels[i], kpiCols[i], yPos + 12f, 120f, textPaint)

            textPaint.color = Color.rgb(13, 104, 59)
            textPaint.textSize = 13f
            drawWrapped(canvas, kpiValues[i], kpiCols[i], yPos + 28f, 120f, textPaint)
        }

        // Section Heading
        yPos += 74f
        textPaint.color = Color.rgb(15, 23, 42)
        textPaint.textSize = 10.5f
        textPaint.typeface = boldType
        yPos += drawWrapped(
            canvas,
            "MEMBER-WISE SERIAL STATEMENT (${summary.memberSummaries.size} MEMBERS)",
            LEFT_MARGIN,
            yPos,
            CONTENT_WIDTH,
            textPaint
        ) + 6f

        yPos = drawMonthlyTableHeader(canvas, yPos)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            strokeWidth = 0.6f
        }

        summary.memberSummaries.forEachIndexed { idx, m ->
            val sl = "${idx + 1}"
            val memberLabel = if (m.member.roomNumber.isNotBlank()) {
                "${m.member.name} (${m.member.roomNumber})"
            } else {
                m.member.name
            }
            val cashResultText = when {
                m.netBalance > 0 -> String.format(Locale.US, "+Tk %.0f Back", m.netBalance)
                m.netBalance < 0 -> String.format(Locale.US, "-Tk %.0f Give", -m.netBalance)
                else -> "Tk 0 Settled"
            }
            val riceResultText = when {
                m.remainingPots > 0.0 -> String.format(Locale.US, "+%.1f p Back", m.remainingPots)
                m.remainingPots < 0.0 -> String.format(Locale.US, "-%.1f p Give", -m.remainingPots)
                else -> "0.0 p Equal"
            }

            textPaint.textSize = 8.5f
            textPaint.typeface = normalType
            val nameH = measureWrappedHeight(memberLabel, 104f, textPaint)
            val cashH = measureWrappedHeight(cashResultText, 94f, textPaint)
            val riceH = measureWrappedHeight(riceResultText, 90f, textPaint)
            val rowHeight = maxOf(22f, maxOf(nameH, maxOf(cashH, riceH)) + 10f)

            if (yPos + rowHeight > MAX_CONTENT_Y) {
                drawFooter(canvas, messName, generatedAt, pageNumber, normalType)
                document.finishPage(page)

                pageNumber += 1
                page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas

                textPaint.color = Color.rgb(13, 104, 59)
                textPaint.textSize = 10.5f
                textPaint.typeface = boldType
                drawWrapped(canvas, "$messName — Member Breakdown (Continued)", LEFT_MARGIN, 28f, CONTENT_WIDTH, textPaint)
                yPos = drawMonthlyTableHeader(canvas, 46f)
            }

            if (idx % 2 == 1) {
                paint.color = Color.rgb(248, 250, 252)
                canvas.drawRect(LEFT_MARGIN, yPos, RIGHT_MARGIN, yPos + rowHeight, paint)
            }

            val topPad = yPos + 5f
            textPaint.textSize = 8.5f
            textPaint.typeface = boldType
            textPaint.color = Color.rgb(71, 85, 105)
            drawWrapped(canvas, sl, 36f, topPad, 20f, textPaint)

            textPaint.typeface = normalType
            textPaint.color = Color.rgb(15, 23, 42)
            drawWrapped(canvas, memberLabel, 58f, topPad, 104f, textPaint)
            drawWrapped(canvas, String.format(Locale.US, "%.1f", m.totalMeals), 164f, topPad, 36f, textPaint)
            drawWrapped(
                canvas,
                String.format(Locale.US, "%.0f/%.1f", m.member.potDeposits, m.totalPotsConsumed),
                202f,
                topPad,
                60f,
                textPaint
            )
            drawWrapped(canvas, String.format(Locale.US, "Tk %.0f", m.totalCost), 264f, topPad, 52f, textPaint)
            drawWrapped(canvas, String.format(Locale.US, "Tk %.0f", m.cashDeposited), 318f, topPad, 54f, textPaint)

            textPaint.typeface = boldType
            textPaint.color = when {
                m.netBalance > 0 -> Color.rgb(22, 163, 74)
                m.netBalance < 0 -> Color.rgb(220, 38, 38)
                else -> Color.rgb(71, 85, 105)
            }
            drawWrapped(canvas, cashResultText, 374f, topPad, 94f, textPaint)

            textPaint.color = when {
                m.remainingPots > 0.0 -> Color.rgb(2, 132, 199)
                m.remainingPots < 0.0 -> Color.rgb(220, 38, 38)
                else -> Color.rgb(71, 85, 105)
            }
            drawWrapped(canvas, riceResultText, 470f, topPad, 90f, textPaint)

            yPos += rowHeight
            canvas.drawLine(LEFT_MARGIN, yPos, RIGHT_MARGIN, yPos, borderPaint)
        }

        // Shared Utilities Section (Serial Numbered, Full Wrap, Multi-Page Safe)
        yPos += 16f
        if (yPos + 40f > MAX_CONTENT_Y) {
            drawFooter(canvas, messName, generatedAt, pageNumber, normalType)
            document.finishPage(page)
            pageNumber += 1
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            yPos = 32f
        }

        textPaint.color = Color.rgb(13, 104, 59)
        textPaint.textSize = 10f
        textPaint.typeface = boldType
        yPos += drawWrapped(
            canvas,
            "SHARED UTILITIES (Total: Tk ${String.format(Locale.US, "%.1f", summary.totalUtilityCost)} | Per Member: Tk ${String.format(Locale.US, "%.2f", summary.perMemberUtility)})",
            LEFT_MARGIN,
            yPos,
            CONTENT_WIDTH,
            textPaint
        ) + 6f

        if (utilities.isEmpty()) {
            textPaint.color = Color.rgb(100, 116, 139)
            textPaint.textSize = 8.5f
            textPaint.typeface = normalType
            yPos += drawWrapped(canvas, "No shared utility bills recorded for this period.", LEFT_MARGIN, yPos, CONTENT_WIDTH, textPaint)
        } else {
            utilities.forEachIndexed { idx, u ->
                val utilLine = "${idx + 1}. [${u.month}] ${u.title} (${u.category}) — Tk ${String.format(Locale.US, "%.1f", u.amount)}"
                textPaint.textSize = 8.5f
                textPaint.typeface = normalType
                val lineH = measureWrappedHeight(utilLine, CONTENT_WIDTH - 12f, textPaint) + 5f

                if (yPos + lineH > MAX_CONTENT_Y) {
                    drawFooter(canvas, messName, generatedAt, pageNumber, normalType)
                    document.finishPage(page)
                    pageNumber += 1
                    page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    yPos = 32f
                }

                textPaint.color = Color.rgb(51, 65, 85)
                yPos += drawWrapped(canvas, utilLine, LEFT_MARGIN + 6f, yPos, CONTENT_WIDTH - 12f, textPaint) + 4f
            }
        }

        drawFooter(canvas, messName, generatedAt, pageNumber, normalType)
        document.finishPage(page)

        FileOutputStream(pdfFile).use { out -> document.writeTo(out) }
        document.close()
        return pdfFile
    }

    /**
     * Generates a neatly formatted, serial-numbered multi-page personal statement PDF
     * with wrapped text (zero clipping) and clear Cash + Rice Pot final settlements.
     */
    fun generateMemberFullStatementPdf(
        context: Context,
        messName: String,
        statement: MessCalculator.MemberFullStatement
    ): File {
        val reportsDir = File(context.cacheDir, "reports")
        if (!reportsDir.exists()) reportsDir.mkdirs()

        val safeName = statement.member.name
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .ifBlank { "Member" }
            .take(30)
        val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val fileName = "${safeName}_Full_Statement_${dateStamp}.pdf"
        val pdfFile = File(reportsDir, fileName)

        val document = PdfDocument()
        val boldType = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val normalType = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        val generatedAt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

        fun drawDailyTableHeader(canvas: Canvas, y: Float): Float {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(13, 104, 59) }
            canvas.drawRect(LEFT_MARGIN, y, RIGHT_MARGIN, y + 22f, bgPaint)

            val hText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 8.2f
                typeface = boldType
            }
            drawWrapped(canvas, "SL", 38f, y + 6f, 26f, hText)
            drawWrapped(canvas, "DATE", 68f, y + 6f, 88f, hText)
            drawWrapped(canvas, "BREAKFAST", 160f, y + 6f, 58f, hText)
            drawWrapped(canvas, "LUNCH", 224f, y + 6f, 48f, hText)
            drawWrapped(canvas, "DINNER", 278f, y + 6f, 50f, hText)
            drawWrapped(canvas, "TOTAL", 334f, y + 6f, 48f, hText)
            drawWrapped(canvas, "TYPE", 388f, y + 6f, 70f, hText)
            drawWrapped(canvas, "COST (TK)", 466f, y + 6f, 90f, hText)
            return y + 22f
        }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        // Header Banner
        paint.color = Color.rgb(13, 104, 59)
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 92f, paint)

        textPaint.color = Color.WHITE
        textPaint.textSize = 19f
        textPaint.typeface = boldType
        val messH = drawWrapped(canvas, messName, LEFT_MARGIN, 18f, CONTENT_WIDTH, textPaint)

        textPaint.textSize = 11f
        textPaint.typeface = normalType
        val subH = drawWrapped(
            canvas,
            "Personal Meal & Final Account Statement",
            LEFT_MARGIN,
            22f + messH,
            CONTENT_WIDTH,
            textPaint
        )

        val periodLabel = if (statement.totalActiveDays > 0) {
            "Active Period: ${statement.startDate} to ${statement.endDate} (${statement.totalActiveDays} days)"
        } else {
            "Active Period: No meal entries recorded yet"
        }
        textPaint.textSize = 9.2f
        drawWrapped(canvas, periodLabel, LEFT_MARGIN, 25f + messH + subH, CONTENT_WIDTH, textPaint)

        // Member Identity Box
        var yPos = 104f
        val roomInfo = if (statement.member.roomNumber.isNotBlank()) "  •  Room: ${statement.member.roomNumber}" else ""
        val phoneInfo = if (statement.member.phone.isNotBlank()) statement.member.phone else "Not saved"
        val statusInfo = if (statement.member.active) "Active Member" else "Inactive"

        textPaint.textSize = 12.5f
        textPaint.typeface = boldType
        val idTitleH = measureWrappedHeight("${statement.member.name}$roomInfo", CONTENT_WIDTH - 24f, textPaint)
        textPaint.textSize = 9f
        textPaint.typeface = normalType
        val idSubH = measureWrappedHeight("Phone: $phoneInfo  |  Status: $statusInfo  |  Date: $generatedAt", CONTENT_WIDTH - 24f, textPaint)
        val idBoxH = idTitleH + idSubH + 20f

        paint.color = Color.rgb(244, 247, 245)
        canvas.drawRoundRect(LEFT_MARGIN, yPos, RIGHT_MARGIN, yPos + idBoxH, 8f, 8f, paint)

        textPaint.color = Color.rgb(20, 30, 24)
        textPaint.textSize = 12.5f
        textPaint.typeface = boldType
        drawWrapped(canvas, "${statement.member.name}$roomInfo", 44f, yPos + 8f, CONTENT_WIDTH - 24f, textPaint)

        textPaint.color = Color.rgb(80, 90, 84)
        textPaint.textSize = 9f
        textPaint.typeface = normalType
        drawWrapped(
            canvas,
            "Phone: $phoneInfo  |  Status: $statusInfo  |  Date: $generatedAt",
            44f,
            yPos + 12f + idTitleH,
            CONTENT_WIDTH - 24f,
            textPaint
        )

        // Final Settlement Highlight Box (Cash & Rice Pots Clearly Stated)
        yPos += idBoxH + 10f
        val cashSettlementLabel = when {
            statement.netBalance > 0 ->
                String.format(Locale.US, "+Tk %.1f (Member Gets Back)", statement.netBalance)
            statement.netBalance < 0 ->
                String.format(Locale.US, "-Tk %.1f (Pay to Manager)", -statement.netBalance)
            else -> "Tk 0.0 (Settled)"
        }
        val riceSettlementLabel = when {
            statement.remainingPots > 0.0 ->
                String.format(Locale.US, "+%.1f pots (Member Gets Back)", statement.remainingPots)
            statement.remainingPots < 0.0 ->
                String.format(Locale.US, "-%.1f pots (Give to Manager)", -statement.remainingPots)
            else -> "0.0 pots (Settled)"
        }

        textPaint.textSize = 11.5f
        textPaint.typeface = boldType
        val cashH = measureWrappedHeight(cashSettlementLabel, 245f, textPaint)
        val riceH = measureWrappedHeight(riceSettlementLabel, 245f, textPaint)
        val settlementBoxH = maxOf(66f, 44f + maxOf(cashH, riceH))
        paint.color = Color.rgb(236, 253, 245)
        canvas.drawRoundRect(LEFT_MARGIN, yPos, RIGHT_MARGIN, yPos + settlementBoxH, 8f, 8f, paint)
        paint.style = Paint.Style.STROKE
        paint.color = Color.rgb(16, 185, 129)
        paint.strokeWidth = 1.4f
        canvas.drawRoundRect(LEFT_MARGIN, yPos, RIGHT_MARGIN, yPos + settlementBoxH, 8f, 8f, paint)
        paint.style = Paint.Style.FILL

        textPaint.color = Color.rgb(6, 95, 70)
        textPaint.textSize = 9f
        textPaint.typeface = boldType
        drawWrapped(canvas, "FINAL SETTLEMENT RESULT", 44f, yPos + 9f, 240f, textPaint)

        textPaint.textSize = 8.2f
        textPaint.color = Color.rgb(71, 85, 105)
        drawWrapped(canvas, "CASH SETTLEMENT", 44f, yPos + 26f, 230f, textPaint)
        drawWrapped(canvas, "RICE POT SETTLEMENT", 305f, yPos + 26f, 245f, textPaint)

        textPaint.textSize = 11.5f
        textPaint.typeface = boldType
        textPaint.color = when {
            statement.netBalance > 0 -> Color.rgb(22, 163, 74)
            statement.netBalance < 0 -> Color.rgb(220, 38, 38)
            else -> Color.rgb(30, 41, 59)
        }
        drawWrapped(canvas, cashSettlementLabel, 44f, yPos + 39f, 245f, textPaint)

        textPaint.color = when {
            statement.remainingPots > 0.0 -> Color.rgb(2, 132, 199)
            statement.remainingPots < 0.0 -> Color.rgb(220, 38, 38)
            else -> Color.rgb(30, 41, 59)
        }
        drawWrapped(canvas, riceSettlementLabel, 305f, yPos + 39f, 245f, textPaint)

        // Numbered Account Summary Box (Wrapped cleanly via StaticLayout — Zero Overflow)
        yPos += settlementBoxH + 10f
        val rateLine = if (statement.calculationMode == CALCULATION_MODE_FIXED_DAILY) {
            String.format(
                Locale.US,
                "3. Billing Mode: Fixed Daily Package (Full = Tk %.0f, Half = Tk %.0f) • Meal Cost = Tk %.1f",
                statement.fullMealRate,
                statement.partialMealRate,
                statement.mealCost
            )
        } else {
            String.format(
                Locale.US,
                "3. Billing Mode: Bazaar Rate (Tk %.2f/meal) • Meal Cost = Tk %.1f",
                statement.effectiveMealRate,
                statement.mealCost
            )
        }
        val summaryRows = listOf(
            String.format(
                Locale.US,
                "1. Rice Pots: Deposited = %.1f pots | Consumed = %.1f pots | Final = %+.1f pots",
                statement.member.potDeposits,
                statement.totalPotsConsumed,
                statement.remainingPots
            ),
            String.format(
                Locale.US,
                "2. Meals Eaten: Breakfast = %.1f | Lunch = %.1f | Dinner = %.1f | Total = %.1f meals",
                statement.totalBreakfast,
                statement.totalLunch,
                statement.totalDinner,
                statement.totalMeals
            ),
            rateLine,
            String.format(
                Locale.US,
                "4. Financials: Cash Deposited = Tk %.1f | Meal Tk %.1f + Utility Tk %.1f = Total Cost Tk %.1f",
                statement.cashDeposited,
                statement.mealCost,
                statement.utilityShare,
                statement.totalCost
            )
        )

        textPaint.textSize = 8.8f
        textPaint.typeface = normalType
        val summaryWrapWidth = CONTENT_WIDTH - 24f
        val lineHeights = summaryRows.map { measureWrappedHeight(it, summaryWrapWidth, textPaint) }
        val summaryBoxH = 26f + lineHeights.sum() + (summaryRows.size * 5f) + 6f

        paint.color = Color.rgb(248, 250, 249)
        canvas.drawRoundRect(LEFT_MARGIN, yPos, RIGHT_MARGIN, yPos + summaryBoxH, 8f, 8f, paint)
        paint.style = Paint.Style.STROKE
        paint.color = Color.rgb(214, 224, 218)
        paint.strokeWidth = 1f
        canvas.drawRoundRect(LEFT_MARGIN, yPos, RIGHT_MARGIN, yPos + summaryBoxH, 8f, 8f, paint)
        paint.style = Paint.Style.FILL

        textPaint.color = Color.rgb(13, 104, 59)
        textPaint.textSize = 9.5f
        textPaint.typeface = boldType
        drawWrapped(canvas, "COMPLETE ACCOUNT BREAKDOWN", 44f, yPos + 9f, summaryWrapWidth, textPaint)

        var sumY = yPos + 25f
        textPaint.color = Color.rgb(40, 46, 42)
        textPaint.textSize = 8.8f
        textPaint.typeface = normalType
        summaryRows.forEach { row ->
            val h = drawWrapped(canvas, row, 44f, sumY, summaryWrapWidth, textPaint)
            sumY += h + 5f
        }

        // Daily Log Section Title
        yPos += summaryBoxH + 16f
        textPaint.color = Color.rgb(20, 30, 24)
        textPaint.textSize = 10.5f
        textPaint.typeface = boldType
        yPos += drawWrapped(
            canvas,
            "DAY-BY-DAY SERIAL MEAL & COST LOG (${statement.dailyLines.size} DAYS)",
            LEFT_MARGIN,
            yPos,
            CONTENT_WIDTH,
            textPaint
        ) + 6f

        yPos = drawDailyTableHeader(canvas, yPos)

        val rowBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            strokeWidth = 0.6f
        }

        if (statement.dailyLines.isEmpty()) {
            textPaint.color = Color.GRAY
            textPaint.textSize = 9.2f
            textPaint.typeface = normalType
            drawWrapped(canvas, "No daily meal entries recorded yet.", 44f, yPos + 10f, CONTENT_WIDTH - 24f, textPaint)
            yPos += 28f
        } else {
            statement.dailyLines.forEachIndexed { idx, line ->
                textPaint.textSize = 8.6f
                textPaint.typeface = boldType
                val tagH = measureWrappedHeight(line.mealTypeTag, 70f, textPaint)
                val dateH = measureWrappedHeight(line.date, 88f, textPaint)
                val rowHeight = maxOf(20f, maxOf(tagH, dateH) + 8f)
                if (yPos + rowHeight > MAX_CONTENT_Y) {
                    drawFooter(canvas, messName, generatedAt, pageNumber, normalType)
                    document.finishPage(page)

                    pageNumber += 1
                    page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas

                    textPaint.color = Color.rgb(13, 104, 59)
                    textPaint.textSize = 10.5f
                    textPaint.typeface = boldType
                    drawWrapped(
                        canvas,
                        "${statement.member.name} — Daily Meal History (Continued)",
                        LEFT_MARGIN,
                        28f,
                        CONTENT_WIDTH,
                        textPaint
                    )
                    yPos = drawDailyTableHeader(canvas, 46f)
                }

                if (idx % 2 == 1) {
                    paint.color = Color.rgb(246, 249, 247)
                    canvas.drawRect(LEFT_MARGIN, yPos, RIGHT_MARGIN, yPos + rowHeight, paint)
                }

                val cellY = yPos + 5f
                textPaint.textSize = 8.6f
                textPaint.typeface = boldType
                textPaint.color = Color.rgb(71, 85, 105)
                drawWrapped(canvas, "${idx + 1}", 38f, cellY, 26f, textPaint)

                textPaint.typeface = normalType
                textPaint.color = Color.rgb(30, 30, 30)
                drawWrapped(canvas, line.date, 68f, cellY, 88f, textPaint)
                drawWrapped(canvas, String.format(Locale.US, "%.1f", line.breakfast), 166f, cellY, 46f, textPaint)
                drawWrapped(canvas, String.format(Locale.US, "%.1f", line.lunch), 228f, cellY, 42f, textPaint)
                drawWrapped(canvas, String.format(Locale.US, "%.1f", line.dinner), 282f, cellY, 42f, textPaint)
                drawWrapped(canvas, String.format(Locale.US, "%.1f", line.totalMeals), 338f, cellY, 42f, textPaint)

                textPaint.color = when (line.mealTypeTag) {
                    "Full" -> Color.rgb(13, 104, 59)
                    "Half" -> Color.rgb(37, 99, 235)
                    "B-Only" -> Color.rgb(180, 83, 9)
                    else -> Color.GRAY
                }
                textPaint.typeface = boldType
                drawWrapped(canvas, line.mealTypeTag, 388f, cellY, 70f, textPaint)

                textPaint.color = Color.rgb(20, 30, 24)
                drawWrapped(canvas, String.format(Locale.US, "Tk %.1f", line.dayCost), 466f, cellY, 90f, textPaint)

                yPos += rowHeight
                canvas.drawLine(LEFT_MARGIN, yPos, RIGHT_MARGIN, yPos, rowBorderPaint)
            }
        }

        // Utility Itemized List (Serial Numbered, Wrapped, Multi-Page Safe)
        if (statement.utilities.isNotEmpty()) {
            yPos += 14f
            if (yPos + 36f > MAX_CONTENT_Y) {
                drawFooter(canvas, messName, generatedAt, pageNumber, normalType)
                document.finishPage(page)

                pageNumber += 1
                page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                yPos = 32f
            }

            textPaint.color = Color.rgb(13, 104, 59)
            textPaint.textSize = 9.8f
            textPaint.typeface = boldType
            yPos += drawWrapped(
                canvas,
                "SHARED UTILITIES INCLUDED (${statement.utilities.size})",
                LEFT_MARGIN,
                yPos,
                CONTENT_WIDTH,
                textPaint
            ) + 6f

            statement.utilities.forEachIndexed { idx, u ->
                val utilLine = "${idx + 1}. [${u.month}] ${u.title} (${u.category}) — Tk ${String.format(Locale.US, "%.1f", u.amount)}"
                textPaint.textSize = 8.5f
                textPaint.typeface = normalType
                val lineH = measureWrappedHeight(utilLine, CONTENT_WIDTH - 12f, textPaint) + 5f

                if (yPos + lineH > MAX_CONTENT_Y) {
                    drawFooter(canvas, messName, generatedAt, pageNumber, normalType)
                    document.finishPage(page)

                    pageNumber += 1
                    page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    yPos = 32f
                }

                textPaint.color = Color.rgb(55, 65, 81)
                yPos += drawWrapped(canvas, utilLine, LEFT_MARGIN + 6f, yPos, CONTENT_WIDTH - 12f, textPaint) + 4f
            }
        }

        drawFooter(canvas, messName, generatedAt, pageNumber, normalType)
        document.finishPage(page)

        FileOutputStream(pdfFile).use { out -> document.writeTo(out) }
        document.close()
        return pdfFile
    }

    /**
     * Saves a generated PDF to the public Downloads/MessMate folder on Android 10+ (zero permissions)
     * or returns a FileProvider URI for SAF export/viewing on Android 7-9.
     */
    fun savePdfToDownloads(context: Context, pdfFile: File): SavedPdfResult {
        val cacheUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.provider",
            pdfFile
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, pdfFile.name)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/MessMate")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val targetUri = resolver.insert(collection, values)
            if (targetUri != null) {
                try {
                    resolver.openOutputStream(targetUri)?.use { out ->
                        pdfFile.inputStream().use { input ->
                            input.copyTo(out)
                        }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(targetUri, values, null, null)
                    return SavedPdfResult(
                        cacheFile = pdfFile,
                        uri = targetUri,
                        savedToDownloads = true,
                        fileName = pdfFile.name
                    )
                } catch (_: Exception) {
                    resolver.delete(targetUri, null, null)
                }
            }
        }

        return SavedPdfResult(
            cacheFile = pdfFile,
            uri = cacheUri,
            savedToDownloads = false,
            fileName = pdfFile.name
        )
    }

    fun openPdfUri(context: Context, uri: Uri) {
        try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "Open Statement PDF"))
        } catch (e: Exception) {
            Toast.makeText(context, "PDF ভিউয়ার পাওয়া যায়নি: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}
