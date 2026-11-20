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

    /**
     * Generates a monthly PDF report for the entire mess or individual member.
     * Returns the generated File stored safely in cacheDir.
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
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // Standard A4 (595 x 842 points)
        val page = document.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Draw Header Banner
        paint.color = Color.rgb(13, 104, 59) // Emerald primary
        canvas.drawRect(0f, 0f, 595f, 90f, paint)

        paint.color = Color.WHITE
        paint.textSize = 22f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(messName, 36f, 42f, paint)

        paint.textSize = 12f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())
        canvas.drawText("Monthly Meal & Expense Statement — Month: $month | Generated: $dateStr", 36f, 68f, paint)

        // Executive Summary Cards
        var yPos = 120f
        paint.color = Color.rgb(240, 244, 241)
        canvas.drawRoundRect(36f, yPos, 559f, yPos + 70f, 8f, 8f, paint)

        paint.color = Color.rgb(20, 30, 24)
        paint.textSize = 10f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        val col1X = 50f
        val col2X = 180f
        val col3X = 310f
        val col4X = 440f

        canvas.drawText("TOTAL MEALS", col1X, yPos + 22f, paint)
        canvas.drawText("TOTAL BAZAAR", col2X, yPos + 22f, paint)
        canvas.drawText("MEAL RATE", col3X, yPos + 22f, paint)
        canvas.drawText("RICE POTS LEFT", col4X, yPos + 22f, paint)

        paint.textSize = 14f
        paint.color = Color.rgb(13, 104, 59)
        canvas.drawText(String.format(Locale.US, "%.1f", summary.totalMeals), col1X, yPos + 46f, paint)
        canvas.drawText(String.format(Locale.US, "Tk %.2f", summary.totalBazaarCost), col2X, yPos + 46f, paint)
        canvas.drawText(String.format(Locale.US, "Tk %.2f", summary.mealRate), col3X, yPos + 46f, paint)
        canvas.drawText(String.format(Locale.US, "%.1f pots", summary.remainingMessPots), col4X, yPos + 46f, paint)

        // Member Breakdown Table Header
        yPos += 105f
        paint.color = Color.rgb(230, 235, 232)
        canvas.drawRect(36f, yPos, 559f, yPos + 24f, paint)

        paint.color = Color.rgb(30, 40, 34)
        paint.textSize = 9f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        canvas.drawText("MEMBER NAME", 42f, yPos + 16f, paint)
        canvas.drawText("MEALS", 175f, yPos + 16f, paint)
        canvas.drawText("POTS (DEP/EAT/REM)", 225f, yPos + 16f, paint)
        canvas.drawText("MEAL COST", 335f, yPos + 16f, paint)
        canvas.drawText("DEPOSITED", 405f, yPos + 16f, paint)
        canvas.drawText("NET STATUS", 480f, yPos + 16f, paint)

        // Table Rows
        yPos += 24f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.textSize = 9f

        var isAlternate = false
        for (m in summary.memberSummaries) {
            if (isAlternate) {
                paint.color = Color.rgb(248, 250, 249)
                canvas.drawRect(36f, yPos, 559f, yPos + 22f, paint)
            }
            isAlternate = !isAlternate

            paint.color = Color.rgb(30, 30, 30)
            canvas.drawText(m.member.name.take(18), 42f, yPos + 15f, paint)
            canvas.drawText(String.format(Locale.US, "%.1f", m.totalMeals), 175f, yPos + 15f, paint)

            val potsStr = String.format(Locale.US, "%.0f / %.1f / %.1f", m.member.potDeposits, m.totalPotsConsumed, m.remainingPots)
            canvas.drawText(potsStr, 225f, yPos + 15f, paint)
            canvas.drawText(String.format(Locale.US, "Tk %.0f", m.mealCost), 335f, yPos + 15f, paint)
            canvas.drawText(String.format(Locale.US, "Tk %.0f", m.cashDeposited), 405f, yPos + 15f, paint)

            // Net Balance Status
            if (m.netBalance >= 0) {
                paint.color = Color.rgb(22, 163, 74) // Green refund
                canvas.drawText(String.format(Locale.US, "+Tk %.0f (Refund)", m.netBalance), 480f, yPos + 15f, paint)
            } else {
                paint.color = Color.rgb(220, 38, 38) // Red due
                canvas.drawText(String.format(Locale.US, "-Tk %.0f (Due)", -m.netBalance), 480f, yPos + 15f, paint)
            }

            yPos += 22f
            if (yPos > 720f) break
        }

        // Shared Utilities Box
        yPos += 20f
        paint.color = Color.rgb(245, 247, 245)
        canvas.drawRoundRect(36f, yPos, 559f, yPos + 60f, 6f, 6f, paint)

        paint.color = Color.rgb(13, 104, 59)
        paint.textSize = 10f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("SHARED UTILITIES (Total: Tk ${String.format(Locale.US, "%.1f", summary.totalUtilityCost)})", 46f, yPos + 18f, paint)

        paint.color = Color.rgb(60, 60, 60)
        paint.textSize = 8.5f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        val utilNames = if (utilities.isEmpty()) "None recorded" else utilities.joinToString(" | ") { "${it.title}: Tk ${it.amount}" }
        canvas.drawText(utilNames.take(85), 46f, yPos + 36f, paint)
        canvas.drawText("Per Member Utility Share: Tk ${String.format(Locale.US, "%.2f", summary.perMemberUtility)}", 46f, yPos + 50f, paint)

        // Footer Note
        paint.color = Color.GRAY
        paint.textSize = 8f
        canvas.drawText("Generated by $messName • Cloud backed statement.", 36f, 800f, paint)

        document.finishPage(page)

        FileOutputStream(pdfFile).use { out ->
            document.writeTo(out)
        }
        document.close()

        return pdfFile
    }

    /**
     * Generates a complete, multi-page personal statement PDF for a single member covering
     * every active meal day logged by the mess manager.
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
        val pageWidth = 595
        val pageHeight = 842
        val leftMargin = 36f
        val rightEdge = 559f

        val boldType = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val normalType = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        val generatedAt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())

        fun drawPageFooter(canvas: Canvas, pageNum: Int) {
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.GRAY
                textSize = 8f
                typeface = normalType
            }
            canvas.drawLine(leftMargin, 802f, rightEdge, 802f, Paint().apply {
                color = Color.rgb(220, 224, 222)
                strokeWidth = 0.8f
            })
            canvas.drawText("$messName • Personal Account Statement • Generated: $generatedAt", leftMargin, 816f, footerPaint)
            canvas.drawText("Page $pageNum", rightEdge - 40f, 816f, footerPaint)
        }

        fun drawDailyTableHeader(canvas: Canvas, y: Float) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(13, 104, 59) }
            canvas.drawRect(leftMargin, y, rightEdge, y + 22f, bgPaint)

            val hPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 8.5f
                typeface = boldType
            }
            canvas.drawText("DATE", 44f, y + 14.5f, hPaint)
            canvas.drawText("BREAKFAST", 145f, y + 14.5f, hPaint)
            canvas.drawText("LUNCH", 225f, y + 14.5f, hPaint)
            canvas.drawText("DINNER", 290f, y + 14.5f, hPaint)
            canvas.drawText("TOTAL", 355f, y + 14.5f, hPaint)
            canvas.drawText("TYPE", 420f, y + 14.5f, hPaint)
            canvas.drawText("COST (TK)", 492f, y + 14.5f, hPaint)
        }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Header Banner
        paint.color = Color.rgb(13, 104, 59)
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 96f, paint)

        paint.color = Color.WHITE
        paint.textSize = 20f
        paint.typeface = boldType
        canvas.drawText(messName, leftMargin, 34f, paint)

        paint.textSize = 11.5f
        paint.typeface = normalType
        canvas.drawText("Personal Full-Period Meal & Financial Statement", leftMargin, 54f, paint)

        val periodLabel = if (statement.totalActiveDays > 0) {
            "Active Meal Period: ${statement.startDate} to ${statement.endDate} (${statement.totalActiveDays} days)"
        } else {
            "Active Meal Period: No meal entries recorded yet"
        }
        paint.textSize = 9.5f
        canvas.drawText(periodLabel, leftMargin, 75f, paint)

        // Member Identity Box
        var yPos = 112f
        paint.color = Color.rgb(244, 247, 245)
        canvas.drawRoundRect(leftMargin, yPos, rightEdge, yPos + 54f, 8f, 8f, paint)

        paint.color = Color.rgb(20, 30, 24)
        paint.textSize = 13f
        paint.typeface = boldType
        val roomInfo = if (statement.member.roomNumber.isNotBlank()) "  •  Room: ${statement.member.roomNumber}" else ""
        canvas.drawText("${statement.member.name}$roomInfo", 48f, yPos + 22f, paint)

        paint.color = Color.rgb(80, 90, 84)
        paint.textSize = 9.5f
        paint.typeface = normalType
        val phoneInfo = if (statement.member.phone.isNotBlank()) statement.member.phone else "Not saved"
        val statusInfo = if (statement.member.active) "Active Member" else "Inactive"
        canvas.drawText("Phone: $phoneInfo  |  Status: $statusInfo  |  Generated: $generatedAt", 48f, yPos + 40f, paint)

        // 4 KPI Summary Cards
        yPos += 68f
        paint.color = Color.rgb(236, 244, 240)
        canvas.drawRoundRect(leftMargin, yPos, rightEdge, yPos + 64f, 8f, 8f, paint)

        val c1 = 48f
        val c2 = 178f
        val c3 = 310f
        val c4 = 438f

        paint.color = Color.rgb(75, 85, 80)
        paint.textSize = 8.5f
        paint.typeface = boldType
        canvas.drawText("CASH DEPOSITED", c1, yPos + 20f, paint)
        canvas.drawText("TOTAL COST", c2, yPos + 20f, paint)
        canvas.drawText("MEALS / POTS", c3, yPos + 20f, paint)
        canvas.drawText("NET BALANCE", c4, yPos + 20f, paint)

        paint.textSize = 13f
        paint.color = Color.rgb(13, 104, 59)
        canvas.drawText(String.format(Locale.US, "Tk %.1f", statement.cashDeposited), c1, yPos + 44f, paint)
        paint.color = Color.rgb(30, 41, 59)
        canvas.drawText(String.format(Locale.US, "Tk %.1f", statement.totalCost), c2, yPos + 44f, paint)
        canvas.drawText(String.format(Locale.US, "%.1f / %.1f", statement.totalMeals, statement.totalPotsConsumed), c3, yPos + 44f, paint)

        if (statement.netBalance >= 0) {
            paint.color = Color.rgb(22, 163, 74)
            canvas.drawText(String.format(Locale.US, "+Tk %.1f (Refund)", statement.netBalance), c4, yPos + 44f, paint)
        } else {
            paint.color = Color.rgb(220, 38, 38)
            canvas.drawText(String.format(Locale.US, "-Tk %.1f (Due)", -statement.netBalance), c4, yPos + 44f, paint)
        }

        // Complete Breakdown Box (Rice Pots, Meals, Rates, Utilities)
        yPos += 78f
        paint.color = Color.rgb(248, 250, 249)
        canvas.drawRoundRect(leftMargin, yPos, rightEdge, yPos + 96f, 8f, 8f, paint)
        paint.style = Paint.Style.STROKE
        paint.color = Color.rgb(214, 224, 218)
        paint.strokeWidth = 1f
        canvas.drawRoundRect(leftMargin, yPos, rightEdge, yPos + 96f, 8f, 8f, paint)
        paint.style = Paint.Style.FILL

        paint.color = Color.rgb(13, 104, 59)
        paint.textSize = 10f
        paint.typeface = boldType
        canvas.drawText("COMPLETE ACCOUNT SUMMARY", 48f, yPos + 18f, paint)

        paint.color = Color.rgb(40, 46, 42)
        paint.textSize = 9f
        paint.typeface = normalType
        canvas.drawText(
            String.format(
                Locale.US,
                "1. Rice Pots: Deposited = %.1f pots  |  Consumed = %.1f pots  |  Remaining = %+.1f pots",
                statement.member.potDeposits,
                statement.totalPotsConsumed,
                statement.remainingPots
            ),
            48f,
            yPos + 36f,
            paint
        )
        canvas.drawText(
            String.format(
                Locale.US,
                "2. Meals Eaten: Breakfast = %.1f  |  Lunch = %.1f  |  Dinner = %.1f  |  Total = %.1f meals",
                statement.totalBreakfast,
                statement.totalLunch,
                statement.totalDinner,
                statement.totalMeals
            ),
            48f,
            yPos + 52f,
            paint
        )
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
        canvas.drawText(rateLine, 48f, yPos + 68f, paint)

        val utilSummary = if (statement.utilities.isEmpty()) {
            "4. Shared Utility Share: Tk 0.0 (No utilities recorded)"
        } else {
            String.format(
                Locale.US,
                "4. Shared Utility Share: Tk %.1f  (Total Cost = Meal Tk %.1f + Utility Tk %.1f = Tk %.1f)",
                statement.utilityShare,
                statement.mealCost,
                statement.utilityShare,
                statement.totalCost
            )
        }
        canvas.drawText(utilSummary, 48f, yPos + 84f, paint)

        // Daily Log Section Title
        yPos += 114f
        paint.color = Color.rgb(20, 30, 24)
        paint.textSize = 11f
        paint.typeface = boldType
        canvas.drawText("DAY-BY-DAY MEAL & COST LOG (${statement.dailyLines.size} DAYS)", leftMargin, yPos, paint)

        yPos += 10f
        drawDailyTableHeader(canvas, yPos)
        yPos += 22f

        if (statement.dailyLines.isEmpty()) {
            paint.color = Color.GRAY
            paint.textSize = 9.5f
            paint.typeface = normalType
            canvas.drawText("No daily meal entries recorded yet.", 44f, yPos + 20f, paint)
        } else {
            var alt = false
            for (line in statement.dailyLines) {
                if (yPos > 770f) {
                    drawPageFooter(canvas, pageNumber)
                    document.finishPage(page)

                    pageNumber += 1
                    page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas

                    paint.color = Color.rgb(13, 104, 59)
                    paint.textSize = 11f
                    paint.typeface = boldType
                    canvas.drawText("${statement.member.name} — Daily Meal History (Continued)", leftMargin, 40f, paint)

                    yPos = 54f
                    drawDailyTableHeader(canvas, yPos)
                    yPos += 22f
                    alt = false
                }

                if (alt) {
                    paint.color = Color.rgb(246, 249, 247)
                    canvas.drawRect(leftMargin, yPos, rightEdge, yPos + 20f, paint)
                }
                alt = !alt

                paint.color = Color.rgb(30, 30, 30)
                paint.textSize = 9f
                paint.typeface = normalType
                canvas.drawText(line.date, 44f, yPos + 13.5f, paint)
                canvas.drawText(String.format(Locale.US, "%.1f", line.breakfast), 155f, yPos + 13.5f, paint)
                canvas.drawText(String.format(Locale.US, "%.1f", line.lunch), 232f, yPos + 13.5f, paint)
                canvas.drawText(String.format(Locale.US, "%.1f", line.dinner), 297f, yPos + 13.5f, paint)
                canvas.drawText(String.format(Locale.US, "%.1f", line.totalMeals), 360f, yPos + 13.5f, paint)

                paint.color = when (line.mealTypeTag) {
                    "Full" -> Color.rgb(13, 104, 59)
                    "Half" -> Color.rgb(37, 99, 235)
                    "B-Only" -> Color.rgb(180, 83, 9)
                    else -> Color.GRAY
                }
                canvas.drawText(line.mealTypeTag, 420f, yPos + 13.5f, paint)

                paint.color = Color.rgb(20, 30, 24)
                paint.typeface = boldType
                canvas.drawText(String.format(Locale.US, "Tk %.1f", line.dayCost), 495f, yPos + 13.5f, paint)

                yPos += 20f
            }
        }

        // Utility itemized footer block if space permits (or new page if needed)
        if (statement.utilities.isNotEmpty()) {
            if (yPos > 720f) {
                drawPageFooter(canvas, pageNumber)
                document.finishPage(page)

                pageNumber += 1
                page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                yPos = 48f
            } else {
                yPos += 14f
            }

            paint.color = Color.rgb(13, 104, 59)
            paint.textSize = 10f
            paint.typeface = boldType
            canvas.drawText("SHARED UTILITIES INCLUDED IN PERIOD", leftMargin, yPos, paint)
            yPos += 14f

            paint.color = Color.rgb(55, 65, 81)
            paint.textSize = 8.5f
            paint.typeface = normalType
            for (u in statement.utilities) {
                if (yPos > 780f) break
                canvas.drawText("• [${u.month}] ${u.title} (${u.category}): Tk ${String.format(Locale.US, "%.1f", u.amount)}", 44f, yPos, paint)
                yPos += 14f
            }
        }

        drawPageFooter(canvas, pageNumber)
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
