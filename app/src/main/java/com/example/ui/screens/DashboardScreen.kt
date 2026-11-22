package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AuditLog
import com.example.data.model.BazaarDuty
import com.example.data.model.CALCULATION_MODE_FIXED_DAILY
import com.example.data.model.DailyMeal
import com.example.data.model.Expense
import com.example.data.model.Member
import com.example.data.model.MessNotice
import com.example.data.model.MessSummary
import com.example.data.model.Utility
import com.example.ui.Language
import com.example.ui.components.MemberPdfStatementDialog
import com.example.ui.components.MemberUpdateHistoryCard
import com.example.ui.components.MessNoticeBoardCard
import com.example.ui.components.StatCard
import com.example.ui.components.TodayBazaarDutyStrip
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PositiveGreen
import java.util.Locale

@Composable
fun DashboardScreen(
    summary: MessSummary,
    members: List<Member> = emptyList(),
    dailyMeals: List<DailyMeal> = emptyList(),
    expenses: List<Expense> = emptyList(),
    utilities: List<Utility> = emptyList(),
    auditLogs: List<AuditLog> = emptyList(),
    notices: List<MessNotice> = emptyList(),
    bazaarDuties: List<BazaarDuty> = emptyList(),
    currentUserDisplayName: String? = null,
    currentMonth: String = "",
    messName: String = "",
    language: Language,
    isAdmin: Boolean,
    onNavigateToMealSheet: () -> Unit,
    onNavigateToBazaar: (() -> Unit)? = null,
    onNavigateToReports: () -> Unit,
    onNavigateToJomaTk: (() -> Unit)? = null,
    onNavigateToAdminPanel: (() -> Unit)? = null,
    onToggleCalculationMode: ((String) -> Unit)? = null,
    onSaveNotice: ((MessNotice, (Boolean, String) -> Unit) -> Unit)? = null,
    onDeleteNotice: ((String, String) -> Unit)? = null
) {
    var showUnauthorizedDialog by remember { mutableStateOf(false) }
    var showMemberPdfDialog by remember { mutableStateOf(false) }
    var pdfTargetMember by remember { mutableStateOf<Member?>(null) }

    val isFixedDaily = summary.calculationMode == CALCULATION_MODE_FIXED_DAILY
    val todayDateKey = remember { java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date()) }
    val tomorrowDateKey = remember {
        java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, 1) }
            .let { java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(it.time) }
    }
    val hasTodayOrTomorrowDuty = remember(bazaarDuties, todayDateKey, tomorrowDateKey) {
        bazaarDuties.any { it.date == todayDateKey || it.date == tomorrowDateKey }
    }

    if (showMemberPdfDialog) {
        MemberPdfStatementDialog(
            initialMember = pdfTargetMember,
            members = members,
            dailyMeals = dailyMeals,
            expenses = expenses,
            utilities = utilities,
            messName = messName,
            calculationMode = summary.calculationMode,
            fullMealRate = summary.fullMealRate,
            partialMealRate = summary.partialMealRate,
            currentUserDisplayName = currentUserDisplayName,
            language = language,
            onDismiss = { showMemberPdfDialog = false }
        )
    }

    if (showUnauthorizedDialog) {
        AlertDialog(
            onDismissRequest = { showUnauthorizedDialog = false },
            icon = { Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = {
                Text(
                    text = if (language == Language.BENGALI) "অননুমোদিত এক্সেস" else "Unauthorized Action",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (language == Language.BENGALI)
                        "শুধুমাত্র মেস ম্যানেজার/এডমিন হিসাব পদ্ধতি (টগল) পরিবর্তন করতে পারবেন।"
                    else
                        "Only the Mess Manager/Admin is authorized to switch calculation modes."
                )
            },
            confirmButton = {
                TextButton(onClick = { showUnauthorizedDialog = false }) {
                    Text(if (language == Language.BENGALI) "বুঝেছি" else "OK")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Ultra-high-visibility Mess Notice Board on Overview:
        // Hidden completely when no text/notice exists; automatically un-hides when Admin posts in Admin Panel.
        val activeNotices = notices.filter { it.title.isNotBlank() || it.message.isNotBlank() }
        if (activeNotices.isNotEmpty()) {
            item {
                MessNoticeBoardCard(
                    notices = activeNotices,
                    isAdmin = isAdmin,
                    allowManage = false,
                    language = language,
                    onSaveNotice = { draft, onDone ->
                        onSaveNotice?.invoke(draft, onDone) ?: onDone(false, "")
                    },
                    onDeleteNotice = { noticeId, title ->
                        onDeleteNotice?.invoke(noticeId, title)
                    }
                )
            }
        }

        // High-level banner adapting to current mode
        item {
            val fullBannerStr = com.example.ui.components.formatCurrencyRate(summary.fullMealRate)
            val halfBannerStr = com.example.ui.components.formatCurrencyRate(summary.partialMealRate)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isFixedDaily) Color(0xFF1E3A8A) else EmeraldPrimary
                )
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = if (isFixedDaily) {
                            if (language == Language.ENGLISH) "Fixed Daily Package System" else "ফিক্সড দৈনিক প্যাকেজ সিস্টেম"
                        } else {
                            if (language == Language.ENGLISH) "Current Meal Rate" else "বাজার অনুযায়ী বর্তমান মিল রেট"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        if (isFixedDaily) {
                            Text(
                                text = "৳ $fullBannerStr / ৳ $halfBannerStr",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = if (language == Language.ENGLISH) " (Full / Half)" else " (ফুল / হাফ)",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.padding(bottom = 4.dp, start = 6.dp)
                            )
                        } else {
                            Text(
                                text = String.format(Locale.US, "৳ %.2f", summary.mealRate),
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = if (language == Language.ENGLISH) " /meal" else " /প্রতি মিল",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.padding(bottom = 6.dp, start = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isFixedDaily) {
                            if (language == Language.ENGLISH)
                                "Today's Total Mess Meal Cost: ৳${String.format(Locale.US, "%.0f", summary.todayMealCost)} • Monthly Meals Billed: ৳${String.format(Locale.US, "%.0f", summary.totalMealCost)}"
                            else
                                "⚡ আজকের মেসের মোট মিল খরচ: ৳${String.format(Locale.US, "%.0f", summary.todayMealCost)} • চলতি মাসের মোট: ৳${String.format(Locale.US, "%.0f", summary.totalMealCost)}"
                        } else {
                            if (language == Language.ENGLISH)
                                "Total Bazaar: ৳${String.format(Locale.US, "%.1f", summary.totalBazaarCost)} ÷ Total Meals: ${String.format(Locale.US, "%.1f", summary.totalMeals)}"
                            else
                                "মোট বাজার: ৳${String.format(Locale.US, "%.1f", summary.totalBazaarCost)} ÷ মোট মিল: ${String.format(Locale.US, "%.1f", summary.totalMeals)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.95f)
                    )
                }
            }
        }

        // Today's & Tomorrow's Bazaar Duty Roster Quick Card (Shown only when scheduled)
        if (hasTodayOrTomorrowDuty) {
            item {
                TodayBazaarDutyStrip(
                    duties = bazaarDuties,
                    language = language,
                    onOpenBazaarRoster = if (isAdmin) { { onNavigateToAdminPanel?.invoke() } } else null
                )
            }
        }

        // Metrics Grid (2x2)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    title = if (language == Language.ENGLISH) "Total Meals" else "মোট মিল",
                    value = String.format(Locale.US, "%.1f", summary.totalMeals),
                    subtitle = if (language == Language.ENGLISH) "This month" else "চলতি মাসে",
                    icon = Icons.Default.Restaurant,
                    iconTint = AmberSecondary,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = if (language == Language.ENGLISH) "Bazaar Cost" else "বাজার খরচ",
                    value = String.format(Locale.US, "৳%.0f", summary.totalBazaarCost),
                    subtitle = if (language == Language.ENGLISH) "Shared pool" else "শেয়ার্ড বাজার",
                    icon = Icons.Default.ShoppingCart,
                    iconTint = EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    title = if (language == Language.ENGLISH) "Rice In Stock" else "অবশিষ্ট চাউল",
                    value = String.format(Locale.US, "%.1f pots", summary.remainingMessPots),
                    subtitle = if (language == Language.ENGLISH) "Pot balance" else "মোট পটের হিসাব",
                    icon = Icons.Default.Savings,
                    iconTint = Color(0xFF0284C7),
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = if (language == Language.ENGLISH) "Utilities" else "ইউটিলিটি বিল",
                    value = String.format(Locale.US, "৳%.0f", summary.totalUtilityCost),
                    subtitle = if (language == Language.ENGLISH) "৳${String.format(Locale.US, "%.0f", summary.perMemberUtility)}/border" else "৳${String.format(Locale.US, "%.0f", summary.perMemberUtility)}/জন",
                    icon = Icons.Default.Receipt,
                    iconTint = Color(0xFF7C3AED),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Joma Tk Summary Card
        item {
            val totalCash = summary.memberSummaries.sumOf { it.cashDeposited }
            Card(
                onClick = { onNavigateToJomaTk?.invoke() },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(EmeraldPrimary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (language == Language.ENGLISH) "Mess Deposit Fund (Joma Tk)" else "মেস ফান্ডের মোট জমা টাকা",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Text(
                        text = String.format(Locale.US, "৳ %.0f", totalCash),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = EmeraldPrimary
                    )
                }
            }
        }

        // Quick Action Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onNavigateToMealSheet,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF059669),
                        contentColor = Color.White
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF34D399))
                ) {
                    Text(
                        text = if (language == Language.ENGLISH) "Record Today's Meal" else "আজকের মিল তুলুন",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
                Button(
                    onClick = {
                        if (isAdmin) {
                            onNavigateToReports()
                        } else {
                            pdfTargetMember = null
                            showMemberPdfDialog = true
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag(if (isAdmin) "open_reports_button" else "open_member_pdf_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF2563EB),
                        contentColor = Color.White
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF60A5FA))
                ) {
                    if (!isAdmin) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = if (isAdmin) {
                            if (language == Language.ENGLISH) "Monthly Statement" else "মাসের হিসাবপত্র"
                        } else {
                            if (language == Language.ENGLISH) "My Full PDF" else "আমার হিসাব (PDF)"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        // Highlighted Personal PDF Download Card (Clear & High Contrast for All Members)
        item {
            val isDarkTheme = isSystemInDarkTheme()
            val highlightBg = if (isDarkTheme) Color(0xFF0F2942) else Color(0xFFE0F2FE)
            val highlightBorder = Color(0xFF0284C7)
            val highlightTitleColor = if (isDarkTheme) Color(0xFFBAE6FD) else Color(0xFF0C4A6E)

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = highlightBg),
                border = BorderStroke(2.dp, highlightBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("highlighted_pdf_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(highlightBorder),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = "PDF Download",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (language == Language.ENGLISH)
                                    "Download Personal PDF Statement"
                                else
                                    "নিজের হিসাবের PDF ডাউনলোড",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = highlightTitleColor
                            )
                            Text(
                                text = if (language == Language.ENGLISH)
                                    "Tap PDF beside your name below"
                                else
                                    "এখান থেকে বা নামের পাশের PDF বাটনে ট্যাপ করুন",
                                style = MaterialTheme.typography.labelSmall,
                                color = highlightTitleColor.copy(alpha = 0.85f),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            pdfTargetMember = null
                            showMemberPdfDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0284C7),
                            contentColor = Color.White
                        ),
                        border = BorderStroke(1.dp, Color(0xFF7DD3FC)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("banner_pdf_download_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "PDF",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // Section Title: Member Live Standings
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
            ) {
                Text(
                    text = if (language == Language.ENGLISH) "Member Balances" else "সদস্যদের হিসাব",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Member Summary List with Highlighted PDF Button
        items(summary.memberSummaries) { memSummary ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = memSummary.member.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${if (language == Language.ENGLISH) "Meals:" else "মিল:"} ${String.format(Locale.US, "%.1f", memSummary.totalMeals)} • ${if (language == Language.ENGLISH) "Pots:" else "পট:"} ${String.format(Locale.US, "%.1f", memSummary.remainingPots)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Net status badge
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (memSummary.netBalance >= 0) PositiveGreen.copy(alpha = 0.15f)
                                    else MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
                                )
                                .padding(horizontal = 9.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (memSummary.netBalance >= 0)
                                    "+৳${String.format(Locale.US, "%.0f", memSummary.netBalance)} (${if (language == Language.ENGLISH) "Back" else "ফেরত"})"
                                else
                                    "-৳${String.format(Locale.US, "%.0f", -memSummary.netBalance)} (${if (language == Language.ENGLISH) "Due" else "দিবেন"})",
                                color = if (memSummary.netBalance >= 0) PositiveGreen else MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp
                            )
                        }

                        Surface(
                            onClick = {
                                pdfTargetMember = memSummary.member
                                showMemberPdfDialog = true
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF0284C7),
                            border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("download_member_pdf_${memSummary.member.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = if (language == Language.ENGLISH)
                                        "Download PDF for ${memSummary.member.name}"
                                    else
                                        "${memSummary.member.name}-এর PDF ডাউনলোড",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "PDF",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Member-Visible Update History Card (Who, What & Exact Date/Time)
        item {
            Spacer(modifier = Modifier.height(4.dp))
            MemberUpdateHistoryCard(
                auditLogs = auditLogs,
                members = members,
                language = language,
                initialExpanded = false,
                testTagPrefix = "dashboard_update_history"
            )
        }
    }
}
