package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DEPOSIT_TYPE_CASH
import com.example.data.model.DepositHistoryRecord
import com.example.data.model.Member
import com.example.data.model.MemberSummary
import com.example.data.model.MessSummary
import com.example.ui.Language
import com.example.ui.components.MemberDepositHistorySection
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PositiveGreen
import com.google.firebase.Timestamp
import java.util.Locale

private data class PendingCashDeposit(
    val member: Member,
    val amountToAdd: Double,
    val note: String
)

@Composable
fun JomaTkScreen(
    summary: MessSummary,
    currentMonth: String,
    messName: String,
    isAdmin: Boolean,
    language: Language,
    depositHistories: List<DepositHistoryRecord> = emptyList(),
    lastResetAt: Timestamp? = null,
    onAddCashDeposit: (member: Member, amountToAdd: Double, note: String) -> Unit = { _, _, _ -> },
    onUpdateMemberDeposit: (member: Member) -> Unit
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()

    var memberToAddDeposit by remember { mutableStateOf<MemberSummary?>(null) }
    var pendingConfirmation by remember { mutableStateOf<PendingCashDeposit?>(null) }
    var memberToEditPhone by remember { mutableStateOf<Member?>(null) }

    val totalCashDeposited = summary.memberSummaries.sumOf { it.cashDeposited }
    val totalCostIncurred = summary.memberSummaries.sumOf { it.totalCost }
    val totalRefundable = summary.memberSummaries.filter { it.netBalance > 0 }.sumOf { it.netBalance }
    val totalDueCollectable = summary.memberSummaries.filter { it.netBalance < 0 }.sumOf { -it.netBalance }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("joma_tk_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // High-level Financial Fund Summary Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = EmeraldPrimary),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = if (language == Language.BENGALI) "মেস ফান্ডের মোট জমা টাকা (Joma Tk)" else "Total Mess Deposit Fund",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = String.format(Locale.US, "৳ %.2f", totalCashDeposited),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.15f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = if (language == Language.BENGALI) "মোট খাওয়া খরচ" else "Total Cost",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Text(
                                text = String.format(Locale.US, "৳ %.0f", totalCostIncurred),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Column {
                            Text(
                                text = if (language == Language.BENGALI) "মেস ফেরত দিবে" else "Total Refund",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Text(
                                text = String.format(Locale.US, "+৳ %.0f", totalRefundable),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFA7F3D0)
                            )
                        }
                        Column {
                            Text(
                                text = if (language == Language.BENGALI) "বকেয়া আদায়যোগ্য" else "Total Due",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Text(
                                text = String.format(Locale.US, "-৳ %.0f", totalDueCollectable),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFCA5A5)
                            )
                        }
                    }
                }
            }
        }

        // Anti-Corruption Immutable History & 24h Lock Banner
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isDark) Color(0xFF064E3B).copy(alpha = 0.4f) else Color(0xFFF0FDF4),
                border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (language == Language.BENGALI)
                            "নিরাপত্তা নীতি: শুধুমাত্র নতুন টাকা যোগ করা যাবে। প্রতিটি জমার হিস্ট্রি স্থায়ীভাবে সংরক্ষিত হয়, ১ম আপডেট থেকে ২৪ ঘণ্টা পর অটো-লক হয় এবং কেউ ডিলিট বা পরিবর্তন করতে পারবেন না।"
                        else
                            "Anti-Corruption Policy: Deposits are add-only. Every entry creates an immutable history auto-locked 24h after 1st update and cannot be deleted.",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDark) Color(0xFFA7F3D0) else Color(0xFF065F46)
                    )
                }
            }
        }

        // Section Title
        item {
            Text(
                text = if (language == Language.BENGALI) "সদস্যদের জমা টাকা ও হিস্ট্রি" else "Members Cash Deposits & History",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        // Members List with Detailed Joma Tk Card + Immutable Deposit History
        items(summary.memberSummaries, key = { it.member.id }) { memSummary ->
            val member = memSummary.member
            val isRefund = memSummary.netBalance > 0
            val isDue = memSummary.netBalance < 0
            val isOutOfMoney = memSummary.netBalance < 0
            val isOutOfRice = memSummary.remainingPots <= 0
            val isDepleted = isOutOfMoney || isOutOfRice

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = when {
                        isDepleted && isDark -> Color(0xFF3F1D1D)
                        isDepleted -> Color(0xFFFFF5F5)
                        else -> MaterialTheme.colorScheme.surface
                    }
                ),
                border = if (isDepleted) BorderStroke(1.5.dp, Color(0xFFEF4444).copy(alpha = 0.7f)) else null,
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Member Info & Balance Badge Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(if (isDepleted) Color(0xFFFEE2E2) else MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = member.name.take(1).uppercase(),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = if (isDepleted) Color(0xFFB91C1C) else MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                if (isDepleted) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xFFFEE2E2))
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = member.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFFB91C1C)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = when {
                                            isOutOfMoney && isOutOfRice -> "⚠️ টাকা ও চাউল শেষ (টাকা ও চাউল জমা দেওয়া লাগবে)"
                                            isOutOfMoney -> "⚠️ টাকা শেষ (ম্যানেজারকে টাকা দেওয়া লাগবে)"
                                            else -> "⚠️ চাউল শেষ (চাউল পট জমা লাগবে)"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626)
                                    )
                                } else {
                                    Text(
                                        text = member.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${if (member.phone.isNotBlank()) member.phone else "নম্বর নেই"} ${if (member.roomNumber.isNotBlank()) "• রুম: ${member.roomNumber}" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (isAdmin) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        IconButton(
                                            onClick = { memberToEditPhone = member },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Edit Phone",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Final Result Badge (Back Pabe / Manager k Dibe)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    when {
                                        isRefund -> PositiveGreen.copy(alpha = 0.15f)
                                        isDue -> MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = when {
                                    isRefund -> if (language == Language.BENGALI)
                                        "ফেরত পাবে: +৳${String.format(Locale.US, "%.0f", memSummary.netBalance)}"
                                    else
                                        "Refund: +৳${String.format(Locale.US, "%.0f", memSummary.netBalance)}"
                                    isDue -> if (language == Language.BENGALI)
                                        "ম্যানেজারকে দিবে: -৳${String.format(Locale.US, "%.0f", -memSummary.netBalance)}"
                                    else
                                        "Due: -৳${String.format(Locale.US, "%.0f", -memSummary.netBalance)}"
                                    else -> if (language == Language.BENGALI) "হিসাব সমান (০)" else "Nil (0)"
                                },
                                color = when {
                                    isRefund -> PositiveGreen
                                    isDue -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // 2-Column Clean Breakdown Box
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (language == Language.BENGALI) "💵 জমা দেওয়া টাকা (Joma)" else "💵 Cash Deposited",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = String.format(Locale.US, "৳ %.2f", member.cashDeposits),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = EmeraldPrimary
                            )
                        }

                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (language == Language.BENGALI) "🍲 মোট খাওয়া খরচ (Cost)" else "🍲 Consumed Cost",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = String.format(Locale.US, "৳ %.2f", memSummary.totalCost),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (language == Language.BENGALI)
                                    "(${String.format(Locale.US, "%.1f", memSummary.totalMeals)} মিল + বিল)"
                                else
                                    "(${String.format(Locale.US, "%.1f", memSummary.totalMeals)} meals + bill)",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Immutable Member Cash Deposit History (Visible to both Members & Admin; undeletable)
                    MemberDepositHistorySection(
                        memberId = member.id,
                        depositType = DEPOSIT_TYPE_CASH,
                        records = depositHistories,
                        lastResetAt = lastResetAt,
                        language = language
                    )

                    // Admin-only: Add Cash Deposit (Additive only, overwrite removed)
                    if (isAdmin) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { memberToAddDeposit = memSummary },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("add_cash_deposit_btn_${member.id}"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF059669),
                                contentColor = Color.White
                            ),
                            border = BorderStroke(1.dp, Color(0xFF34D399))
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (language == Language.BENGALI) "নতুন টাকা যোগ (+)" else "Add Cash Deposit (+)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    // Additive-Only Dialog: Add New Cash Deposit
    if (memberToAddDeposit != null) {
        val memSummary = memberToAddDeposit!!
        val member = memSummary.member
        var amountInput by remember { mutableStateOf("") }
        var noteInput by remember { mutableStateOf("") }
        var inputError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { memberToAddDeposit = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Payments,
                    contentDescription = null,
                    tint = EmeraldPrimary,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = if (language == Language.BENGALI)
                        "${member.name}-এর নতুন টাকা যোগ (+)"
                    else
                        "Add Cash Deposit for ${member.name}",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (language == Language.BENGALI)
                            "বর্তমানে মোট জমা: ৳${String.format(Locale.US, "%.2f", member.cashDeposits)}"
                        else
                            "Current Total Deposit: ৳${String.format(Locale.US, "%.2f", member.cashDeposits)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = EmeraldPrimary
                    )

                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = {
                            amountInput = it
                            inputError = null
                        },
                        label = {
                            Text(
                                if (language == Language.BENGALI) "নতুন জমা দেওয়ার পরিমাণ (৳) *"
                                else "New Cash Amount to Add (৳) *"
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = inputError != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cash_deposit_amount_input")
                    )

                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = {
                            Text(
                                if (language == Language.BENGALI) "মন্তব্য / নোট (ঐচ্ছিক)"
                                else "Note (Optional)"
                            )
                        },
                        placeholder = {
                            Text(if (language == Language.BENGALI) "যেমন: ২য় কিস্তি / বিকাশ" else "e.g. 2nd installment")
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cash_deposit_note_input")
                    )

                    if (inputError != null) {
                        Text(text = inputError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    val parsed = (amountInput.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    val projectedTotal = member.cashDeposits + parsed
                    val projectedBalance = projectedTotal - memSummary.totalCost

                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = if (language == Language.BENGALI)
                                    "যোগ করার পর মোট জমা: ৳${String.format(Locale.US, "%.0f", projectedTotal)}"
                                else
                                    "Projected Total Deposit: ৳${String.format(Locale.US, "%.0f", projectedTotal)}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = if (projectedBalance >= 0) {
                                    if (language == Language.BENGALI) "👉 সদস্য ফেরত পাবে: +৳${String.format(Locale.US, "%.0f", projectedBalance)}"
                                    else "Refund: +৳${String.format(Locale.US, "%.0f", projectedBalance)}"
                                } else {
                                    if (language == Language.BENGALI) "👉 ম্যানেজারকে দিতে হবে: -৳${String.format(Locale.US, "%.0f", -projectedBalance)}"
                                    else "Due to Manager: -৳${String.format(Locale.US, "%.0f", -projectedBalance)}"
                                },
                                fontSize = 12.sp,
                                color = if (projectedBalance >= 0) PositiveGreen else MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = amountInput.toDoubleOrNull()
                        if (parsed == null || parsed <= 0.0) {
                            inputError = if (language == Language.BENGALI) "সঠিক টাকার পরিমাণ (> ০) লিখুন" else "Enter valid amount (> 0)"
                        } else {
                            pendingConfirmation = PendingCashDeposit(member, parsed, noteInput.trim())
                            memberToAddDeposit = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF059669),
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color(0xFF34D399)),
                    modifier = Modifier.testTag("cash_deposit_continue_btn")
                ) {
                    Text(
                        text = if (language == Language.BENGALI) "এগিয়ে যান" else "Continue",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { memberToAddDeposit = null }) {
                    Text(if (language == Language.BENGALI) "বাতিল" else "Cancel")
                }
            }
        )
    }

    // Confirmation Alert before saving cash deposit + immutable history
    if (pendingConfirmation != null) {
        val pending = pendingConfirmation!!
        val newTotal = pending.member.cashDeposits + pending.amountToAdd
        AlertDialog(
            onDismissRequest = { pendingConfirmation = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = EmeraldPrimary,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = if (language == Language.BENGALI) "জমা টাকা নিশ্চিতকরণ" else "Confirm Cash Deposit",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (language == Language.BENGALI)
                        "'${pending.member.name}'-এর জমায় +৳${String.format(Locale.US, "%.0f", pending.amountToAdd)} যোগ করে মোট ৳${String.format(Locale.US, "%.0f", newTotal)} করতে চান? এটি স্থায়ী হিস্ট্রিতে সেভ হবে এবং ডিলিট করা যাবে না।"
                    else
                        "Add +৳${String.format(Locale.US, "%.0f", pending.amountToAdd)} to '${pending.member.name}' (New total: ৳${String.format(Locale.US, "%.0f", newTotal)})? This creates a permanent undeletable history entry.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddCashDeposit(pending.member, pending.amountToAdd, pending.note)
                        pendingConfirmation = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF059669),
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color(0xFF34D399)),
                    modifier = Modifier.testTag("cash_deposit_confirm_save_btn")
                ) {
                    Text(
                        text = if (language == Language.BENGALI) "হ্যাঁ, সংরক্ষণ করুন" else "Yes, Save",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmation = null }) {
                    Text(if (language == Language.BENGALI) "বাতিল" else "Cancel")
                }
            }
        )
    }

    // Phone Edit Dialog
    if (memberToEditPhone != null) {
        val targetMember = memberToEditPhone!!
        var phoneInput by remember { mutableStateOf(targetMember.phone) }

        AlertDialog(
            onDismissRequest = { memberToEditPhone = null },
            icon = { Icon(Icons.Default.Phone, contentDescription = null, tint = EmeraldPrimary) },
            title = {
                Text(
                    text = if (language == Language.BENGALI)
                        "${targetMember.name} এর ফোন নম্বর"
                    else
                        "Phone Number for ${targetMember.name}",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (language == Language.BENGALI)
                            "সদস্যের যোগাযোগের মোবাইল নম্বর প্রদান করুন:"
                        else
                            "Enter the member's contact mobile number:"
                    )
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it },
                        label = { Text(if (language == Language.BENGALI) "ফোন নম্বর (যেমন: 017xxxxxxxx)" else "Phone Number") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val updated = targetMember.copy(phone = phoneInput.trim())
                        onUpdateMemberDeposit(updated)
                        memberToEditPhone = null
                        Toast.makeText(
                            context,
                            if (language == Language.BENGALI) "ফোন নম্বর সংরক্ষিত হয়েছে!" else "Phone number saved!",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF059669),
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color(0xFF34D399))
                ) {
                    Text(
                        text = if (language == Language.BENGALI) "সংরক্ষণ করুন" else "Save",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { memberToEditPhone = null }) {
                    Text(if (language == Language.BENGALI) "বাতিল" else "Cancel")
                }
            }
        )
    }
}
