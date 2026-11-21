package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.data.model.LOAN_STATUS_PAID
import com.example.data.model.LOAN_STATUS_PARTIAL
import com.example.data.model.LOAN_STATUS_PENDING
import com.example.data.model.LoanRecord
import com.example.data.model.Member
import com.example.ui.Language
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PositiveGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val LoanAccentPurple = Color(0xFF6D28D9)
private val DueRed = Color(0xFFDC2626)

fun formatCurrencyRate(amount: Double): String {
    return if (amount % 1.0 == 0.0) amount.toInt().toString() else String.format(Locale.US, "%.1f", amount)
}

@Composable
fun AdminManualMealRateCard(
    currentFullRate: Double,
    currentPartialRate: Double,
    language: Language,
    onSaveRates: (fullRate: Double, partialRate: Double, onDone: (Boolean, String) -> Unit) -> Unit
) {
    var fullRateText by remember { mutableStateOf(formatCurrencyRate(currentFullRate)) }
    var partialRateText by remember { mutableStateOf(formatCurrencyRate(currentPartialRate)) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(currentFullRate, currentPartialRate) {
        fullRateText = formatCurrencyRate(currentFullRate)
        partialRateText = formatCurrencyRate(currentPartialRate)
    }

    val isUnset = currentFullRate == 0.0 && currentPartialRate == 0.0

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, EmeraldPrimary.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_manual_meal_rate_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(EmeraldPrimary.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (language == Language.ENGLISH)
                                "Manual Meal Rate Setup"
                            else
                                "ম্যানুয়াল মিল রেট সেটআপ",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isUnset) {
                                if (language == Language.ENGLISH)
                                    "Default: ৳0 (Not set yet)"
                                else
                                    "ডিফল্ট: ৳০ (এখনও সেট করা হয়নি)"
                            } else {
                                if (language == Language.ENGLISH)
                                    "Active: Full ৳${formatCurrencyRate(currentFullRate)} • Half ৳${formatCurrencyRate(currentPartialRate)}"
                                else
                                    "সক্রিয় রেট: ফুল ৳${formatCurrencyRate(currentFullRate)} • হাফ ৳${formatCurrencyRate(currentPartialRate)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isUnset) AmberSecondary else EmeraldPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = if (language == Language.ENGLISH)
                    "Full: B+L+D or L+D • Half: other combinations • Breakfast only: ৳0"
                else
                    "ফুল: সকাল+দুপুর+রাত / দুপুর+রাত • হাফ: বাকি কম্বিনেশন • শুধু সকাল: ৳০",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.5.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = fullRateText,
                    onValueChange = {
                        fullRateText = it
                        errorMsg = null
                    },
                    label = {
                        Text(if (language == Language.ENGLISH) "Full Meal Rate (৳)" else "ফুল মিল রেট (৳)")
                    },
                    placeholder = { Text("40") },
                    leadingIcon = { Icon(Icons.Default.Restaurant, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("full_meal_rate_input")
                )

                OutlinedTextField(
                    value = partialRateText,
                    onValueChange = {
                        partialRateText = it
                        errorMsg = null
                    },
                    label = {
                        Text(if (language == Language.ENGLISH) "Half Meal Rate (৳)" else "হাফ মিল রেট (৳)")
                    },
                    placeholder = { Text("25") },
                    leadingIcon = { Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("partial_meal_rate_input")
                )
            }

            if (errorMsg != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = errorMsg ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        isSaving = true
                        errorMsg = null
                        fullRateText = "0"
                        partialRateText = "0"
                        onSaveRates(0.0, 0.0) { ok, msg ->
                            isSaving = false
                            if (!ok) errorMsg = msg
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("reset_meal_rates_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (language == Language.ENGLISH) "Reset 0" else "০ সেট",
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Button(
                    onClick = {
                        val fullVal = fullRateText.trim().ifBlank { "0" }.toDoubleOrNull()
                        val halfVal = partialRateText.trim().ifBlank { "0" }.toDoubleOrNull()
                        if (fullVal == null || halfVal == null || fullVal < 0.0 || halfVal < 0.0) {
                            errorMsg = if (language == Language.ENGLISH)
                                "Please enter valid non-negative numbers"
                            else
                                "অনুগ্রহ করে ০ বা তার বেশি সঠিক সংখ্যা লিখুন"
                            return@Button
                        }
                        isSaving = true
                        errorMsg = null
                        onSaveRates(fullVal, halfVal) { ok, msg ->
                            isSaving = false
                            if (!ok) errorMsg = msg
                        }
                    },
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF059669),
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color(0xFF34D399)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_meal_rates_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (language == Language.ENGLISH)
                                "Save & Auto-Calculate"
                            else
                                "রেট সেভ ও হিসাব আপডেট করুন",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdminPrivateLoansCard(
    loans: List<LoanRecord>,
    members: List<Member>,
    language: Language,
    onSaveLoan: (LoanRecord, onDone: (Boolean, String) -> Unit) -> Unit,
    onRecordRepayment: (LoanRecord, Double, onDone: (Boolean, String) -> Unit) -> Unit,
    onDeleteLoan: (String, onDone: (Boolean, String) -> Unit) -> Unit
) {
    var filterMode by remember { mutableStateOf("ALL") } // ALL, DUE, PAID
    var showAddOrEditDialog by remember { mutableStateOf<LoanRecord?>(null) }
    var showCreateLoanDialog by remember { mutableStateOf(false) }
    var loanToRepay by remember { mutableStateOf<LoanRecord?>(null) }
    var loanToDelete by remember { mutableStateOf<LoanRecord?>(null) }

    val totalLent = remember(loans) { loans.sumOf { it.amount } }
    val totalRepaid = remember(loans) { loans.sumOf { it.paidAmount } }
    val totalOutstanding = remember(loans) { loans.sumOf { it.remainingAmount } }

    val filteredLoans = remember(loans, filterMode) {
        when (filterMode) {
            "DUE" -> loans.filter { it.status != LOAN_STATUS_PAID && it.remainingAmount > 0.0 }
            "PAID" -> loans.filter { it.status == LOAN_STATUS_PAID || it.remainingAmount <= 0.0 }
            else -> loans
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, LoanAccentPurple.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_private_loans_card")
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
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(LoanAccentPurple.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalance,
                            contentDescription = null,
                            tint = LoanAccentPurple,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (language == Language.ENGLISH)
                                "Private Money Lending (Loans)"
                            else
                                "টাকা ধার দেওয়ার হিসাব (লোন)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = LoanAccentPurple,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (language == Language.ENGLISH)
                                    "Admin Only • Hidden from all members"
                                else
                                    "শুধুমাত্র অ্যাডমিন দেখতে পারবেন • সদস্যদের জন্য গোপন",
                                style = MaterialTheme.typography.labelSmall,
                                color = LoanAccentPurple,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Summary Pill Grid (Total Lent / Repaid / Remaining)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LoanMetricMiniBox(
                    label = if (language == Language.ENGLISH) "Total Lent" else "মোট ধার",
                    value = "৳${formatCurrencyRate(totalLent)}",
                    color = LoanAccentPurple,
                    modifier = Modifier.weight(1f)
                )
                LoanMetricMiniBox(
                    label = if (language == Language.ENGLISH) "Repaid" else "ফেরত",
                    value = "৳${formatCurrencyRate(totalRepaid)}",
                    color = PositiveGreen,
                    modifier = Modifier.weight(1f)
                )
                LoanMetricMiniBox(
                    label = if (language == Language.ENGLISH) "Due" else "বাকি পাওনা",
                    value = "৳${formatCurrencyRate(totalOutstanding)}",
                    color = DueRed,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = { showCreateLoanDialog = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF7C3AED),
                    contentColor = Color.White
                ),
                border = BorderStroke(1.dp, Color(0xFFA78BFA)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("add_loan_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (language == Language.ENGLISH)
                        "Give Loan (Record Money Lent)"
                    else
                        "+ টাকা ধার দিন (নতুন হিসাব লিখুন)",
                    fontWeight = FontWeight.Bold
                )
            }

            if (loans.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filterMode == "ALL",
                        onClick = { filterMode = "ALL" },
                        label = {
                            Text(if (language == Language.ENGLISH) "All (${loans.size})" else "সব (${loans.size})")
                        }
                    )
                    FilterChip(
                        selected = filterMode == "DUE",
                        onClick = { filterMode = "DUE" },
                        label = {
                            val dueCount = loans.count { it.status != LOAN_STATUS_PAID && it.remainingAmount > 0.0 }
                            Text(if (language == Language.ENGLISH) "Due ($dueCount)" else "বাকি ($dueCount)")
                        }
                    )
                    FilterChip(
                        selected = filterMode == "PAID",
                        onClick = { filterMode = "PAID" },
                        label = {
                            val paidCount = loans.count { it.status == LOAN_STATUS_PAID || it.remainingAmount <= 0.0 }
                            Text(if (language == Language.ENGLISH) "Paid ($paidCount)" else "পরিশোধ ($paidCount)")
                        }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                val loansScrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .drawVerticalScrollbar(loansScrollState)
                        .verticalScroll(loansScrollState)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    filteredLoans.forEach { loan ->
                        LoanItemCard(
                            loan = loan,
                            language = language,
                            onCollect = { loanToRepay = loan },
                            onEdit = { showAddOrEditDialog = loan },
                            onDelete = { loanToDelete = loan }
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (language == Language.ENGLISH)
                        "No private loans recorded yet."
                    else
                        "এখনও কোনো টাকা ধারের হিসাব যুক্ত করা হয়নি।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showCreateLoanDialog) {
        LoanEditorDialog(
            initialLoan = null,
            members = members,
            language = language,
            onDismiss = { showCreateLoanDialog = false },
            onSave = { record, onDone ->
                onSaveLoan(record) { ok, msg ->
                    onDone(ok, msg)
                    if (ok) showCreateLoanDialog = false
                }
            }
        )
    }

    showAddOrEditDialog?.let { editing ->
        LoanEditorDialog(
            initialLoan = editing,
            members = members,
            language = language,
            onDismiss = { showAddOrEditDialog = null },
            onSave = { record, onDone ->
                onSaveLoan(record) { ok, msg ->
                    onDone(ok, msg)
                    if (ok) showAddOrEditDialog = null
                }
            }
        )
    }

    loanToRepay?.let { repaying ->
        LoanRepaymentDialog(
            loan = repaying,
            language = language,
            onDismiss = { loanToRepay = null },
            onConfirm = { amount, onDone ->
                onRecordRepayment(repaying, amount) { ok, msg ->
                    onDone(ok, msg)
                    if (ok) loanToRepay = null
                }
            }
        )
    }

    loanToDelete?.let { deleting ->
        AlertDialog(
            onDismissRequest = { loanToDelete = null },
            title = {
                Text(
                    text = if (language == Language.ENGLISH) "Delete Loan Record?" else "ধারের হিসাব মুছবেন?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (language == Language.ENGLISH)
                        "Delete loan of ৳${formatCurrencyRate(deleting.amount)} for ${deleting.borrowerName}?"
                    else
                        "${deleting.borrowerName}-এর ৳${formatCurrencyRate(deleting.amount)} ধারের হিসাবটি মুছে ফেলতে চান?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = deleting.id
                        loanToDelete = null
                        onDeleteLoan(id) { _, _ -> }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFDC2626),
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color(0xFFFCA5A5))
                ) {
                    Text(
                        text = if (language == Language.ENGLISH) "Delete" else "মুছে ফেলুন",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { loanToDelete = null }) {
                    Text(if (language == Language.ENGLISH) "Cancel" else "বাতিল")
                }
            }
        )
    }
}

@Composable
private fun LoanMetricMiniBox(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.5.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = color
            )
        }
    }
}

@Composable
private fun LoanItemCard(
    loan: LoanRecord,
    language: Language,
    onCollect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isPaid = loan.status == LOAN_STATUS_PAID || loan.remainingAmount <= 0.0
    val statusColor = when {
        isPaid -> PositiveGreen
        loan.status == LOAN_STATUS_PARTIAL || loan.paidAmount > 0.0 -> AmberSecondary
        else -> DueRed
    }
    val statusLabel = when {
        isPaid -> if (language == Language.ENGLISH) "PAID" else "পরিশোধিত"
        loan.status == LOAN_STATUS_PARTIAL || loan.paidAmount > 0.0 ->
            if (language == Language.ENGLISH) "PARTIAL" else "আংশিক পরিশোধ"
        else -> if (language == Language.ENGLISH) "DUE" else "বাকি আছে"
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = loan.borrowerName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = buildString {
                            append(loan.date)
                            if (loan.borrowerPhone.isNotBlank()) {
                                append(" • ")
                                append(loan.borrowerPhone)
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(statusColor.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = statusLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                }
            }

            if (loan.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = loan.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${if (language == Language.ENGLISH) "Lent:" else "ধার:"} ৳${formatCurrencyRate(loan.amount)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${if (language == Language.ENGLISH) "Paid:" else "ফেরত:"} ৳${formatCurrencyRate(loan.paidAmount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = PositiveGreen,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${if (language == Language.ENGLISH) "Due:" else "বাকি:"} ৳${formatCurrencyRate(loan.remainingAmount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isPaid) PositiveGreen else DueRed,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isPaid) {
                    Button(
                        onClick = onCollect,
                        modifier = Modifier.height(42.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF059669),
                            contentColor = Color.White
                        ),
                        border = BorderStroke(1.dp, Color(0xFF34D399))
                    ) {
                        Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (language == Language.ENGLISH) "Collect" else "টাকা জমা নিন",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = if (language == Language.ENGLISH) "Edit loan" else "এডিট করুন",
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = if (language == Language.ENGLISH) "Delete loan" else "মুছে ফেলুন",
                        tint = DueRed,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LoanEditorDialog(
    initialLoan: LoanRecord?,
    members: List<Member>,
    language: Language,
    onDismiss: () -> Unit,
    onSave: (LoanRecord, onDone: (Boolean, String) -> Unit) -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var selectedMemberId by remember { mutableStateOf(initialLoan?.memberId ?: "") }
    var borrowerName by remember { mutableStateOf(initialLoan?.borrowerName ?: "") }
    var borrowerPhone by remember { mutableStateOf(initialLoan?.borrowerPhone ?: "") }
    var amountText by remember {
        mutableStateOf(if (initialLoan != null && initialLoan.amount > 0) formatCurrencyRate(initialLoan.amount) else "")
    }
    var dateText by remember { mutableStateOf(initialLoan?.date?.ifBlank { today } ?: today) }
    var noteText by remember { mutableStateOf(initialLoan?.note ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Text(
                text = if (initialLoan == null) {
                    if (language == Language.ENGLISH) "Give Money Loan (Admin Only)" else "টাকা ধার দিন (শুধু অ্যাডমিন)"
                } else {
                    if (language == Language.ENGLISH) "Edit Loan Record" else "ধারের হিসাব এডিট করুন"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (members.isNotEmpty() && initialLoan == null) {
                    Text(
                        text = if (language == Language.ENGLISH) "Quick pick member (or type below):" else "সদস্য নির্বাচন করুন (অথবা নিচে নাম লিখুন):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        members.forEach { member ->
                            FilterChip(
                                selected = selectedMemberId == member.id,
                                onClick = {
                                    selectedMemberId = member.id
                                    borrowerName = member.name
                                    borrowerPhone = member.phone
                                    errorMsg = null
                                },
                                label = { Text(member.name, fontSize = 12.sp) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = borrowerName,
                    onValueChange = {
                        borrowerName = it
                        if (selectedMemberId.isNotBlank() && members.none { m -> m.id == selectedMemberId && m.name == it }) {
                            selectedMemberId = ""
                        }
                        errorMsg = null
                    },
                    label = { Text(if (language == Language.ENGLISH) "Borrower Name *" else "যিনি ধার নিচ্ছেন তার নাম *") },
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("loan_borrower_name_input")
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorMsg = null
                    },
                    label = { Text(if (language == Language.ENGLISH) "Amount (৳) *" else "টাকার পরিমাণ (৳) *") },
                    leadingIcon = { Icon(Icons.Default.Payments, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("loan_amount_input")
                )

                OutlinedTextField(
                    value = borrowerPhone,
                    onValueChange = { borrowerPhone = it },
                    label = { Text(if (language == Language.ENGLISH) "Phone (Optional)" else "মোবাইল নম্বর (ঐচ্ছিক)") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it; errorMsg = null },
                    label = { Text(if (language == Language.ENGLISH) "Date (YYYY-MM-DD)" else "তারিখ (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text(if (language == Language.ENGLISH) "Note (Optional)" else "নোট / ফেরতের তারিখ (ঐচ্ছিক)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(
                        text = errorMsg ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = borrowerName.trim()
                    val parsedAmount = amountText.trim().toDoubleOrNull()
                    val cleanDate = dateText.trim()
                    if (cleanName.isBlank() || cleanName.length > 80) {
                        errorMsg = if (language == Language.ENGLISH) "Enter a valid borrower name (1-80 chars)" else "১-৮০ অক্ষরের মধ্যে সঠিক নাম লিখুন"
                        return@Button
                    }
                    if (parsedAmount == null || parsedAmount <= 0.0) {
                        errorMsg = if (language == Language.ENGLISH) "Amount must be greater than 0" else "ধারের টাকা ০-এর বেশি হতে হবে"
                        return@Button
                    }
                    if (cleanDate.length !in 8..12) {
                        errorMsg = if (language == Language.ENGLISH) "Date format should be YYYY-MM-DD" else "তারিখ YYYY-MM-DD ফরম্যাটে লিখুন"
                        return@Button
                    }
                    val existingPaid = (initialLoan?.paidAmount ?: 0.0).coerceIn(0.0, parsedAmount)
                    val newStatus = when {
                        existingPaid >= parsedAmount - 0.001 -> LOAN_STATUS_PAID
                        existingPaid > 0.0 -> LOAN_STATUS_PARTIAL
                        else -> LOAN_STATUS_PENDING
                    }
                    val loanRecord = LoanRecord(
                        id = initialLoan?.id ?: "",
                        messId = initialLoan?.messId ?: "",
                        borrowerName = cleanName,
                        memberId = selectedMemberId.trim(),
                        borrowerPhone = borrowerPhone.trim().take(30),
                        amount = parsedAmount,
                        paidAmount = existingPaid,
                        date = cleanDate,
                        note = noteText.trim().take(300),
                        status = newStatus,
                        createdAt = initialLoan?.createdAt
                    )
                    isSubmitting = true
                    onSave(loanRecord) { ok, msg ->
                        isSubmitting = false
                        if (!ok) errorMsg = msg
                    }
                },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF7C3AED),
                    contentColor = Color.White
                ),
                border = BorderStroke(1.dp, Color(0xFFA78BFA)),
                modifier = Modifier.testTag("confirm_save_loan_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(
                        text = if (language == Language.ENGLISH) "Save Loan" else "সংরক্ষণ করুন",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(if (language == Language.ENGLISH) "Cancel" else "বাতিল")
            }
        }
    )
}

@Composable
private fun LoanRepaymentDialog(
    loan: LoanRecord,
    language: Language,
    onDismiss: () -> Unit,
    onConfirm: (Double, onDone: (Boolean, String) -> Unit) -> Unit
) {
    val remaining = loan.remainingAmount
    var repayText by remember { mutableStateOf(formatCurrencyRate(remaining)) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Text(
                text = if (language == Language.ENGLISH)
                    "Record Loan Repayment"
                else
                    "ধার পরিশোধের টাকা জমা নিন",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (language == Language.ENGLISH)
                        "${loan.borrowerName} • Remaining Due: ৳${formatCurrencyRate(remaining)}"
                    else
                        "${loan.borrowerName} • মোট বাকি পাওনা: ৳${formatCurrencyRate(remaining)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )

                OutlinedTextField(
                    value = repayText,
                    onValueChange = { repayText = it; errorMsg = null },
                    label = { Text(if (language == Language.ENGLISH) "Paid Amount Now (৳)" else "এখন জমা দিচ্ছেন (৳)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = { repayText = formatCurrencyRate(remaining); errorMsg = null },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (language == Language.ENGLISH)
                            "Full Payoff (৳${formatCurrencyRate(remaining)})"
                        else
                            "সম্পূর্ণ পরিশোধ (৳${formatCurrencyRate(remaining)})"
                    )
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = repayText.trim().toDoubleOrNull()
                    if (amount == null || amount <= 0.0 || amount > remaining + 0.01) {
                        errorMsg = if (language == Language.ENGLISH)
                            "Enter an amount between 1 and ${formatCurrencyRate(remaining)}"
                        else
                            "১ থেকে ${formatCurrencyRate(remaining)} টাকার মধ্যে সঠিক পরিমাণ লিখুন"
                        return@Button
                    }
                    isSubmitting = true
                    onConfirm(amount) { ok, msg ->
                        isSubmitting = false
                        if (!ok) errorMsg = msg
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
                        text = if (language == Language.ENGLISH) "Confirm Repayment" else "জমা নিশ্চিত করুন",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(if (language == Language.ENGLISH) "Cancel" else "বাতিল")
            }
        }
    )
}
