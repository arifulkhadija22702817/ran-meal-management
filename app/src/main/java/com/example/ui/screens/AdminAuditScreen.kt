package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.Shield
import com.example.data.model.MessBackup
import com.example.ui.components.AdminDangerZoneSection
import com.example.ui.components.AdminManualMealRateCard
import com.example.ui.components.AdminPrivateLoansCard
import com.example.ui.components.ChangeAdminPasswordDialog
import com.example.ui.components.PasswordRequirementChecklist
import com.example.ui.components.formatCurrencyRate
import com.example.util.AdminPasswordValidator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AdminHandoverRecord
import com.example.data.model.AuditLog
import com.example.data.model.CALCULATION_MODE_BAZAAR_RATE
import com.example.data.model.CALCULATION_MODE_FIXED_DAILY
import com.example.data.model.LoanRecord
import com.example.data.model.Member
import com.example.data.model.Mess
import com.example.ui.Language
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.EmeraldPrimary
import java.text.SimpleDateFormat
import java.util.Locale

private enum class AuditFilterCategory(val bnLabel: String, val enLabel: String) {
    ALL("সব আপডেট", "All"),
    MEALS("মিল", "Meals"),
    DEPOSITS("জমা ও চাউল", "Cash & Rice"),
    BAZAAR("বাজার", "Bazaar"),
    UTILITY_EGG("ইউটিলিটি ও ডিম", "Utility & Egg"),
    SYSTEM("রিসেট ও সিস্টেম", "Reset & Admin")
}

@Composable
fun AdminAuditScreen(
    mess: Mess?,
    auditLogs: List<AuditLog>,
    adminHistory: List<AdminHandoverRecord> = emptyList(),
    loans: List<LoanRecord> = emptyList(),
    members: List<Member> = emptyList(),
    backups: List<MessBackup> = emptyList(),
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
    onCreateBackup: (label: String, onComplete: (Boolean, String) -> Unit) -> Unit = { _, _ -> }
) {
    val isFixedDaily = (mess?.calculationMode ?: CALCULATION_MODE_FIXED_DAILY) == CALCULATION_MODE_FIXED_DAILY
    var showTransferDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showMemberDeleteList by remember { mutableStateOf(true) }
    var memberSearchQuery by remember { mutableStateOf("") }
    var memberToDelete by remember { mutableStateOf<Member?>(null) }
    var selectedAuditCategory by remember { mutableStateOf(AuditFilterCategory.ALL) }

    val filteredAuditLogs = remember(auditLogs, selectedAuditCategory) {
        when (selectedAuditCategory) {
            AuditFilterCategory.ALL -> auditLogs
            AuditFilterCategory.MEALS -> auditLogs.filter { it.action.contains("MEAL", ignoreCase = true) }
            AuditFilterCategory.DEPOSITS -> auditLogs.filter {
                it.action.contains("DEPOSIT", ignoreCase = true) || it.action.contains("CASH", ignoreCase = true) || it.action.contains("RICE", ignoreCase = true)
            }
            AuditFilterCategory.BAZAAR -> auditLogs.filter { it.action.contains("EXPENSE", ignoreCase = true) }
            AuditFilterCategory.UTILITY_EGG -> auditLogs.filter {
                it.action.contains("UTILITY", ignoreCase = true) || it.action.contains("EGG", ignoreCase = true)
            }
            AuditFilterCategory.SYSTEM -> auditLogs.filter {
                it.action.contains("RESET", ignoreCase = true) ||
                    it.action.contains("BACKUP", ignoreCase = true) ||
                    it.action.contains("ADMIN", ignoreCase = true) ||
                    it.action.contains("CALC", ignoreCase = true) ||
                    it.action.contains("MEMBER", ignoreCase = true)
            }
        }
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_audit_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Admin Governance & Monthly Manager Transition Card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (language == Language.ENGLISH) "Mess Manager Governance" else "মেস ম্যানেজার ও অ্যাডমিন নিয়ন্ত্রণ",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(AmberSecondary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = AmberSecondary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = if (language == Language.ENGLISH) "Current Manager Gmail:" else "বর্তমান ম্যানেজারের জিমেইল:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = mess?.managerEmail ?: "Not set",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldPrimary
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    if (isAdmin) {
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
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (language == Language.ENGLISH) "🔑 Change / Update Admin Password" else "🔑 মেস অ্যাডমিন পাসওয়ার্ড পরিবর্তন / আপডেট",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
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
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (language == Language.ENGLISH) "Monthly Manager Handover (Gmail Change)" else "মাসিক ম্যানেজার পরিবর্তন ও জিমেইল হস্তান্তর",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = if (language == Language.ENGLISH)
                                "Logged in as border/member. Only the active manager can transfer roles or modify settings."
                            else
                                "আপনি সদস্য হিসেবে লগইন আছেন। শুধুমাত্র সক্রিয় ম্যানেজার দায়িত্ব হস্তান্তর করতে পারবেন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }

        // Strictly Admin-Only: Calculation Mode Switcher + Conditional Manual Meal Rate Setup + Private Money Lending
        if (isAdmin) {
            item {
                val isDark = isSystemInDarkTheme()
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
                                        text = if (language == Language.BENGALI)
                                            "টাকার হিসাব পদ্ধতি (মিল রেট)"
                                        else
                                            "Calculation Mode (Meal Rate)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isFixedDaily) {
                                            if (language == Language.BENGALI)
                                                "১. ফিক্সড দৈনিক প্যাকেজ (${fullRateStr}৳/${halfRateStr}৳)"
                                            else
                                                "1. Fixed Daily Package (${fullRateStr}৳/${halfRateStr}৳)"
                                        } else {
                                            if (language == Language.BENGALI)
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
                                        text = if (language == Language.BENGALI)
                                            "ফিক্সড দৈনিক প্যাকেজ"
                                        else
                                            "Fixed Package",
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
                                        text = if (language == Language.BENGALI)
                                            "বাজারের হিসাব অনুযায়ী"
                                        else
                                            "Bazaar Rate",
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

            // Strictly Admin-Only Member Removal Section (moved out of Daily Meals tab)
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
                                        text = if (language == Language.BENGALI)
                                            "সদস্য ডিলিট ও তালিকা (শুধু অ্যাডমিন)"
                                        else
                                            "Member Removal & List (Admin Only)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (language == Language.BENGALI)
                                            "মোট ${members.size} জন সদস্য • এখান থেকে সদস্য মুছে ফেলা যাবে"
                                        else
                                            "${members.size} total members • Remove members safely here",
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
                                        if (language == Language.BENGALI) "লুকান" else "Hide"
                                    } else {
                                        if (language == Language.BENGALI) "দেখুন (${members.size})" else "Show (${members.size})"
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
                                if (members.size > 4) {
                                    OutlinedTextField(
                                        value = memberSearchQuery,
                                        onValueChange = { memberSearchQuery = it },
                                        placeholder = {
                                            Text(
                                                if (language == Language.BENGALI)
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
                                        text = if (language == Language.BENGALI)
                                            "কোনো সদস্য পাওয়া যায়নি।"
                                        else
                                            "No members found.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                } else {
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
                                                                add(if (language == Language.BENGALI) "রুম: ${member.roomNumber}" else "Room: ${member.roomNumber}")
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
                                                        contentDescription = if (language == Language.BENGALI) "${member.name} ডিলিট" else "Delete ${member.name}",
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = if (language == Language.BENGALI) "ডিলিট" else "Delete",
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

            // Strictly Admin-Only Danger Zone: Full Cloud Auto-Backup, Reset & Restore
            item {
                AdminDangerZoneSection(
                    backups = backups,
                    language = language,
                    onResetData = onResetData,
                    onRestoreBackup = onRestoreBackup,
                    onCreateBackup = onCreateBackup
                )
            }
        }

        // Section Title: Admin Handover History (মাসিক ম্যানেজার পরিবর্তনের ইতিহাস)
        if (adminHistory.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = null,
                        tint = AmberSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (language == Language.ENGLISH) "Monthly Admin Handover History" else "মাসিক ম্যানেজার পরিবর্তনের ইতিহাস",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            items(adminHistory) { record ->
                val handoverDate = record.transferredAt?.toDate()?.let {
                    SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(it)
                } ?: "Recently"

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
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
                                    text = if (language == Language.ENGLISH) "Admin Transferred" else "ম্যানেজার হস্তান্তর",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = EmeraldPrimary
                                )
                            }
                            Text(
                                text = handoverDate,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${if (language == Language.ENGLISH) "From:" else "পূর্বের:"} ${record.previousAdminEmail.ifBlank { "Bootstrap" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${if (language == Language.ENGLISH) "To (Active):" else "নতুন ম্যানেজার:"} ${record.newAdminEmail}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldPrimary
                            )
                        }

                        if (record.note.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${if (language == Language.ENGLISH) "Note:" else "বিবরণ:"} ${record.note}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                            )
                        }

                        if (record.handoverMonth.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${if (language == Language.ENGLISH) "Month:" else "মাস:"} ${record.handoverMonth}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                    }
                }
            }
        }

        // Section Title: Immutable Admin Update History & Audit Trail
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (language == Language.ENGLISH) "Admin Update History & Audit Logs" else "অ্যাডমিন আপডেট হিস্ট্রি ও অডিট ট্রেইল",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF059669).copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = Color(0xFF059669),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (language == Language.BENGALI)
                                "🔒 অপরিবর্তনীয় ইতিহাস: মিল, জমা টাকা, চাউলের স্টক, বাজার ও ইউটিলিটির সব আপডেট এখানে সেভ থাকে। অ্যাডমিন বা মেম্বার কেউ এই হিস্ট্রি ডিলিট বা এডিট করতে পারবেন না।"
                            else
                                "🔒 Immutable History: All Meal, Cash, Rice, Bazaar & Utility updates are permanently logged. Neither Admin nor Member can edit or delete.",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AuditFilterCategory.entries.forEach { category ->
                        val isSelected = selectedAuditCategory == category
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedAuditCategory = category },
                            label = {
                                Text(
                                    text = if (language == Language.BENGALI) category.bnLabel else category.enLabel,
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
                        text = if (language == Language.ENGLISH) "No audit actions logged in this category yet." else "এই ক্যাটাগরিতে এখনও কোনো আপডেট হিস্ট্রি নেই।",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                }
            }
        }

        // List of immutable audit items
        items(filteredAuditLogs) { log ->
            val dateFormatted = log.timestamp?.toDate()?.let {
                SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(it)
            } ?: "Just now"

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
                                text = log.action,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = badgeColor
                            )
                        }
                        Text(
                            text = dateFormatted,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = log.details,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "${if (language == Language.ENGLISH) "Executed by:" else "সম্পাদন করেছেন:"} ${log.performedBy}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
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
            onConfirmTransfer = { currentPass, newEmail, newPass, note, onDone ->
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
                    text = if (language == Language.BENGALI)
                        "সদস্য ডিলিট নিশ্চিতকরণ"
                    else
                        "Confirm Member Deletion",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (language == Language.BENGALI)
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
                        text = if (language == Language.BENGALI) "হ্যাঁ, ডিলিট করুন" else "Yes, Delete",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { memberToDelete = null }) {
                    Text(if (language == Language.BENGALI) "বাতিল" else "Cancel")
                }
            }
        )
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
