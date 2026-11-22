package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.model.DailyMeal
import com.example.data.model.EggRecord
import com.example.data.model.EggSummary
import com.example.data.model.Expense
import com.example.data.model.Member
import com.example.data.model.MemberSummary
import com.example.data.model.MessSummary
import com.example.data.model.Utility
import java.io.File
import java.net.URLEncoder
import java.util.Locale

object WhatsAppShareHelper {

    /**
     * Normalizes phone number into international WhatsApp format (e.g., 01712345678 -> 8801712345678).
     */
    fun normalizePhoneNumber(rawPhone: String): String {
        val digitsOnly = rawPhone.replace("+", "").replace("-", "").replace(" ", "").trim()
        return when {
            digitsOnly.startsWith("01") && digitsOnly.length == 11 -> "88$digitsOnly"
            digitsOnly.startsWith("8801") -> digitsOnly
            else -> digitsOnly
        }
    }

    /**
     * Sends an itemized PERSONAL meal & expense statement DIRECTLY to member's own WhatsApp number.
     * Starts with rice pot accounting ("chaul dewa theke suru kore sob hisab") as specifically requested.
     */
    private fun formatRate(rate: Double): String {
        return if (rate % 1.0 == 0.0) rate.toInt().toString() else String.format(Locale.US, "%.1f", rate)
    }

    fun shareMemberStatementToWhatsApp(
        context: Context,
        summary: MemberSummary,
        month: String,
        mealRate: Double,
        messName: String = "Meal Management",
        calculationMode: String = com.example.data.model.CALCULATION_MODE_FIXED_DAILY,
        fullMealRate: Double = 0.0,
        partialMealRate: Double = 0.0
    ) {
        val member = summary.member
        val normalizedPhone = normalizePhoneNumber(member.phone)
        val isFixedDaily = calculationMode == com.example.data.model.CALCULATION_MODE_FIXED_DAILY

        val cashFinalLine = when {
            summary.netBalance > 0.009 ->
                "✅ *টাকা (Cash):* +৳${String.format(Locale.US, "%.2f", summary.netBalance)} — আপনি মেস ম্যানেজার থেকে *ফেরত পাবেন* (Back Pabe)।"
            summary.netBalance < -0.009 ->
                "⚠️ *টাকা (Cash):* -৳${String.format(Locale.US, "%.2f", -summary.netBalance)} — আপনার বকেয়া, *ম্যানেজারকে দিবেন* (Manager k Dibe)।"
            else ->
                "🤝 *টাকা (Cash):* ৳০.০০ — সমান সমান (কোনো পাওনা বা বকেয়া নেই)।"
        }

        val riceFinalLine = when {
            summary.remainingPots > 0.009 ->
                "✅ *চাউল (Rice):* +${String.format(Locale.US, "%.1f", summary.remainingPots)} পট — আপনি মেস ম্যানেজার থেকে *ফেরত পাবেন* (Back Pabe)।"
            summary.remainingPots < -0.009 ->
                "⚠️ *চাউল (Rice):* -${String.format(Locale.US, "%.1f", -summary.remainingPots)} পট — আপনার ঘাটতি, *ম্যানেজারকে দিবেন* (Manager k Dibe)।"
            else ->
                "🤝 *চাউল (Rice):* ০.০ পট — সমান সমান (কোনো পাওনা বা ঘাটতি নেই)।"
        }

        val balanceLine = """
            📌 *হিসাবের চূড়ান্ত ফলাফল:*
            $cashFinalLine
            $riceFinalLine
        """.trimIndent()

        val fullStr = formatRate(fullMealRate)
        val halfStr = formatRate(partialMealRate)
        val mealCalculationLine = if (isFixedDaily) {
            "• পদ্ধতি: ফিক্সড প্যাকেজ (ফুল ৳$fullStr / হাফ ৳$halfStr)\n• মিল বাবদ খরচ: ৳${String.format(Locale.US, "%.2f", summary.mealCost)}"
        } else {
            "• পদ্ধতি: বাজার রেট (${String.format(Locale.US, "%.1f", summary.totalMeals)} × ৳${String.format(Locale.US, "%.2f", mealRate)}): ৳${String.format(Locale.US, "%.2f", summary.mealCost)}"
        }

        val textMessage = """
            👤 *ব্যক্তিগত মেস হিসাব বিবরণী*
            🏠 *মেস:* $messName
            👤 *নাম:* ${member.name} ${if (member.roomNumber.isNotBlank()) "(রুম: ${member.roomNumber})" else ""}
            📱 *মোবাইল:* ${if (member.phone.isNotBlank()) member.phone else "নেই"}
            📅 *বিলিং মাস:* $month
            ━━━━━━━━━━━━━━━━━━━━━
            🍚 *১. চাউলের হিসাব (Rice Pots)*:
            • জমা দিয়েছেন: ${String.format(Locale.US, "%.1f", member.potDeposits)} পট
            • খাওয়া হয়েছে: ${String.format(Locale.US, "%.1f", summary.totalPotsConsumed)} পট
            • স্থিতি: ${
                when {
                    summary.remainingPots > 0.009 -> "+${String.format(Locale.US, "%.1f", summary.remainingPots)} পট (ফেরত পাবেন)"
                    summary.remainingPots < -0.009 -> "-${String.format(Locale.US, "%.1f", -summary.remainingPots)} পট (ম্যানেজারকে দিবেন)"
                    else -> "০.০ পট (সমান)"
                }
            }

            🍲 *২. মিলের হিসাব*:
            • 🌅 সকাল: ${String.format(Locale.US, "%.1f", summary.totalBreakfast)}  |  ☀️ দুপুর: ${String.format(Locale.US, "%.1f", summary.totalLunch)}  |  🌙 রাত: ${String.format(Locale.US, "%.1f", summary.totalDinner)}
            • 🍲 মোট মিল: ${String.format(Locale.US, "%.1f", summary.totalMeals)} টি

            💵 *৩. টাকা ও খরচের হিসাব*:
            • মোট জমা টাকা: ৳${String.format(Locale.US, "%.2f", summary.cashDeposited)}
            • মোট খরচ: ৳${String.format(Locale.US, "%.2f", summary.totalCost)}
              $mealCalculationLine
              - ইউটিলিটি বিল: ৳${String.format(Locale.US, "%.2f", summary.utilityShare)}
            ━━━━━━━━━━━━━━━━━━━━━
            $balanceLine
            ━━━━━━━━━━━━━━━━━━━━━
        """.trimIndent()

        openWhatsAppDirectOrChooser(context, normalizedPhone, textMessage, "সদস্যের ব্যক্তিগত হিসাব")
    }

    /**
     * Sends a polite, itemized WhatsApp notice to an individual member when their
     * cash balance or rice pots have run out or gone negative.
     */
    fun shareDepletedBalanceNoticeToWhatsApp(
        context: Context,
        summary: MemberSummary,
        messName: String = "Meal Management",
        month: String = "",
        isOutOfCash: Boolean,
        isOutOfRice: Boolean,
        customNote: String = ""
    ) {
        val member = summary.member
        val normalizedPhone = normalizePhoneNumber(member.phone)

        val alertHeadline = when {
            isOutOfCash && isOutOfRice -> "⚠️ *টাকা ও চাউল দুটোই শেষ / কম রয়েছে*"
            isOutOfCash -> "💵 *জমা টাকা শেষ / বকেয়া হয়েছে*"
            else -> "🍚 *জমা চাউল (পট) শেষ হয়েছে*"
        }

        val cashStatusLine = when {
            summary.netBalance < 0.0 ->
                "• বর্তমান বকেয়া: *-৳${String.format(Locale.US, "%.0f", -summary.netBalance)}* (জমা: ৳${String.format(Locale.US, "%.0f", summary.cashDeposited)}, খরচ: ৳${String.format(Locale.US, "%.0f", summary.totalCost)})"
            summary.netBalance == 0.0 || member.cashDeposits <= 0.0 ->
                "• বর্তমান ব্যালেন্স: *৳0* (জমা: ৳${String.format(Locale.US, "%.0f", summary.cashDeposited)})"
            else ->
                "• বর্তমান ব্যালেন্স: +৳${String.format(Locale.US, "%.0f", summary.netBalance)} (পর্যাপ্ত)"
        }

        val riceStatusLine = when {
            summary.remainingPots < 0.0 ->
                "• চাউল ঘাটতি: *-${String.format(Locale.US, "%.1f", -summary.remainingPots)} পট* (জমা: ${String.format(Locale.US, "%.1f", member.potDeposits)}, খাওয়া: ${String.format(Locale.US, "%.1f", summary.totalPotsConsumed)} পট)"
            summary.remainingPots == 0.0 || member.potDeposits <= 0.0 ->
                "• অবশিষ্ট চাউল: *0.0 পট* (জমা: ${String.format(Locale.US, "%.1f", member.potDeposits)} পট)"
            else ->
                "• অবশিষ্ট চাউল: +${String.format(Locale.US, "%.1f", summary.remainingPots)} পট (পর্যাপ্ত)"
        }

        val requiredActionLine = when {
            isOutOfCash && isOutOfRice ->
                "অনুগ্রহ করে দ্রুত নতুন *টাকা ও চাউল* মেস ম্যানেজারের কাছে জমা দিন।"
            isOutOfCash ->
                "অনুগ্রহ করে দ্রুত নতুন *জমা টাকা* মেস ম্যানেজারের কাছে পরিশোধ/জমা দিন।"
            else ->
                "অনুগ্রহ করে দ্রুত নতুন *চাউল (পট)* মেস ম্যানেজারের কাছে জমা দিন।"
        }

        val trimmedNote = customNote.trim()
        val customNoteBlock = if (trimmedNote.isNotBlank()) {
            "\n📝 *ম্যানেজারের বার্তা:* $trimmedNote"
        } else {
            ""
        }

        val monthPart = if (month.isNotBlank()) " ($month)" else ""
        val textMessage = """
            🔔 *মেস ব্যালেন্স ও চাউল জমার নোটিশ$monthPart*
            🏠 *মেস:* $messName
            👤 *প্রিয় ${member.name},*
            $alertHeadline
            ━━━━━━━━━━━━━━━━━━━━━
            $cashStatusLine
            $riceStatusLine
            ━━━━━━━━━━━━━━━━━━━━━
            👉 $requiredActionLine$customNoteBlock

            ধন্যবাদ — মেস ম্যানেজার
        """.trimIndent()

        openWhatsAppDirectOrChooser(context, normalizedPhone, textMessage, "বকেয়া নোটিশ পাঠান")
    }

    /**
     * Sends the DAILY mess & meal status directly to the Mess WhatsApp Group.
     */
    fun shareMessDailyStatusToGroup(
        context: Context,
        date: String,
        messName: String,
        dailyMeal: DailyMeal?,
        members: List<Member>,
        todayExpenses: List<Expense> = emptyList(),
        eggRecord: EggRecord? = null,
        eggSummary: EggSummary? = null,
        calculationMode: String = com.example.data.model.CALCULATION_MODE_FIXED_DAILY,
        fullMealRate: Double = 0.0,
        partialMealRate: Double = 0.0
    ) {
        val totalB = dailyMeal?.breakfastCount ?: 0.0
        val totalL = dailyMeal?.lunchCount ?: 0.0
        val totalD = dailyMeal?.dinnerCount ?: 0.0
        val totalDayMeals = totalB + totalL + totalD

        val isFixedDaily = calculationMode == com.example.data.model.CALCULATION_MODE_FIXED_DAILY
        val todayTotalMealExpense = members.sumOf { member ->
            val mMeals = dailyMeal?.memberMeals?.get(member.id) ?: emptyMap()
            val b = mMeals["b"] ?: 0.0
            val l = mMeals["l"] ?: 0.0
            val d = mMeals["d"] ?: 0.0
            MessCalculator.calculateDailyMemberCost(b, l, d, fullMealRate, partialMealRate)
        }

        val totalBazaarToday = todayExpenses.sumOf { it.amount }

        val bazaarText = if (todayExpenses.isEmpty()) {
            "• আজ কোনো বাজার এন্ট্রি করা হয়নি।"
        } else {
            todayExpenses.joinToString("\n") { "• ${it.title}: ৳${String.format(Locale.US, "%.0f", it.amount)}" }
        }

        val fullStr = formatRate(fullMealRate)
        val halfStr = formatRate(partialMealRate)
        val calculationModeText = if (isFixedDaily) {
            "• হিসাব পদ্ধতি: ফিক্সড দৈনিক প্যাকেজ (ফুল/দুপুর+রাত ${fullStr}৳, সকাল+দুপুর/রাত+সকাল/শুধু দুপুর/রাত ${halfStr}৳)\n• ⚡ আজকের মোট মেস মিল খরচ: ৳${todayTotalMealExpense.toInt()}"
        } else {
            "• হিসাব পদ্ধতি: বাজারের হিসাব অনুযায়ী মিল রেট"
        }

        val textMessage = """
            📢 *[$messName] আজকের দৈনিক মেস ও মিল রিপোর্ট*
            📅 *তারিখ:* $date
            ━━━━━━━━━━━━━━━━━━━━━
            🍽️ *আজকের মিল হিসাব*:
            • 🌅 সকাল (Breakfast): ${String.format(Locale.US, "%.1f", totalB)}
            • ☀️ দুপুর (Lunch): ${String.format(Locale.US, "%.1f", totalL)}
            • 🌙 রাত (Dinner): ${String.format(Locale.US, "%.1f", totalD)}
            • 🍲 আজকের মোট মিল: ${String.format(Locale.US, "%.1f", totalDayMeals)}
            • 👥 সক্রিয় সদস্য সংখ্যা: ${members.count { it.active }} জন
            $calculationModeText

            🛒 *আজকের বাজার খরচ*:
            $bazaarText
            • সর্বমোট দৈনিক বাজার: ৳${String.format(Locale.US, "%.0f", totalBazaarToday)}
            ━━━━━━━━━━━━━━━━━━━━━
            _Meal Management App থেকে স্বয়ংক্রিয়ভাবে মেস গ্রুপে প্রেরিত_
        """.trimIndent()

        openWhatsAppDirectOrChooser(context, "", textMessage, "মেস গ্রুপে দৈনিক রিপোর্ট")
    }

    /**
     * Sends the MONTHLY overall mess report directly to the Mess WhatsApp Group.
     */
    fun shareMessMonthlyStatusToGroup(
        context: Context,
        month: String,
        messName: String,
        summary: MessSummary,
        utilities: List<Utility>,
        eggSummary: EggSummary? = null
    ) {
        val monthUtilities = utilities.filter { it.month == month }
        val totalUtilityCost = monthUtilities.sumOf { it.amount }

        val textMessage = """
            📢 *[$messName] সার্বিক মাসিক মেস রিপোর্ট ($month)*
            📅 *বিলিং মাস:* $month
            ━━━━━━━━━━━━━━━━━━━━━
            👥 *মেস সারসংক্ষেপ*:
            • মোট সক্রিয় সদস্য: ${summary.memberSummaries.size} জন
            • মোট পরিবেশিত মিল: ${String.format(Locale.US, "%.1f", summary.totalMeals)} টি
            • মোট বাজার খরচ: ৳${String.format(Locale.US, "%.2f", summary.totalBazaarCost)}
            • মোট শেয়ার্ড ইউটিলিটি বিল: ৳${String.format(Locale.US, "%.2f", totalUtilityCost)}
            • বর্তমান মিল রেট: ৳${String.format(Locale.US, "%.2f", summary.mealRate)} / মিল

            🍚 *মেসের চাউলের হিসাব*:
            • সদস্যদের মোট জমা চাউল: ${String.format(Locale.US, "%.1f", summary.totalPotsDeposited)} পট
            • সর্বমোট খাওয়া চাউল: ${String.format(Locale.US, "%.1f", summary.totalPotsConsumed)} পট
            • মেসের অবশিষ্ট চাউল: ${String.format(Locale.US, "%.1f", summary.remainingMessPots)} পট
            ━━━━━━━━━━━━━━━━━━━━━
            _Meal Management App থেকে স্বয়ংক্রিয়ভাবে মেস গ্রুপে প্রেরিত_
        """.trimIndent()

        openWhatsAppDirectOrChooser(context, "", textMessage, "মেস গ্রুপে মাসিক রিপোর্ট")
    }

    /**
     * Launches WhatsApp directly with target phone if available, or presents app chooser.
     */
    private fun openWhatsAppDirectOrChooser(
        context: Context,
        phone: String,
        textMessage: String,
        chooserTitle: String
    ) {
        try {
            val encodedMessage = URLEncoder.encode(textMessage, "UTF-8")
            if (phone.length >= 8) {
                val url = "https://api.whatsapp.com/send?phone=$phone&text=$encodedMessage"
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } else {
                // If no direct phone (or for sending to a WhatsApp Group), open WhatsApp directly or standard chooser
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, textMessage)
                    setPackage("com.whatsapp")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    context.startActivity(intent)
                } catch (e: Exception) {
                    // Fallback to chooser if specific package fails
                    val fallbackIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, textMessage)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(Intent.createChooser(fallbackIntent, chooserTitle))
                }
            }
        } catch (e: Exception) {
            Toast.makeText(context, "WhatsApp পাঠানো যায়নি: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Shares a PDF file using Android's FileProvider.
     */
    fun sharePdfFile(context: Context, pdfFile: File, subject: String = "Meal Management Monthly Report") {
        try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.provider",
                pdfFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, "Here is the monthly Meal Management statement PDF.")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(Intent.createChooser(shareIntent, "Share Monthly PDF Report"))
        } catch (e: Exception) {
            Toast.makeText(context, "Could not share PDF: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}
