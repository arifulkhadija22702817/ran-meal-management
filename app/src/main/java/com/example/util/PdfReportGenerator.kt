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
import kotlin.math.abs

object PdfReportGenerator {

    data class SavedPdfResult(
        val cacheFile: File,
        val uri: Uri,
        val savedToDownloads: Boolean,
        val fileName: String
    )

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val LEFT_MARGIN = 36f
    private const val RIGHT_EDGE = 559f
    private const val CONTENT_WIDTH = (RIGHT_EDGE - LEFT_MARGIN).toInt()
    private const val FOOTER_LIMIT_Y = 768f

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Int,
        paint: TextPaint,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
    ): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(20))
            .setAlignment(alignment)
            .setLineSpacing(2f, 1.0f)
            .setIncludePad(false)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    private fun drawFooter(
        canvas: Canvas,
        messName: String,
        subtitle: String,
        generatedAt: String,
        pageNumber: Int
    ) {
        val linePaint = Paint().apply {
            color = Color.rgb(214, 224, 218)
            strokeWidth = 0.8f
        }
        canvas.drawLine(LEFT_MARGIN, 800f, RIGHT_EDGE, 800f, linePaint)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        canvas.drawText("$messName  •  $subtitle  •  $generatedAt", LEFT_MARGIN, 814f, footerPaint)

        footerPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Page $pageNumber", RIGHT_EDGE, 814f, footerPaint)
    }

    private fun formatCashSettlementShort(netBalance: Double): String {
        return when {
            netBalance > 0.009 -> String.format(Locale.US, "+Tk %.0f Back", netBalance)
            netBalance < -0.009 -> String.format(Locale.US, "-Tk %.0f Pay Mgr", -netBalance)
            else -> "Tk 0 Settled"
        }
    }

    private fun formatRiceSettlementShort(remainingPots: Double): String {
        return when {
            remainingPots > 0.009 -> String.format(Locale.US, "+%.1fp Back", remainingPots)
            remainingPots < -0.009 -> String.format(Locale.US, "-%.1fp Give Mgr", -remainingPots)
            else -> "0.0p OK"
        }
    }

    /**
     * Generates a clean, serialized, multi-page monthly PDF report for the entire mess.
     */
    fun generateMonthlyReport(
        context: Context,
        messName: String,
        month: String,
        summary: MessSummary,
        utilities: List<Utility>
    ): File {
        val reportsDir = File(context.cacheDir, "reports")
        if (!reportsDir.exists()) {
            reportsDir.mkdirs()
        }

        val fileName = "Meal_Management_Report_${month.replace("-", "_")}.pdf"
        val pdfFile = File(reportsDir, fileName)

        val document = PdfDocument()
        val boldType = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val normalType = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        val generatedAt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())
        val isFixedDaily = summary.calculationMode == CALCULATION_MODE_FIXED_DAILY

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.rgb(203, 213, 225)
            strokeWidth = 0.8f
        }

        // Top Header Banner
        fillPaint.color = Color.rgb(13, 104, 59)
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 92f, fillPaint)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 19f
            typeface = boldType
        }
        drawWrappedText(canvas, messName, LEFT_MARGIN, 20f, CONTENT_WIDTH, titlePaint)

        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(220, 252, 231)
            textSize = 10.5f
            typeface = normalType
        }
        drawWrappedText(
            canvas,
            "Monthly Meal, Rice & Financial Audit Statement  |  Month: $month  |  Generated: $generatedAt",
            LEFT_MARGIN,
            50f,
            CONTENT_WIDTH,
            subPaint
        )

        // Section 1: Executive Summary Box
        var yPos = 108f
        fillPaint.color = Color.rgb(241, 245, 249)
        canvas.drawRoundRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + 64f, 8f, 8f, fillPaint)
        canvas.drawRoundRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + 64f, 8f, 8f, strokePaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 8.5f
            typeface = boldType
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(13, 104, 59)
            textSize = 12.5f
            typeface = boldType
        }

        val col1X = 48f
        val col2X = 178f
        val col3X = 310f
        val col4X = 446f

        canvas.drawText("TOTAL MEALS", col1X, yPos + 22f, labelPaint)
        canvas.drawText("TOTAL BAZAAR", col2X, yPos + 22f, labelPaint)
        canvas.drawText(if (isFixedDaily) "FIXED RATE (F/H)" else "MEAL RATE", col3X, yPos + 22f, labelPaint)
        canvas.drawText("MESS RICE LEFT", col4X, yPos + 22f, labelPaint)

        canvas.drawText(String.format(Locale.US, "%.1f", summary.totalMeals), col1X, yPos + 45f, valPaint)
        canvas.drawText(String.format(Locale.US, "Tk %.0f", summary.totalBazaarCost), col2X, yPos + 45f, valPaint)
        val rateText = if (isFixedDaily) {
            String.format(Locale.US, "Tk %.0f / %.0f", summary.fullMealRate, summary.partialMealRate)
        } else {
            String.format(Locale.US, "Tk %.2f", summary.mealRate)
        }
        canvas.drawText(rateText, col3X, yPos + 45f, valPaint)
        canvas.drawText(String.format(Locale.US, "%.1f pots", summary.remainingMessPots), col4X, yPos + 45f, valPaint)

        // Section 2 Header
        yPos += 84f
        val secTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 11f
            typeface = boldType
        }
        canvas.drawText("1. MEMBER-WISE FINAL SETTLEMENT (${summary.memberSummaries.size} MEMBERS)", LEFT_MARGIN, yPos, secTitlePaint)
        yPos += 10f

        fun drawMemberTableHeader(targetCanvas: Canvas, topY: Float) {
            fillPaint.color = Color.rgb(13, 104, 59)
            targetCanvas.drawRect(LEFT_MARGIN, topY, RIGHT_EDGE, topY + 24f, fillPaint)

            val hLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 8f
                typeface = boldType
                textAlign = Paint.Align.LEFT
            }
            val hRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 8f
                typeface = boldType
                textAlign = Paint.Align.RIGHT
            }
            targetCanvas.drawText("SL", 42f, topY + 15.5f, hLeft)
            targetCanvas.drawText("MEMBER NAME", 64f, topY + 15.5f, hLeft)
            targetCanvas.drawText("MEALS", 198f, topY + 15.5f, hRight)
            targetCanvas.drawText("POTS (DEP/EAT)", 286f, topY + 15.5f, hRight)
            targetCanvas.drawText("COST (TK)", 356f, topY + 15.5f, hRight)
            targetCanvas.drawText("JOMA (TK)", 424f, topY + 15.5f, hRight)
            targetCanvas.drawText("FINAL RESULT (TK & RICE)", 553f, topY + 15.5f, hRight)
        }

        drawMemberTableHeader(canvas, yPos)
        yPos += 24f

        val rowHeight = 32f
        val cellLeft = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 8.5f
            typeface = normalType
        }
        val cellBoldLeft = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 8.5f
            typeface = boldType
        }
        val cellRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 8.5f
            typeface = normalType
            textAlign = Paint.Align.RIGHT
        }
        val statusRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 8f
            typeface = boldType
            textAlign = Paint.Align.RIGHT
        }

        summary.memberSummaries.forEachIndexed { idx, m ->
            val displayName = if (m.member.roomNumber.isNotBlank()) {
                "${m.member.name} (R:${m.member.roomNumber})"
            } else {
                m.member.name
            }
            val nameLayout = StaticLayout.Builder.obtain(displayName, 0, displayName.length, cellBoldLeft, 100)
                .setLineSpacing(2f, 1.0f)
                .setIncludePad(false)
                .build()
            val dynamicRowHeight = maxOf(rowHeight, nameLayout.height + 14f)

            if (yPos + dynamicRowHeight > FOOTER_LIMIT_Y) {
                drawFooter(canvas, messName, "Monthly Audit ($month)", generatedAt, pageNumber)
                document.finishPage(page)
                pageNumber += 1
                page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas

                val contPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(13, 104, 59)
                    textSize = 10.5f
                    typeface = boldType
                }
                canvas.drawText("1. MEMBER-WISE FINAL SETTLEMENT (Continued)", LEFT_MARGIN, 38f, contPaint)
                yPos = 48f
                drawMemberTableHeader(canvas, yPos)
                yPos += 24f
            }

            if (idx % 2 == 1) {
                fillPaint.color = Color.rgb(248, 250, 252)
                canvas.drawRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + dynamicRowHeight, fillPaint)
            }
            canvas.drawRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + dynamicRowHeight, strokePaint)

            val centerOffset = (dynamicRowHeight - rowHeight) / 2f
            // Serial Number
            canvas.drawText("${idx + 1}.", 42f, yPos + 19f + centerOffset, cellLeft)

            // Wrapped member name cleanly inside cell
            canvas.save()
            canvas.translate(64f, yPos + 7f)
            nameLayout.draw(canvas)
            canvas.restore()

            canvas.drawText(String.format(Locale.US, "%.1f", m.totalMeals), 198f, yPos + 19f + centerOffset, cellRight)
            canvas.drawText(
                String.format(Locale.US, "%.1f / %.1f", m.member.potDeposits, m.totalPotsConsumed),
                286f,
                yPos + 19f + centerOffset,
                cellRight
            )
            canvas.drawText(String.format(Locale.US, "%.0f", m.mealCost + m.utilityShare), 356f, yPos + 19f + centerOffset, cellRight)
            canvas.drawText(String.format(Locale.US, "%.0f", m.cashDeposited), 424f, yPos + 19f + centerOffset, cellRight)

            // Cash Settlement Line
            statusRight.color = when {
                m.netBalance > 0.009 -> Color.rgb(22, 163, 74)
                m.netBalance < -0.009 -> Color.rgb(220, 38, 38)
                else -> Color.rgb(71, 85, 105)
            }
            canvas.drawText(formatCashSettlementShort(m.netBalance), 553f, yPos + 12.5f + centerOffset, statusRight)

            // Rice Settlement Line
            statusRight.color = when {
                m.remainingPots > 0.009 -> Color.rgb(2, 132, 199)
                m.remainingPots < -0.009 -> Color.rgb(217, 119, 6)
                else -> Color.rgb(100, 116, 139)
            }
            canvas.drawText(formatRiceSettlementShort(m.remainingPots), 553f, yPos + 25f + centerOffset, statusRight)

            yPos += dynamicRowHeight
        }

        // Totals Summary Row
        if (yPos + 24f > FOOTER_LIMIT_Y) {
            drawFooter(canvas, messName, "Monthly Audit ($month)", generatedAt, pageNumber)
            document.finishPage(page)
            pageNumber += 1
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            yPos = 44f
        }
        fillPaint.color = Color.rgb(236, 253, 245)
        canvas.drawRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + 24f, fillPaint)
        canvas.drawRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + 24f, strokePaint)

        val totalBoldLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(6, 95, 70)
            textSize = 8.5f
            typeface = boldType
        }
        val totalBoldRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(6, 95, 70)
            textSize = 8.5f
            typeface = boldType
            textAlign = Paint.Align.RIGHT
        }
        val sumCost = summary.memberSummaries.sumOf { it.totalCost }
        val sumCash = summary.memberSummaries.sumOf { it.cashDeposited }
        canvas.drawText("TOTAL", 64f, yPos + 15.5f, totalBoldLeft)
        canvas.drawText(String.format(Locale.US, "%.1f", summary.totalMeals), 198f, yPos + 15.5f, totalBoldRight)
        canvas.drawText(
            String.format(Locale.US, "%.1f / %.1f", summary.totalPotsDeposited, summary.totalPotsConsumed),
            286f,
            yPos + 15.5f,
            totalBoldRight
        )
        canvas.drawText(String.format(Locale.US, "%.0f", sumCost), 356f, yPos + 15.5f, totalBoldRight)
        canvas.drawText(String.format(Locale.US, "%.0f", sumCash), 424f, yPos + 15.5f, totalBoldRight)
        canvas.drawText("Balanced", 553f, yPos + 15.5f, totalBoldRight)
        yPos += 40f

        // Section 3: Shared Utilities Breakdown (Serialized)
        if (yPos + 54f > FOOTER_LIMIT_Y) {
            drawFooter(canvas, messName, "Monthly Audit ($month)", generatedAt, pageNumber)
            document.finishPage(page)
            pageNumber += 1
            page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            yPos = 44f
        }

        canvas.drawText(
            "2. SHARED UTILITIES BREAKDOWN (Total: Tk ${String.format(Locale.US, "%.1f", summary.totalUtilityCost)} | Per Member: Tk ${String.format(Locale.US, "%.2f", summary.perMemberUtility)})",
            LEFT_MARGIN,
            yPos,
            secTitlePaint
        )
        yPos += 10f

        val monthUtilities = utilities.filter { it.month == month }
        if (monthUtilities.isEmpty()) {
            fillPaint.color = Color.rgb(248, 250, 252)
            canvas.drawRoundRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + 28f, 6f, 6f, fillPaint)
            canvas.drawRoundRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + 28f, 6f, 6f, strokePaint)
            canvas.drawText("No utility bills recorded for $month.", LEFT_MARGIN + 12f, yPos + 18f, cellLeft)
        } else {
            fillPaint.color = Color.rgb(226, 232, 240)
            canvas.drawRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + 20f, fillPaint)
            val uhPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                textSize = 8f
                typeface = boldType
            }
            canvas.drawText("SL", 44f, yPos + 13.5f, uhPaint)
            canvas.drawText("UTILITY TITLE", 72f, yPos + 13.5f, uhPaint)
            canvas.drawText("CATEGORY", 340f, yPos + 13.5f, uhPaint)
            uhPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText("AMOUNT (TK)", 551f, yPos + 13.5f, uhPaint)
            yPos += 20f

            monthUtilities.forEachIndexed { idx, util ->
                val utilTitleLayout = StaticLayout.Builder.obtain(util.title, 0, util.title.length, cellLeft, 255)
                    .setLineSpacing(2f, 1.0f)
                    .setIncludePad(false)
                    .build()
                val utilRowH = maxOf(20f, utilTitleLayout.height + 10f)
                if (yPos + utilRowH > FOOTER_LIMIT_Y) {
                    drawFooter(canvas, messName, "Monthly Audit ($month)", generatedAt, pageNumber)
                    document.finishPage(page)
                    pageNumber += 1
                    page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    yPos = 44f
                }
                if (idx % 2 == 1) {
                    fillPaint.color = Color.rgb(248, 250, 252)
                    canvas.drawRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + utilRowH, fillPaint)
                }
                canvas.drawRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + utilRowH, strokePaint)
                canvas.drawText("${idx + 1}.", 44f, yPos + 13.5f, cellLeft)
                canvas.save()
                canvas.translate(72f, yPos + 5f)
                utilTitleLayout.draw(canvas)
                canvas.restore()
                canvas.drawText(util.category.ifBlank { "GENERAL" }, 340f, yPos + 13.5f, cellLeft)
                canvas.drawText(String.format(Locale.US, "Tk %.1f", util.amount), 551f, yPos + 13.5f, cellRight)
                yPos += utilRowH
            }
        }

        drawFooter(canvas, messName, "Monthly Audit ($month)", generatedAt, pageNumber)
        document.finishPage(page)

        FileOutputStream(pdfFile).use { out ->
            document.writeTo(out)
        }
        document.close()

        return pdfFile
    }

    /**
     * Generates a complete, clean, serialized multi-page personal statement PDF for a single member.
     */
    fun generateMemberFullStatementPdf(
        context: Context,
        messName: String,
        statement: MessCalculator.MemberFullStatement
    ): File {
        val reportsDir = File(context.cacheDir, "reports")
        if (!reportsDir.exists()) {
            reportsDir.mkdirs()
        }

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

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.rgb(203, 213, 225)
            strokeWidth = 0.8f
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)

        fun drawDailyTableHeader(canvas: Canvas, y: Float) {
            fillPaint.color = Color.rgb(13, 104, 59)
            canvas.drawRect(LEFT_MARGIN, y, RIGHT_EDGE, y + 22f, fillPaint)

            val hLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 8f
                typeface = boldType
            }
            val hRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 8f
                typeface = boldType
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("SL", 42f, y + 14.5f, hLeft)
            canvas.drawText("DATE", 74f, y + 14.5f, hLeft)
            canvas.drawText("BREAKFAST", 220f, y + 14.5f, hRight)
            canvas.drawText("LUNCH", 282f, y + 14.5f, hRight)
            canvas.drawText("DINNER", 344f, y + 14.5f, hRight)
            canvas.drawText("TOTAL", 404f, y + 14.5f, hRight)
            canvas.drawText("TYPE", 442f, y + 14.5f, hLeft)
            canvas.drawText("COST (TK)", 552f, y + 14.5f, hRight)
        }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        // Header Banner
        fillPaint.color = Color.rgb(13, 104, 59)
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 94f, fillPaint)

        val titleTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 19f
            typeface = boldType
        }
        drawWrappedText(canvas, messName, LEFT_MARGIN, 18f, CONTENT_WIDTH, titleTp)

        val subTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(220, 252, 231)
            textSize = 10.5f
            typeface = normalType
        }
        val periodLabel = if (statement.totalActiveDays > 0) {
            "Personal Statement  |  Period: ${statement.startDate} to ${statement.endDate} (${statement.totalActiveDays} days)"
        } else {
            "Personal Statement  |  No meal entries recorded yet"
        }
        drawWrappedText(canvas, periodLabel, LEFT_MARGIN, 50f, CONTENT_WIDTH, subTp)

        // Member Profile Box
        var yPos = 108f
        fillPaint.color = Color.rgb(248, 250, 252)
        canvas.drawRoundRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + 52f, 8f, 8f, fillPaint)
        canvas.drawRoundRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + 52f, 8f, 8f, strokePaint)

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 13f
            typeface = boldType
        }
        val roomInfo = if (statement.member.roomNumber.isNotBlank()) "  •  Room: ${statement.member.roomNumber}" else ""
        canvas.drawText("${statement.member.name}$roomInfo", 48f, yPos + 21f, namePaint)

        val infoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 9f
            typeface = normalType
        }
        val phoneInfo = if (statement.member.phone.isNotBlank()) statement.member.phone else "Not saved"
        val statusInfo = if (statement.member.active) "Active Member" else "Inactive"
        canvas.drawText("Phone: $phoneInfo  |  Status: $statusInfo  |  Generated: $generatedAt", 48f, yPos + 39f, infoPaint)

        // 4 KPI Cards Box
        yPos += 64f
        fillPaint.color = Color.rgb(236, 253, 245)
        canvas.drawRoundRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + 58f, 8f, 8f, fillPaint)
        canvas.drawRoundRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + 58f, 8f, 8f, strokePaint)

        val c1 = 48f
        val c2 = 175f
        val c3 = 300f
        val c4 = 428f

        val kpiLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 8f
            typeface = boldType
        }
        val kpiVal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 12f
            typeface = boldType
        }

        canvas.drawText("CASH DEPOSITED", c1, yPos + 20f, kpiLabel)
        canvas.drawText("TOTAL COST", c2, yPos + 20f, kpiLabel)
        canvas.drawText("MEALS / POTS EATEN", c3, yPos + 20f, kpiLabel)
        canvas.drawText("CASH NET BALANCE", c4, yPos + 20f, kpiLabel)

        kpiVal.color = Color.rgb(13, 104, 59)
        canvas.drawText(String.format(Locale.US, "Tk %.0f", statement.cashDeposited), c1, yPos + 42f, kpiVal)
        kpiVal.color = Color.rgb(15, 23, 42)
        canvas.drawText(String.format(Locale.US, "Tk %.0f", statement.totalCost), c2, yPos + 42f, kpiVal)
        canvas.drawText(String.format(Locale.US, "%.1f / %.1fp", statement.totalMeals, statement.totalPotsConsumed), c3, yPos + 42f, kpiVal)
        kpiVal.color = if (statement.netBalance >= 0) Color.rgb(22, 163, 74) else Color.rgb(220, 38, 38)
        canvas.drawText(
            if (statement.netBalance >= 0) String.format(Locale.US, "+Tk %.0f (Back)", statement.netBalance)
            else String.format(Locale.US, "-Tk %.0f (Due)", -statement.netBalance),
            c4,
            yPos + 42f,
            kpiVal
        )

        // Section 1: Serialized Complete Account Breakdown
        yPos += 70f
        val bodyTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 9f
            typeface = normalType
        }
        val riceStatusLine = when {
            statement.remainingPots > 0.009 -> String.format(Locale.US, "+%.1f pots (Get Back / Refund)", statement.remainingPots)
            statement.remainingPots < -0.009 -> String.format(Locale.US, "-%.1f pots (Give Manager / Due)", -statement.remainingPots)
            else -> "0.0 pots (Settled)"
        }
        val rateLine = if (statement.calculationMode == CALCULATION_MODE_FIXED_DAILY) {
            String.format(
                Locale.US,
                "3. Billing Mode: Fixed Daily (Full = Tk %.0f, Half = Tk %.0f)  |  Meal Cost = Tk %.1f",
                statement.fullMealRate,
                statement.partialMealRate,
                statement.mealCost
            )
        } else {
            String.format(
                Locale.US,
                "3. Billing Mode: Bazaar Rate (Tk %.2f/meal)  |  Meal Cost = Tk %.1f",
                statement.effectiveMealRate,
                statement.mealCost
            )
        }
        val summaryLines = listOf(
            String.format(
                Locale.US,
                "1. Rice Pots: Deposited = %.1f pots  |  Consumed = %.1f pots  |  Result = %s",
                statement.member.potDeposits,
                statement.totalPotsConsumed,
                riceStatusLine
            ),
            String.format(
                Locale.US,
                "2. Meals Eaten: Breakfast = %.1f  |  Lunch = %.1f  |  Dinner = %.1f  |  Total = %.1f meals",
                statement.totalBreakfast,
                statement.totalLunch,
                statement.totalDinner,
                statement.totalMeals
            ),
            rateLine,
            String.format(
                Locale.US,
                "4. Utilities & Total: Utility Share = Tk %.1f  |  Total Cost (Meal + Utility) = Tk %.1f",
                statement.utilityShare,
                statement.totalCost
            )
        )

        val summaryTextCombined = summaryLines.joinToString("\n")
        val summaryHeight = StaticLayout.Builder.obtain(
            summaryTextCombined, 0, summaryTextCombined.length, bodyTp, (CONTENT_WIDTH - 24)
        ).setLineSpacing(4f, 1.0f).setIncludePad(false).build().height.toFloat()

        val boxHeight = 32f + summaryHeight + 12f
        fillPaint.color = Color.rgb(248, 250, 249)
        canvas.drawRoundRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + boxHeight, 8f, 8f, fillPaint)
        canvas.drawRoundRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + boxHeight, 8f, 8f, strokePaint)

        val boxHdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(13, 104, 59)
            textSize = 9.5f
            typeface = boldType
        }
        canvas.drawText("1. COMPLETE ACCOUNT SUMMARY", 48f, yPos + 18f, boxHdrPaint)
        drawWrappedText(canvas, summaryTextCombined, 48f, yPos + 28f, CONTENT_WIDTH - 24, bodyTp)

        // Section 2: Highlighted FINAL SETTLEMENT BOX (Money + Rice Pots)
        yPos += boxHeight + 10f
        fillPaint.color = Color.rgb(254, 249, 195)
        canvas.drawRoundRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + 54f, 8f, 8f, fillPaint)
        val amberBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.rgb(217, 119, 6)
            strokeWidth = 1.4f
        }
        canvas.drawRoundRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + 54f, 8f, 8f, amberBorder)

        val finalTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(146, 64, 14)
            textSize = 9.5f
            typeface = boldType
        }
        canvas.drawText("2. FINAL SETTLEMENT RESULT (MONEY & RICE POTS)", 48f, yPos + 17f, finalTitlePaint)

        val finalLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9.5f
            typeface = boldType
        }
        finalLinePaint.color = if (statement.netBalance >= 0) Color.rgb(21, 128, 61) else Color.rgb(185, 28, 28)
        val cashFinalStr = when {
            statement.netBalance > 0.009 -> String.format(Locale.US, "Cash: GET BACK (Refund) +Tk %.1f from Mess Manager", statement.netBalance)
            statement.netBalance < -0.009 -> String.format(Locale.US, "Cash: PAY MANAGER (Due) Tk %.1f", -statement.netBalance)
            else -> "Cash: Settled (Tk 0.0)"
        }
        canvas.drawText("• $cashFinalStr", 48f, yPos + 32f, finalLinePaint)

        finalLinePaint.color = if (statement.remainingPots >= 0) Color.rgb(3, 105, 161) else Color.rgb(180, 83, 9)
        val riceFinalStr = when {
            statement.remainingPots > 0.009 -> String.format(Locale.US, "Rice: GET BACK (Refund) +%.1f pots from Mess Manager", statement.remainingPots)
            statement.remainingPots < -0.009 -> String.format(Locale.US, "Rice: GIVE MANAGER (Deficit) %.1f pots", abs(statement.remainingPots))
            else -> "Rice: Settled (0.0 pots)"
        }
        canvas.drawText("• $riceFinalStr", 48f, yPos + 46f, finalLinePaint)

        // Section 3: Day-by-Day Meal & Cost Log (Serialized)
        yPos += 72f
        val secHdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 10.5f
            typeface = boldType
        }
        canvas.drawText("3. DAY-BY-DAY MEAL LOG (${statement.dailyLines.size} DAYS)", LEFT_MARGIN, yPos, secHdrPaint)
        yPos += 8f
        drawDailyTableHeader(canvas, yPos)
        yPos += 22f

        val dLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 8.5f
            typeface = normalType
        }
        val dRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 8.5f
            typeface = normalType
            textAlign = Paint.Align.RIGHT
        }

        if (statement.dailyLines.isEmpty()) {
            canvas.drawText("No daily meal entries recorded yet.", 44f, yPos + 18f, dLeft)
            yPos += 28f
        } else {
            statement.dailyLines.forEachIndexed { idx, line ->
                if (yPos + 20f > FOOTER_LIMIT_Y) {
                    drawFooter(canvas, messName, "Personal Statement (${statement.member.name})", generatedAt, pageNumber)
                    document.finishPage(page)

                    pageNumber += 1
                    page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas

                    val contPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(13, 104, 59)
                        textSize = 10.5f
                        typeface = boldType
                    }
                    canvas.drawText("${statement.member.name} — Daily Meal Log (Continued)", LEFT_MARGIN, 38f, contPaint)
                    yPos = 48f
                    drawDailyTableHeader(canvas, yPos)
                    yPos += 22f
                }

                if (idx % 2 == 1) {
                    fillPaint.color = Color.rgb(248, 250, 252)
                    canvas.drawRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + 20f, fillPaint)
                }
                canvas.drawRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + 20f, strokePaint)

                canvas.drawText("${idx + 1}.", 42f, yPos + 13.5f, dLeft)
                canvas.drawText(line.date, 74f, yPos + 13.5f, dLeft)
                canvas.drawText(String.format(Locale.US, "%.1f", line.breakfast), 220f, yPos + 13.5f, dRight)
                canvas.drawText(String.format(Locale.US, "%.1f", line.lunch), 282f, yPos + 13.5f, dRight)
                canvas.drawText(String.format(Locale.US, "%.1f", line.dinner), 344f, yPos + 13.5f, dRight)
                canvas.drawText(String.format(Locale.US, "%.1f", line.totalMeals), 404f, yPos + 13.5f, dRight)

                val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = 8.5f
                    typeface = boldType
                    color = when (line.mealTypeTag) {
                        "Full" -> Color.rgb(13, 104, 59)
                        "Half" -> Color.rgb(37, 99, 235)
                        "B-Only" -> Color.rgb(180, 83, 9)
                        else -> Color.GRAY
                    }
                }
                canvas.drawText(line.mealTypeTag, 442f, yPos + 13.5f, tagPaint)

                dRight.typeface = boldType
                canvas.drawText(String.format(Locale.US, "Tk %.1f", line.dayCost), 552f, yPos + 13.5f, dRight)
                dRight.typeface = normalType

                yPos += 20f
            }

            // Daily Table Totals Footer Row
            if (yPos + 22f > FOOTER_LIMIT_Y) {
                drawFooter(canvas, messName, "Personal Statement (${statement.member.name})", generatedAt, pageNumber)
                document.finishPage(page)
                pageNumber += 1
                page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                yPos = 44f
            }
            fillPaint.color = Color.rgb(236, 253, 245)
            canvas.drawRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + 22f, fillPaint)
            canvas.drawRect(LEFT_MARGIN, yPos, RIGHT_EDGE, yPos + 22f, strokePaint)

            val totLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(6, 95, 70)
                textSize = 8.5f
                typeface = boldType
            }
            val totRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(6, 95, 70)
                textSize = 8.5f
                typeface = boldType
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText("TOTAL", 74f, yPos + 14.5f, totLeft)
            canvas.drawText(String.format(Locale.US, "%.1f", statement.totalBreakfast), 220f, yPos + 14.5f, totRight)
            canvas.drawText(String.format(Locale.US, "%.1f", statement.totalLunch), 282f, yPos + 14.5f, totRight)
            canvas.drawText(String.format(Locale.US, "%.1f", statement.totalDinner), 344f, yPos + 14.5f, totRight)
            canvas.drawText(String.format(Locale.US, "%.1f", statement.totalMeals), 404f, yPos + 14.5f, totRight)
            canvas.drawText(String.format(Locale.US, "Tk %.1f", statement.mealCost), 552f, yPos + 14.5f, totRight)
            yPos += 22f
        }

        // Section 4: Utilities Included (Serialized)
        if (statement.utilities.isNotEmpty()) {
            yPos += 18f
            if (yPos + 46f > FOOTER_LIMIT_Y) {
                drawFooter(canvas, messName, "Personal Statement (${statement.member.name})", generatedAt, pageNumber)
                document.finishPage(page)

                pageNumber += 1
                page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                canvas = page.canvas
                yPos = 44f
            }

            canvas.drawText("4. SHARED UTILITIES INCLUDED (Member Share: Tk ${String.format(Locale.US, "%.1f", statement.utilityShare)})", LEFT_MARGIN, yPos, secHdrPaint)
            yPos += 12f

            statement.utilities.forEachIndexed { idx, u ->
                if (yPos + 18f > FOOTER_LIMIT_Y) {
                    drawFooter(canvas, messName, "Personal Statement (${statement.member.name})", generatedAt, pageNumber)
                    document.finishPage(page)
                    pageNumber += 1
                    page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    yPos = 44f
                }
                val uLine = "${idx + 1}. [${u.month}] ${u.title} (${u.category}) — Total: Tk ${String.format(Locale.US, "%.1f", u.amount)}"
                val drawnH = drawWrappedText(canvas, uLine, LEFT_MARGIN + 6f, yPos, CONTENT_WIDTH - 12, bodyTp)
                yPos += drawnH + 4f
            }
        }

        drawFooter(canvas, messName, "Personal Statement (${statement.member.name})", generatedAt, pageNumber)
        document.finishPage(page)

        FileOutputStream(pdfFile).use { out ->
            document.writeTo(out)
        }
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
