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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RiceBowl
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DEPOSIT_TYPE_RICE
import com.example.data.model.DepositHistoryRecord
import com.example.data.model.Member
import com.example.data.model.MemberSummary
import com.example.data.model.MessSummary
import com.example.ui.Language
import com.example.ui.components.MemberDepositHistorySection
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PositiveGreen
import com.google.firebase.Timestamp
import java.util.Locale

private data class PendingRiceDeposit(
    val member: Member,
    val potsToAdd: Double,
    val note: String
)

@Composable
fun RiceStockScreen(
    summary: MessSummary,
    isAdmin: Boolean,
    language: Language,
    depositHistories: List<DepositHistoryRecord> = emptyList(),
    lastResetAt: Timestamp? = null,
    onAddRiceDeposit: (member: Member, potsToAdd: Double, note: String) -> Unit = { _, _, _ -> }
) {
    val isDark = isSystemInDarkTheme()
    var memberToAddRice by remember { mutableStateOf<MemberSummary?>(null) }
    var pendingConfirmation by remember { mutableStateOf<PendingRiceDeposit?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("rice_stock_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // High-level Pot Summary Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0369A1)),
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
                                text = if (language == Language.ENGLISH) "Total Mess Rice Inventory" else "মেসের সার্বিক চাউলের হিসাব",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${String.format(Locale.US, "%.1f", summary.remainingMessPots)} ${if (language == Language.ENGLISH) "pots left" else "পট মজুদ"}",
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
                                imageVector = Icons.Default.Savings,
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
                            .background(Color.Black.copy(alpha = 0.16f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PotMetric(
                            label = if (language == Language.ENGLISH) "Total Deposited" else "মোট জমা চাউল",
                            value = "${String.format(Locale.US, "%.1f", summary.totalPotsDeposited)} ${if (language == Language.BENGALI) "পট" else "pots"}",
                            textColor = Color.White
                        )
                        PotMetric(
                            label = if (language == Language.ENGLISH) "Consumed" else "মোট খাওয়া",
                            value = "${String.format(Locale.US, "%.1f", summary.totalPotsConsumed)} ${if (language == Language.BENGALI) "পট" else "pots"}",
                            textColor = Color(0xFFFDE68A)
                        )
                        PotMetric(
                            label = if (language == Language.ENGLISH) "In Stock" else "মজুদ চাউল",
                            value = "${String.format(Locale.US, "%.1f", summary.remainingMessPots)} ${if (language == Language.BENGALI) "পট" else "pots"}",
                            textColor = Color(0xFFA7F3D0)
                        )
                    }
                }
            }
        }

        // Anti-Corruption Immutable History & 24h Lock Banner
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isDark) Color(0xFF0C4A6E).copy(alpha = 0.45f) else Color(0xFFF0F9FF),
                border = BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = if (isDark) Color(0xFF7DD3FC) else Color(0xFF0369A1),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (language == Language.BENGALI)
                            "নিরাপত্তা নীতি: শুধুমাত্র নতুন চাউল যোগ করা যাবে। প্রতিটি চাউল জমার হিস্ট্রি স্থায়ীভাবে সংরক্ষিত হয়, ১ম আপডেট থেকে ২৪ ঘণ্টা পর অটো-লক হয় এবং কেউ ডিলিট বা এডিট করতে পারবেন না।"
                        else
                            "Anti-Corruption Policy: Rice deposits are add-only. Every pot deposit creates an immutable history auto-locked 24h after 1st update and cannot be deleted.",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDark) Color(0xFFBAE6FD) else Color(0xFF075985)
                    )
                }
            }
        }

        item {
            Text(
                text = if (language == Language.ENGLISH) "Member Rice Balances & History" else "সদস্যভিত্তিক চাউলের স্টক ও জমার ইতিহাস",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        // Member breakdown with immutable rice deposit history
        items(summary.memberSummaries, key = { it.member.id }) { memSummary ->
            val member = memSummary.member
            val remaining = memSummary.remainingPots
            val isDeficit = remaining < 0
            val isOutOfRice = remaining <= 0.0
            val isOutOfMoney = memSummary.netBalance < 0
            val isDepleted = isOutOfRice || isOutOfMoney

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
                                    .background(if (isDepleted) Color(0xFFFEE2E2) else AmberSecondary.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = member.name.take(1).uppercase(),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = if (isDepleted) Color(0xFFB91C1C) else AmberSecondary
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
                                            isOutOfRice && isOutOfMoney -> "⚠️ চাউল ও টাকা শেষ (চাউল পট ও টাকা জমা লাগবে)"
                                            isOutOfRice -> "⚠️ চাউল শেষ (চাউল পট জমা লাগবে)"
                                            else -> "⚠️ টাকা শেষ (ম্যানেজারকে টাকা দেওয়া লাগবে)"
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
                                if (member.roomNumber.isNotBlank()) {
                                    Text(
                                        text = if (language == Language.BENGALI) "রুম: ${member.roomNumber}" else "Room: ${member.roomNumber}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        // Remaining Pots Badge
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isDeficit) MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
                                    else PositiveGreen.copy(alpha = 0.15f)
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = if (isDeficit)
                                    "${String.format(Locale.US, "%.1f", remaining)} (${if (language == Language.ENGLISH) "Deficit" else "ঘাটতি"})"
                                else
                                    "+${String.format(Locale.US, "%.1f", remaining)} (${if (language == Language.ENGLISH) "Left" else "অবশিষ্ট"})",
                                color = if (isDeficit) MaterialTheme.colorScheme.error else PositiveGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // 2-Column Clean Breakdown Box (Deposited vs Consumed)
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
                                text = if (language == Language.BENGALI) "🍚 জমা দেওয়া চাউল" else "🍚 Rice Deposited",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${String.format(Locale.US, "%.1f", member.potDeposits)} ${if (language == Language.BENGALI) "পট" else "pots"}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF0284C7)
                            )
                        }

                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (language == Language.BENGALI) "🍽️ মোট খাওয়া চাউল" else "🍽️ Rice Consumed",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${String.format(Locale.US, "%.1f", memSummary.totalPotsConsumed)} ${if (language == Language.BENGALI) "পট" else "pots"}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Immutable Member Rice Deposit History (Visible to both Members & Admin; undeletable)
                    MemberDepositHistorySection(
                        memberId = member.id,
                        depositType = DEPOSIT_TYPE_RICE,
                        records = depositHistories,
                        lastResetAt = lastResetAt,
                        language = language
                    )

                    if (isAdmin) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { memberToAddRice = memSummary },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("add_rice_deposit_btn_${member.id}"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF0284C7),
                                contentColor = Color.White
                            ),
                            border = BorderStroke(1.dp, Color(0xFF38BDF8))
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (language == Language.BENGALI) "নতুন চাউল যোগ (+)" else "Add Rice Pots (+)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    // Additive-Only Dialog: Add New Rice Pot Deposit
    if (memberToAddRice != null) {
        val memSummary = memberToAddRice!!
        val member = memSummary.member
        var potsInput by remember { mutableStateOf("") }
        var noteInput by remember { mutableStateOf("") }
        var inputError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { memberToAddRice = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.RiceBowl,
                    contentDescription = null,
                    tint = Color(0xFF0284C7),
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text(
                    text = if (language == Language.ENGLISH)
                        "Add Rice Pots for ${member.name}"
                    else
                        "${member.name}-এর নতুন চাউল যোগ (+)",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (language == Language.ENGLISH)
                            "Current Total Deposited: ${String.format(Locale.US, "%.1f", member.potDeposits)} pots"
                        else
                            "বর্তমানে মোট জমা চাউল: ${String.format(Locale.US, "%.1f", member.potDeposits)} পট",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF0284C7)
                    )

                    OutlinedTextField(
                        value = potsInput,
                        onValueChange = {
                            potsInput = it
                            inputError = null
                        },
                        label = {
                            Text(
                                if (language == Language.ENGLISH) "New Pots to Add *"
                                else "নতুন জমা দেওয়ার পট সংখ্যা *"
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = inputError != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rice_deposit_amount_input")
                    )

                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = {
                            Text(
                                if (language == Language.ENGLISH) "Note (Optional)"
                                else "মন্তব্য / নোট (ঐচ্ছিক)"
                            )
                        },
                        placeholder = {
                            Text(if (language == Language.BENGALI) "যেমন: ৫ কেজি / নতুন বস্তা" else "e.g. 5kg bag")
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rice_deposit_note_input")
                    )

                    if (inputError != null) {
                        Text(text = inputError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    val parsed = (potsInput.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    val projectedTotal = member.potDeposits + parsed
                    val projectedRemaining = projectedTotal - memSummary.totalPotsConsumed

                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = if (language == Language.BENGALI)
                                    "যোগ করার পর মোট জমা: ${String.format(Locale.US, "%.1f", projectedTotal)} পট"
                                else
                                    "Projected Total Deposited: ${String.format(Locale.US, "%.1f", projectedTotal)} pots",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = if (projectedRemaining >= 0) {
                                    if (language == Language.BENGALI) "👉 অবশিষ্ট থাকবে: +${String.format(Locale.US, "%.1f", projectedRemaining)} পট"
                                    else "👉 Remaining: +${String.format(Locale.US, "%.1f", projectedRemaining)} pots"
                                } else {
                                    if (language == Language.BENGALI) "👉 ঘাটতি থাকবে: ${String.format(Locale.US, "%.1f", projectedRemaining)} পট"
                                    else "👉 Deficit: ${String.format(Locale.US, "%.1f", projectedRemaining)} pots"
                                },
                                fontSize = 12.sp,
                                color = if (projectedRemaining >= 0) PositiveGreen else MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = potsInput.toDoubleOrNull()
                        if (parsed == null || parsed <= 0.0) {
                            inputError = if (language == Language.BENGALI) "সঠিক পট সংখ্যা (> ০) লিখুন" else "Enter valid pot count (> 0)"
                        } else {
                            pendingConfirmation = PendingRiceDeposit(member, parsed, noteInput.trim())
                            memberToAddRice = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0284C7),
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                    modifier = Modifier.testTag("rice_deposit_continue_btn")
                ) {
                    Text(
                        text = if (language == Language.ENGLISH) "Continue" else "এগিয়ে যান",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { memberToAddRice = null }) {
                    Text(if (language == Language.ENGLISH) "Cancel" else "বাতিল")
                }
            }
        )
    }

    // Confirmation Alert before saving rice deposit + immutable history
    if (pendingConfirmation != null) {
        val pending = pendingConfirmation!!
        val newTotal = pending.member.potDeposits + pending.potsToAdd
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
                    text = if (language == Language.BENGALI) "চাউল জমা নিশ্চিতকরণ" else "Confirm Rice Deposit",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (language == Language.BENGALI)
                        "'${pending.member.name}'-এর চাউল জমায় +${String.format(Locale.US, "%.1f", pending.potsToAdd)} পট যোগ করে মোট ${String.format(Locale.US, "%.1f", newTotal)} পট করতে চান? এটি স্থায়ী হিস্ট্রিতে সেভ হবে এবং ডিলিট করা যাবে না।"
                    else
                        "Add +${String.format(Locale.US, "%.1f", pending.potsToAdd)} pots for '${pending.member.name}' (New total: ${String.format(Locale.US, "%.1f", newTotal)} pots)? This creates a permanent undeletable history entry.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddRiceDeposit(pending.member, pending.potsToAdd, pending.note)
                        pendingConfirmation = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF059669),
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color(0xFF34D399)),
                    modifier = Modifier.testTag("rice_deposit_confirm_save_btn")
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
}

@Composable
private fun PotMetric(
    label: String,
    value: String,
    textColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.8f)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = textColor
        )
    }
}
