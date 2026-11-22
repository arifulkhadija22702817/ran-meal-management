package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AdminHandoverRecord
import com.example.data.model.AuditLog
import com.example.data.model.BazaarDuty
import com.example.data.model.CALCULATION_MODE_BAZAAR_RATE
import com.example.data.model.CALCULATION_MODE_FIXED_DAILY
import com.example.data.model.LOAN_STATUS_PAID
import com.example.data.model.LoanRecord
import com.example.data.model.Member
import com.example.data.model.Mess
import com.example.data.model.MessBackup
import com.example.data.model.MessNotice
import com.example.data.model.MessSummary
import com.example.ui.Language
import com.example.ui.components.AdminDangerZoneSection
import com.example.ui.components.AdminDepletedAlertsSection
import com.example.ui.components.AdminManualMealRateCard
import com.example.ui.components.AdminPrivateLoansCard
import com.example.ui.components.BazaarRosterSection
import com.example.ui.components.ChangeAdminPasswordDialog
import com.example.ui.components.MessNoticeBoardCard
import com.example.ui.components.PasswordRequirementChecklist
import com.example.ui.components.drawLazyListScrollbar
import com.example.ui.components.drawVerticalScrollbar
import com.example.ui.components.formatCurrencyRate
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.EmeraldPrimary
import com.example.util.AdminPasswordValidator
import com.example.util.AuditCategoryFilter
import com.example.util.AuditLogHelper
import com.example.util.DepletedMemberHelper
import java.text.SimpleDateFormat
import java.util.Locale

private enum class AdminWorkspaceTab(
    val bnLabel: String,
    val enLabel: String,
    val icon: ImageVector,
    val tag: String
) {
    HISTORY("আপডেট হিস্ট্রি", "Update Log", Icons.Default.History, "admin_tab_history"),
    RATES("হিসাব ও রেট", "Rates & Mode", Icons.Default.Tune, "admin_tab_rates"),
    ALERTS("বকেয়া তাগাদা", "Due Alerts", Icons.Default.NotificationsActive, "admin_tab_alerts"),
    NOTICE_ROSTER("নোটিশ ও রোস্টার", "Notice & Roster", Icons.Default.Campaign, "admin_tab_notice_roster"),
    LOANS("টাকা ধার", "Loans", Icons.Default.AccountBalance, "admin_tab_loans"),
    MANAGE("ব্যবস্থাপনা", "Manage & Reset", Icons.Default.Settings, "admin_tab_manage")
}

@Composable
fun AdminAuditScreen(
    mess: Mess?,
    auditLogs: List<AuditLog>,
    adminHistory: List<AdminHandoverRecord> = emptyList(),
    loans: List<LoanRecord> = emptyList(),
    members: List<Member> = emptyList(),
    backups: List<MessBackup> = emptyList(),
    notices: List<MessNotice> = emptyList(),
    bazaarDuties: List<BazaarDuty> = emptyList(),
    summary: MessSummary? = null,
    messName: String = mess?.name ?: "Meal Management",
    currentMonth: String = "",
    isAdmin: Boolean,
    language: Language,
    onTransferManager: (newEmail: String, note: String, onDone: (Boolean) -> Unit) -> Unit = { _, _, _ -> },
    onTransferAdmin: (newEmail: String, newUid: String) -> Unit = { _, _ -> },
    onTransferAdminWithPassword: (currentPassword: String, newEmail: String, newPassword: String?, onDone: (Boolean) -> Unit) -> Unit = { _, _, _, _ -> },
    onChangePassword: (oldPass: String?, newPass: String, onDone: (Boolean, String) -> Unit) -> Unit = { _, _, _ -> },
    onToggleCalculationMode: (String) -> Unit = {},
    onSaveMealRates: (fullRate: Double, partialRate: Double, onDone: (Boolean, String) -> Unit) -> Unit = { _, _, _ -> },
    onSaveLoan: (LoanRecord, onDone: (Boolean, String) -> Unit) -> Unit = { _, _ -> },
    onRecordLoanRepayment: (LoanRecord, Double, onDone: (Boolean, String) -> Unit) -> Unit = { _, _, _ -> },
    onDeleteLoan: (String, onDone: (Boolean, String) -> Unit) -> Unit = { _, _ -> },
    onDeleteMember: (memberId: String, memberName: String) -> Unit = { _, _ -> },
    onResetData: (password: String, label: String, onComplete: (Boolean, String) -> Unit) -> Unit = { _, _, _ -> },
    onRestoreBackup: (backupId: String, onComplete: (Boolean, String) -> Unit) -> Unit = { _, _ -> },
    onCreateBackup: (label: String, onComplete: (Boolean, String) -> Unit) -> Unit = { _, _ -> },
    onSaveNotice: (MessNotice, (Boolean, String) -> Unit) -> Unit = { _, onDone -> onDone(false, "") },
    onDeleteNotice: (String, String) -> Unit = { _, _ -> },
    onSaveBazaarDuty: (BazaarDuty, (Boolean, String) -> Unit) -> Unit = { _, onDone -> onDone(false, "") },
    onToggleBazaarDutyCompleted: (BazaarDuty, Boolean) -> Unit = { _, _ -> },
    onDeleteBazaarDuty: (String, String) -> Unit = { _, _ -> },
    onUpdateMember: (Member) -> Unit = {}
) {
    val isDark = isSystemInDarkTheme()
    val isBengali = language == Language.BENGALI
    val isFixedDaily = (mess?.calculationMode ?: CALCULATION_MODE_FIXED_DAILY) == CALCULATION_MODE_FIXED_DAILY

    var selectedTab by rememberSaveable { mutableStateOf(AdminWorkspaceTab.RATES) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showMemberDeleteList by remember { mutableStateOf(true) }
    var memberSearchQuery by remember { mutableStateOf("") }
    var memberToDelete by remember { mutableStateOf<Member?>(null) }

    var selectedAuditCategory by remember { mutableStateOf(AuditCategoryFilter.ALL) }
    var auditSearchQuery by remember { mutableStateOf("") }
    var selectedAuditMemberName by remember { mutableStateOf<String?>(null) }

    val effectiveAuditQuery = remember(auditSearchQuery, selectedAuditMemberName) {
        selectedAuditMemberName ?: auditSearchQuery
    }

    val filteredAuditLogs = remember(auditLogs, selectedAuditCategory, effectiveAuditQuery) {
        AuditLogHelper.filterLogs(auditLogs, selectedAuditCategory, effectiveAuditQuery)
    }

    val filteredMembersForDelete = remember(members, memberSearchQuery) {
        val q = memberSearchQuery.trim()
        if (q.isBlank()) members
        else members.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.roomNumber.contains(q, ignoreCase = true) ||
                it.phone.contains(q, ignoreCase = true)
        }
    }

    val totalLoanDue = remember(loans) {
        loans.filter { it.status != LOAN_STATUS_PAID && it.remainingAmount > 0.0 }
            .sumOf { it.remainingAmount }
    }

    val depletedMembers = remember(summary) {
        DepletedMemberHelper.findDepletedMembers(summary)
    }

    val listState = rememberLazyListState()
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .drawLazyListScrollbar(listState)
            .testTag("admin_audit_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 18.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Clean Compact Admin Control Header + 4-Metric Summary Strip
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isDark) Color(0xFF0F172A) else Color(0xFFF8FAFC)
                ),
                border = BorderStroke(1.2.dp, EmeraldPrimary.copy(alpha = 0.4f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(EmeraldPrimary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = EmeraldPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (isBengali) "অ্যাডমিন কন্ট্রোল প্যানেল" else "Admin Control Center",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "${if (isBengali) "ম্যানেজার:" else "Manager:"} ${mess?.managerEmail?.ifBlank { "Not set" } ?: "Not set"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (isAdmin) EmeraldPrimary.copy(alpha = 0.15f) else AmberSecondary.copy(alpha = 0.18f),
                            border = BorderStroke(
                                1.dp,
                                if (isAdmin) EmeraldPrimary.copy(alpha = 0.5f) else AmberSecondary.copy(alpha = 0.5f)
                            )
                        ) {
                            Text(
                                text = if (isAdmin) {
                                    if (isBengali) "সক্রিয় অ্যাডমিন" else "Active Admin"
                                } else {
                                    if (isBengali) "সদস্য ভিউ" else "Read-Only"
                                },
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isAdmin) EmeraldPrimary else AmberSecondary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AdminStatPill(
                            label = if (isBengali) "মিল পদ্ধতি" else "Mode",
                            value = if (isFixedDaily) {
                                if (isBengali) "প্যাকেজ" else "Package"
                            } else {
                                if (isBengali) "বাজার রেট" else "Bazaar"
                            },
                            tint = if (isFixedDaily) Color(0xFF2563EB) else EmeraldPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        AdminStatPill(
                            label = if (isBengali) "সদস্য" else "Members",
                            value = "${members.size}",
                            tint = Color(0xFF0284C7),
                            modifier = Modifier.weight(1f)
                        )
                        if (isAdmin) {
                            AdminStatPill(
                                label = if (isBengali) "বাকি ধার" else "Loan Due",
                                value = "৳${formatCurrencyRate(totalLoanDue)}",
                                tint = Color(0xFF7C3AED),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        AdminStatPill(
                            label = if (isBengali) "হিস্ট্রি" else "Logs",
                            value = "${auditLogs.size}",
                            tint = AmberSecondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 2. Clean 4-Tab Segmented Navigation Strip (Eliminates vertical clutter)
        if (isAdmin) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminWorkspaceTab.entries.forEach { tab ->
                        val isSelected = selectedTab == tab
                        val activeBg = when (tab) {
                            AdminWorkspaceTab.RATES -> Color(0xFF2563EB)
                            AdminWorkspaceTab.ALERTS -> Color(0xFFE11D48)
                            AdminWorkspaceTab.NOTICE_ROSTER -> Color(0xFFD97706)
                            AdminWorkspaceTab.LOANS -> Color(0xFF7C3AED)
                            AdminWorkspaceTab.MANAGE -> Color(0xFFDC2626)
                            AdminWorkspaceTab.HISTORY -> EmeraldPrimary
                        }
                        val baseLabel = if (isBengali) tab.bnLabel else tab.enLabel
                        val tabLabel = if (tab == AdminWorkspaceTab.ALERTS && depletedMembers.isNotEmpty()) {
                            "$baseLabel (${depletedMembers.size})"
                        } else {
                            baseLabel
                        }
                        Surface(
                            onClick = { selectedTab = tab },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) activeBg else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) activeBg else MaterialTheme.colorScheme.outlineVariant
                            ),
                            shadowElevation = if (isSelected) 3.dp else 0.dp,
                            modifier = Modifier
                                .height(42.dp)
                                .testTag(tab.tag)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                    tint = if (isSelected) Color.White else activeBg,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = tabLabel,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // TAB 1: RATES & CALCULATION MODE
        if (isAdmin && selectedTab == AdminWorkspaceTab.RATES) {
            item {
                val fullRateStr = formatCurrencyRate(mess?.fullMealRate ?: 0.0)
                val halfRateStr = formatCurrencyRate(mess?.partialMealRate ?: 0.0)
                val activeBlue = Color(0xFF2563EB)
                val activeGreen = Color(0xFF10B981)

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        width = 1.5.dp,
                        color = if (isFixedDaily) activeBlue.copy(alpha = 0.7f) else activeGreen.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_calculation_mode_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isFixedDaily) activeBlue.copy(alpha = 0.16f)
                                            else activeGreen.copy(alpha = 0.16f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = null,
                                        tint = if (isFixedDaily) activeBlue else activeGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (isBengali)
                                            "টাকার হিসাব পদ্ধতি (মিল রেট)"
                                        else
                                            "Calculation Mode (Meal Rate)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isFixedDaily) {
                                            if (isBengali)
                                                "১. ফিক্সড দৈনিক প্যাকেজ (${fullRateStr}৳/${halfRateStr}৳)"
                                            else
                                                "1. Fixed Daily Package (${fullRateStr}৳/${halfRateStr}৳)"
                                        } else {
                                            if (isBengali)
                                                "২. বাজারের হিসাব অনুযায়ী মিল রেট"
                                            else
                                                "2. Bazaar Dynamic Meal Rate"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = when {
                                            isFixedDaily && isDark -> Color(0xFF93C5FD)
                                            isFixedDaily -> Color(0xFF1D4ED8)
                                            isDark -> Color(0xFF6EE7B7)
                                            else -> Color(0xFF047857)
                                        }
                                    )
                                }
                            }

                            Switch(
                                checked = isFixedDaily,
                                onCheckedChange = { checked ->
                                    val newMode = if (checked) CALCULATION_MODE_FIXED_DAILY else CALCULATION_MODE_BAZAAR_RATE
                                    onToggleCalculationMode(newMode)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = activeBlue,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = activeGreen
                                ),
                                modifier = Modifier.testTag("admin_calculation_mode_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                onClick = { onToggleCalculationMode(CALCULATION_MODE_FIXED_DAILY) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isFixedDaily) activeBlue else activeBlue.copy(alpha = 0.12f),
                                border = BorderStroke(
                                    width = if (isFixedDaily) 1.5.dp else 1.dp,
                                    color = if (isFixedDaily) Color(0xFF60A5FA) else activeBlue.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_mode_fixed_btn")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                                ) {
                                    if (isFixedDaily) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = if (isBengali) "ফিক্সড দৈনিক প্যাকেজ" else "Fixed Package",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            isFixedDaily -> Color.White
                                            isDark -> Color(0xFF93C5FD)
                                            else -> Color(0xFF1D4ED8)
                                        }
                                    )
                                }
                            }

                            Surface(
                                onClick = { onToggleCalculationMode(CALCULATION_MODE_BAZAAR_RATE) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (!isFixedDaily) activeGreen else activeGreen.copy(alpha = 0.12f),
                                border = BorderStroke(
                                    width = if (!isFixedDaily) 1.5.dp else 1.dp,
                                    color = if (!isFixedDaily) Color(0xFF34D399) else activeGreen.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("admin_mode_bazaar_btn")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                                ) {
                                    if (!isFixedDaily) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = if (isBengali) "বাজারের হিসাব অনুযায়ী" else "Bazaar Rate",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            !isFixedDaily -> Color.White
                                            isDark -> Color(0xFF6EE7B7)
                                            else -> Color(0xFF047857)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                AnimatedVisibility(visible = isFixedDaily) {
                    AdminManualMealRateCard(
                        currentFullRate = mess?.fullMealRate ?: 0.0,
                        currentPartialRate = mess?.partialMealRate ?: 0.0,
                        language = language,
                        onSaveRates = onSaveMealRates
                    )
                }
            }
        }

        // TAB 1.2: DEPLETED CASH & RICE ALERTS (ADMIN ONLY)
        if (isAdmin && selectedTab == AdminWorkspaceTab.ALERTS) {
            item {
                AdminDepletedAlertsSection(
                    depletedMembers = depletedMembers,
                    messName = messName,
                    currentMonth = currentMonth,
                    language = language,
                    onUpdateMember = onUpdateMember
                )
            }
        }

        // TAB 1.5: NOTICE BOARD & BAZAAR DUTY ROSTER MANAGEMENT
        if (isAdmin && selectedTab == AdminWorkspaceTab.NOTICE_ROSTER) {
            item {
                val activeNoticesCount = notices.count { it.title.isNotBlank() || it.message.isNotBlank() }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (activeNoticesCount > 0) Color(0xFFFEF3C7) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(
                            1.2.dp,
                            if (activeNoticesCount > 0) Color(0xFFD97706) else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = if (activeNoticesCount > 0) Color(0xFFB45309) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (activeNoticesCount > 0) {
                                    if (isBengali)
                                        "🟢 ওভারভিউতে ${activeNoticesCount}টি নোটিশ চালু"
                                    else
                                        "🟢 ${activeNoticesCount} notice(s) active on Overview"
                                } else {
                                    if (isBengali)
                                        "⚪ ওভারভিউতে নোটিশ হাইড (নিচে লিখলে দেখাবে)"
                                    else
                                        "⚪ Notice hidden on Overview (add below to show)"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (activeNoticesCount > 0) Color(0xFF78350F) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    MessNoticeBoardCard(
                        notices = notices,
                        isAdmin = isAdmin,
                        allowManage = true,
                        language = language,
                        onSaveNotice = onSaveNotice,
                        onDeleteNotice = onDeleteNotice
                    )
                }
            }

            item {
                BazaarRosterSection(
                    duties = bazaarDuties,
                    members = members,
                    isAdmin = isAdmin,
                    language = language,
                    onSaveDuty = onSaveBazaarDuty,
                    onToggleCompleted = onToggleBazaarDutyCompleted,
                    onDeleteDuty = onDeleteBazaarDuty
                )
            }
        }

        // TAB 2: PRIVATE LOANS (ADMIN ONLY)
        if (isAdmin && selectedTab == AdminWorkspaceTab.LOANS) {
            item {
                AdminPrivateLoansCard(
                    loans = loans,
                    members = members,
                    language = language,
                    onSaveLoan = onSaveLoan,
                    onRecordRepayment = onRecordLoanRepayment,
                    onDeleteLoan = onDeleteLoan
                )
            }
        }

        // TAB 3: GOVERNANCE, MEMBER REMOVAL, DANGER ZONE & HANDOVER HISTORY
        if (isAdmin && selectedTab == AdminWorkspaceTab.MANAGE) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = if (isBengali) "অ্যাডমিন নিরাপত্তা ও দায়িত্ব হস্তান্তর" else "Admin Security & Handover",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${if (isBengali) "নিবন্ধিত জিমেইল:" else "Registered Gmail:"} ${mess?.managerEmail ?: "Not set"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { showChangePasswordDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("change_admin_password_btn"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFD97706),
                                    contentColor = Color.White
                                ),
                                border = BorderStroke(1.dp, Color(0xFFFBBF24))
                            ) {
                                Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isBengali) "🔑 মেস অ্যাডমিন পাসওয়ার্ড পরিবর্তন" else "🔑 Change Admin Password",
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Button(
                                onClick = { showTransferDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("transfer_admin_btn"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF059669),
                                    contentColor = Color.White
                                ),
                                border = BorderStroke(1.dp, Color(0xFF34D399))
                            ) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isBengali) "মাসিক ম্যানেজার পরিবর্তন ও জিমেইল হস্তান্তর" else "Monthly Manager Handover",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Member Removal Card with bounded scroll + visible scrollbar
            item {
                val dangerCrimson = Color(0xFFDC2626)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, dangerCrimson.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_member_delete_card")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(dangerCrimson.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Group,
                                        contentDescription = null,
                                        tint = dangerCrimson,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (isBengali) "সদস্য ডিলিট ও তালিকা" else "Member Removal & List",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isBengali)
                                            "মোট ${members.size} জন সদস্য • স্ক্রল করে ডিলিট করুন"
                                        else
                                            "${members.size} members • Scroll to manage",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Button(
                                onClick = { showMemberDeleteList = !showMemberDeleteList },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (showMemberDeleteList) Color(0xFF475569) else dangerCrimson,
                                    contentColor = Color.White
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (showMemberDeleteList) Color(0xFF94A3B8) else Color(0xFFFCA5A5)
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("toggle_admin_member_delete_list_btn")
                            ) {
                                Icon(
                                    imageVector = if (showMemberDeleteList) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (showMemberDeleteList) {
                                        if (isBengali) "লুকান" else "Hide"
                                    } else {
                                        if (isBengali) "দেখুন (${members.size})" else "Show (${members.size})"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        AnimatedVisibility(visible = showMemberDeleteList) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (members.size > 3) {
                                    OutlinedTextField(
                                        value = memberSearchQuery,
                                        onValueChange = { memberSearchQuery = it },
                                        placeholder = {
                                            Text(
                                                if (isBengali)
                                                    "নাম, রুম বা ফোন দিয়ে খুঁজুন..."
                                                else
                                                    "Search by name, room or phone..."
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("admin_member_delete_search_input")
                                    )
                                }

                                if (filteredMembersForDelete.isEmpty()) {
                                    Text(
                                        text = if (isBengali) "কোনো সদস্য পাওয়া যায়নি।" else "No members found.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                } else {
                                    val membersScroll = rememberScrollState()
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 300.dp)
                                            .drawVerticalScrollbar(membersScroll)
                                            .verticalScroll(membersScroll)
                                            .padding(end = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        filteredMembersForDelete.forEach { member ->
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(34.dp)
                                                                .clip(CircleShape)
                                                                .background(EmeraldPrimary.copy(alpha = 0.16f)),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Person,
                                                                contentDescription = null,
                                                                tint = EmeraldPrimary,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.width(10.dp))
                                                        Column {
                                                            Text(
                                                                text = member.name,
                                                                style = MaterialTheme.typography.titleSmall,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                            val subtitle = buildList {
                                                                if (member.roomNumber.isNotBlank()) {
                                                                    add(if (isBengali) "রুম: ${member.roomNumber}" else "Room: ${member.roomNumber}")
                                                                }
                                                                if (member.phone.isNotBlank()) {
                                                                    add(member.phone)
                                                                }
                                                            }.joinToString(" • ")
                                                            if (subtitle.isNotBlank()) {
                                                                Text(
                                                                    text = subtitle,
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                )
                                                            }
                                                        }
                                                    }

                                                    Button(
                                                        onClick = { memberToDelete = member },
                                                        shape = RoundedCornerShape(10.dp),
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = dangerCrimson,
                                                            contentColor = Color.White
                                                        ),
                                                        border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                        modifier = Modifier
                                                            .height(40.dp)
                                                            .testTag("admin_delete_member_btn_${member.id}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Delete,
                                                            contentDescription = if (isBengali) "${member.name} ডিলিট" else "Delete ${member.name}",
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = if (isBengali) "ডিলিট" else "Delete",
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Danger Zone: Reset & Cloud Backups
            item {
                AdminDangerZoneSection(
                    backups = backups,
                    language = language,
                    onResetData = onResetData,
                    onRestoreBackup = onRestoreBackup,
                    onCreateBackup = onCreateBackup
                )
            }

            // Monthly Admin Handover History (Bounded Scroll with Scrollbar)
            if (adminHistory.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = null,
                                    tint = AmberSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isBengali)
                                        "মাসিক ম্যানেজার পরিবর্তনের ইতিহাস (${adminHistory.size})"
                                    else
                                        "Manager Handover History (${adminHistory.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            val handoverScroll = rememberScrollState()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp)
                                    .drawVerticalScrollbar(handoverScroll)
                                    .verticalScroll(handoverScroll)
                                    .padding(end = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                adminHistory.forEach { record ->
                                    val handoverDate = record.transferredAt?.toDate()?.let {
                                        dateFormat.format(it)
                                    } ?: "Recently"

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(EmeraldPrimary.copy(alpha = 0.15f))
                                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                                ) {
                                                    Text(
                                                        text = if (isBengali) "ম্যানেজার হস্তান্তর" else "Admin Transferred",
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.5.sp,
                                                        color = EmeraldPrimary
                                                    )
                                                }
                                                Text(
                                                    text = handoverDate,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "${if (isBengali) "পূর্বের:" else "From:"} ${record.previousAdminEmail.ifBlank { "Bootstrap" }}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "${if (isBengali) "নতুন ম্যানেজার:" else "To:"} ${record.newAdminEmail}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = EmeraldPrimary
                                            )
                                            if (record.note.isNotBlank()) {
                                                Text(
                                                    text = "${if (isBengali) "বিবরণ:" else "Note:"} ${record.note}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // TAB 4: IMMUTABLE UPDATE HISTORY & MEMBER NAME AUDIT LOGS (or fallback if non-admin)
        if (!isAdmin || selectedTab == AdminWorkspaceTab.HISTORY) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF059669).copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = Color(0xFF059669),
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isBengali)
                                    "🔒 স্থায়ী ইতিহাস (কেউ পরিবর্তন বা মুছতে পারবে না)"
                                else
                                    "🔒 Immutable History (cannot be edited or deleted)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Quick Member Name Filter Chips
                    if (members.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = selectedAuditMemberName == null,
                                onClick = { selectedAuditMemberName = null },
                                label = {
                                    Text(
                                        text = if (isBengali) "সকল সদস্য" else "All Members",
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selectedAuditMemberName == null) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF2563EB),
                                    selectedLabelColor = Color.White
                                )
                            )
                            members.forEach { member ->
                                val isSelected = selectedAuditMemberName == member.name
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedAuditMemberName = if (isSelected) null else member.name
                                        if (!isSelected) auditSearchQuery = ""
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Person,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = member.name,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFF2563EB),
                                        selectedLabelColor = Color.White,
                                        selectedLeadingIconColor = Color.White
                                    )
                                )
                            }
                        }
                    }

                    // Search box by member name or keyword
                    OutlinedTextField(
                        value = auditSearchQuery,
                        onValueChange = {
                            auditSearchQuery = it
                            selectedAuditMemberName = null
                        },
                        placeholder = {
                            Text(
                                text = if (isBengali) "সদস্যের নাম বা বিবরণ দিয়ে খুঁজুন..." else "Search by member name or details...",
                                fontSize = 12.5.sp
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (auditSearchQuery.isNotBlank() || selectedAuditMemberName != null) {
                                IconButton(onClick = {
                                    auditSearchQuery = ""
                                    selectedAuditMemberName = null
                                }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("audit_member_search_input")
                    )

                    // Category filter chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AuditCategoryFilter.entries.forEach { category ->
                            val isSelected = selectedAuditCategory == category
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedAuditCategory = category },
                                label = {
                                    Text(
                                        text = if (isBengali) category.bnLabel else category.enLabel,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 11.5.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldPrimary,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("audit_filter_${category.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (filteredAuditLogs.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isBengali) "এই ফিল্টারে এখনও কোনো আপডেট হিস্ট্রি নেই।" else "No audit actions logged in this filter yet.",
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                        )
                    }
                }
            } else {
                items(filteredAuditLogs, key = { it.id.ifBlank { "${it.action}_${it.details}_${it.timestamp}" } }) { log ->
                    val dateFormatted = log.timestamp?.toDate()?.let {
                        dateFormat.format(it)
                    } ?: if (isBengali) "এইমাত্র" else "Just now"

                    val badgeColor = when {
                        log.action.contains("RESET", ignoreCase = true) || log.action.contains("DELETE", ignoreCase = true) -> Color(0xFFDC2626)
                        log.action.contains("CASH", ignoreCase = true) || log.action.contains("RICE", ignoreCase = true) -> Color(0xFF059669)
                        log.action.contains("MEAL", ignoreCase = true) -> Color(0xFF2563EB)
                        log.action.contains("EXPENSE", ignoreCase = true) -> Color(0xFFD97706)
                        log.action.contains("UTILITY", ignoreCase = true) || log.action.contains("EGG", ignoreCase = true) -> Color(0xFF7C3AED)
                        else -> AmberSecondary
                    }

                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(badgeColor.copy(alpha = 0.15f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = AuditLogHelper.actionDisplayLabel(log.action, isBengali),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = badgeColor
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = dateFormatted,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = log.details,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = "${if (isBengali) "সম্পাদন করেছেন:" else "Executed by:"} ${log.performedBy}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                            )
                        }
                    }
                }
            }
        }
    }

    // Change Admin Password Dialog
    if (showChangePasswordDialog) {
        ChangeAdminPasswordDialog(
            hasExistingPassword = (mess?.adminPassword ?: "").isNotBlank(),
            language = language,
            onDismiss = { showChangePasswordDialog = false },
            onChangePassword = onChangePassword
        )
    }

    // Monthly Transfer Admin Dialog
    if (showTransferDialog) {
        MonthlyTransferAdminDialog(
            currentManagerEmail = mess?.managerEmail ?: "",
            hasExistingPassword = (mess?.adminPassword ?: "").isNotBlank(),
            language = language,
            onDismiss = { showTransferDialog = false },
            onConfirmTransfer = { currentPass, newEmail, newPass, _, onDone ->
                onTransferAdminWithPassword(currentPass, newEmail, newPass, onDone)
            }
        )
    }

    // Admin Confirm Member Delete Dialog
    memberToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { memberToDelete = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = Color(0xFFDC2626),
                    modifier = Modifier.size(34.dp)
                )
            },
            title = {
                Text(
                    text = if (isBengali) "সদস্য ডিলিট নিশ্চিতকরণ" else "Confirm Member Deletion",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (isBengali)
                        "আপনি কি নিশ্চিতভাবে '${target.name}'-কে মেস তালিকা থেকে ডিলিট করতে চান? এই কাজটি ক্লাউডে অডিট লগে সংরক্ষিত হবে।"
                    else
                        "Are you sure you want to permanently remove '${target.name}' from the mess member list?",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMember(target.id, target.name)
                        memberToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFDC2626),
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                    modifier = Modifier.testTag("admin_confirm_delete_member_btn")
                ) {
                    Text(
                        text = if (isBengali) "হ্যাঁ, ডিলিট করুন" else "Yes, Delete",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { memberToDelete = null }) {
                    Text(if (isBengali) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun AdminStatPill(
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MonthlyTransferAdminDialog(
    currentManagerEmail: String,
    hasExistingPassword: Boolean,
    language: Language,
    onDismiss: () -> Unit,
    onConfirmTransfer: (currentPass: String, newEmail: String, newPassword: String?, note: String, onDone: (Boolean) -> Unit) -> Unit
) {
    var currentPassword by remember { mutableStateOf("") }
    var newEmail by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = EmeraldPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (language == Language.ENGLISH) "Monthly Manager Handover" else "মাসিক ম্যানেজার হস্তান্তর ও জিমেইল পরিবর্তন")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (language == Language.ENGLISH)
                        "Active manager: $currentManagerEmail"
                    else
                        "বর্তমান ম্যানেজার: $currentManagerEmail",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (hasExistingPassword) {
                    OutlinedTextField(
                        value = currentPassword,
                        onValueChange = { currentPassword = it; errorMessage = null },
                        label = { Text(if (language == Language.ENGLISH) "Your Current Admin Password *" else "আপনার বর্তমান অ্যাডমিন পাসওয়ার্ড *") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = newEmail,
                    onValueChange = { newEmail = it; errorMessage = null },
                    label = { Text(if (language == Language.ENGLISH) "New Manager Gmail *" else "নতুন ম্যানেজারের Gmail এড্রেস *") },
                    placeholder = { Text("newmanager@gmail.com") },
                    leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it; errorMessage = null },
                    label = { Text(if (language == Language.ENGLISH) "New Manager Password (8-12 chars) *" else "নতুন ম্যানেজারের পাসওয়ার্ড (৮-১২ অক্ষর) *") },
                    placeholder = { Text(if (language == Language.ENGLISH) "8-12 chars, letter+number+special" else "৮-১২ অক্ষর, বর্ণ+সংখ্যা+স্পেশাল চিহ্ন") },
                    leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (newPassword.isNotBlank()) {
                    PasswordRequirementChecklist(password = newPassword, language = language)
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(if (language == Language.ENGLISH) "Handover Note / Month" else "হস্তান্তর বিবরণ / মাস") },
                    placeholder = { Text(if (language == Language.ENGLISH) "e.g. November 2026 Manager" else "যেমন: নভেম্বর ২০২৬ মেস ম্যানেজার") },
                    leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanEmail = newEmail.trim().lowercase()
                    if (hasExistingPassword && currentPassword.isBlank()) {
                        errorMessage = if (language == Language.ENGLISH) "Please enter your current admin password" else "আপনার বর্তমান অ্যাডমিন পাসওয়ার্ড লিখুন"
                        return@Button
                    }
                    if (cleanEmail.isBlank() || !cleanEmail.contains("@") || !cleanEmail.contains(".")) {
                        errorMessage = if (language == Language.ENGLISH) "Please enter a valid Gmail" else "সঠিক জিমেইল এড্রেস লিখুন"
                        return@Button
                    }
                    if (cleanEmail == currentManagerEmail.lowercase()) {
                        errorMessage = if (language == Language.ENGLISH) "New manager email cannot be the same as current" else "নতুন ম্যানেজারের ইমেইল বর্তমান ইমেইল থেকে আলাদা হতে হবে"
                        return@Button
                    }
                    val cleanNewPass = newPassword.trim()
                    if (cleanNewPass.isBlank()) {
                        errorMessage = if (language == Language.ENGLISH) "Please enter a password for the new manager" else "নতুন ম্যানেজারের জন্য পাসওয়ার্ড লিখুন"
                        return@Button
                    }
                    val (valid, passErr) = AdminPasswordValidator.validate(cleanNewPass)
                    if (!valid) {
                        errorMessage = passErr
                        return@Button
                    }
                    isSubmitting = true
                    val handoverNote = note.trim().ifBlank { "Monthly Manager Handover" }
                    onConfirmTransfer(currentPassword.trim(), cleanEmail, cleanNewPass, handoverNote) { success ->
                        isSubmitting = false
                        if (success) {
                            onDismiss()
                        } else {
                            errorMessage = if (language == Language.ENGLISH) "Handover failed! Check password or network." else "হস্তান্তর ব্যর্থ হয়েছে! বর্তমান পাসওয়ার্ড বা নেটওয়ার্ক পরীক্ষা করুন।"
                        }
                    }
                },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF059669),
                    contentColor = Color.White
                ),
                border = BorderStroke(1.dp, Color(0xFF34D399))
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(
                        text = if (language == Language.ENGLISH) "Confirm Handover" else "হস্তান্তর নিশ্চিত করুন",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting
            ) {
                Text(if (language == Language.ENGLISH) "Cancel" else "বাতিল")
            }
        }
    )
}
