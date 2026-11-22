package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DailyMeal
import com.example.data.model.Expense
import com.example.data.model.Member
import com.example.data.model.Utility
import com.example.ui.Language
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.PositiveGreen
import com.example.util.MessCalculator
import com.example.util.PdfReportGenerator
import com.example.util.WhatsAppShareHelper
import java.io.File
import java.util.Locale

@Composable
fun MemberPdfStatementDialog(
    initialMember: Member?,
    members: List<Member>,
    dailyMeals: List<DailyMeal>,
    expenses: List<Expense>,
    utilities: List<Utility>,
    messName: String,
    calculationMode: String,
    fullMealRate: Double,
    partialMealRate: Double,
    currentUserDisplayName: String?,
    language: Language,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    val defaultSelected = remember(initialMember, members, currentUserDisplayName) {
        initialMember
            ?: currentUserDisplayName?.trim()?.takeIf { it.isNotBlank() }?.let { display ->
                members.firstOrNull {
                    it.name.equals(display, ignoreCase = true) ||
                        it.name.contains(display, ignoreCase = true) ||
                        display.contains(it.name, ignoreCase = true)
                }
            }
            ?: members.firstOrNull()
    }

    var selectedMember by remember { mutableStateOf(defaultSelected) }
    var isGenerating by remember { mutableStateOf(false) }
    var generatedResult by remember { mutableStateOf<PdfReportGenerator.SavedPdfResult?>(null) }
    var pendingSafCacheFile by remember { mutableStateOf<File?>(null) }

    val safSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { targetUri ->
        val srcFile = pendingSafCacheFile
        if (targetUri != null && srcFile != null) {
            try {
                context.contentResolver.openOutputStream(targetUri)?.use { out ->
                    srcFile.inputStream().use { input -> input.copyTo(out) }
                }
                generatedResult = generatedResult?.copy(uri = targetUri, savedToDownloads = true)
                Toast.makeText(
                    context,
                    if (language == Language.BENGALI) "PDF সফলভাবে সেভ হয়েছে!" else "PDF saved successfully!",
                    Toast.LENGTH_SHORT
                ).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Save failed: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
        pendingSafCacheFile = null
    }

    val statement = remember(
        selectedMember,
        members,
        dailyMeals,
        expenses,
        utilities,
        calculationMode,
        fullMealRate,
        partialMealRate
    ) {
        selectedMember?.let { mem ->
            MessCalculator.buildMemberFullStatement(
                member = mem,
                allMembers = members,
                dailyMeals = dailyMeals,
                expenses = expenses,
                utilities = utilities,
                calculationMode = calculationMode,
                fullMealRate = fullMealRate,
                partialMealRate = partialMealRate
            )
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isGenerating) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Default.PictureAsPdf,
                contentDescription = null,
                tint = EmeraldPrimary,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = if (language == Language.BENGALI)
                    "সম্পূর্ণ মেস হিসাবের PDF"
                else
                    "Full Account Statement PDF",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (members.isEmpty()) {
                    Text(
                        text = if (language == Language.BENGALI)
                            "এখনও কোনো সদস্য যুক্ত করা হয়নি।"
                        else
                            "No members found yet.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    if (members.size > 1 && initialMember == null) {
                        Text(
                            text = if (language == Language.BENGALI)
                                "আপনার নাম নির্বাচন করুন:"
                            else
                                "Select your name:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 160.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(members) { mem ->
                                val isSelected = selectedMember?.id == mem.id
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) EmeraldPrimary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = if (isSelected) BorderStroke(1.2.dp, EmeraldPrimary) else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedMember = mem
                                            generatedResult = null
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Person,
                                                contentDescription = null,
                                                tint = if (isSelected) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = mem.name,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) EmeraldPrimary else MaterialTheme.colorScheme.onSurface,
                                                fontSize = 13.5.sp
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = EmeraldPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    statement?.let { st ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = st.member.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (st.totalActiveDays > 0) {
                                        if (language == Language.BENGALI)
                                            "সময়কাল: ${st.startDate} → ${st.endDate} (${st.totalActiveDays} দিন)"
                                        else
                                            "Period: ${st.startDate} → ${st.endDate} (${st.totalActiveDays} days)"
                                    } else {
                                        if (language == Language.BENGALI) "এখনও কোনো মিল তোলা হয়নি" else "No meals recorded yet"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                SummaryLine(
                                    label = if (language == Language.BENGALI) "মোট মিল / চাউল:" else "Meals / Pots:",
                                    value = "${String.format(Locale.US, "%.1f", st.totalMeals)} • ${String.format(Locale.US, "%.1f", st.member.potDeposits)} পট"
                                )
                                SummaryLine(
                                    label = if (language == Language.BENGALI) "জমা টাকা:" else "Cash Deposited:",
                                    value = "৳${String.format(Locale.US, "%.0f", st.cashDeposited)}"
                                )
                                SummaryLine(
                                    label = if (language == Language.BENGALI) "মোট খরচ (মিল + বিল):" else "Total Cost:",
                                    value = "৳${String.format(Locale.US, "%.0f", st.totalCost)}"
                                )
                                SummaryLine(
                                    label = if (st.netBalance >= 0) {
                                        if (language == Language.BENGALI) "টাকা ফেরত পাবেন:" else "Cash Refund:"
                                    } else {
                                        if (language == Language.BENGALI) "টাকা ম্যানেজারকে দিবেন:" else "Pay Manager:"
                                    },
                                    value = if (st.netBalance >= 0)
                                        "+৳${String.format(Locale.US, "%.0f", st.netBalance)}"
                                    else
                                        "-৳${String.format(Locale.US, "%.0f", -st.netBalance)}",
                                    valueColor = if (st.netBalance >= 0) PositiveGreen else MaterialTheme.colorScheme.error
                                )
                                SummaryLine(
                                    label = when {
                                        st.remainingPots > 0.009 -> if (language == Language.BENGALI) "চাউল ফেরত পাবেন:" else "Rice Refund:"
                                        st.remainingPots < -0.009 -> if (language == Language.BENGALI) "চাউল ম্যানেজারকে দিবেন:" else "Rice Due:"
                                        else -> if (language == Language.BENGALI) "চাউল স্থিতি:" else "Rice Status:"
                                    },
                                    value = when {
                                        st.remainingPots > 0.009 -> "+${String.format(Locale.US, "%.1f", st.remainingPots)} পট"
                                        st.remainingPots < -0.009 -> "-${String.format(Locale.US, "%.1f", -st.remainingPots)} পট"
                                        else -> "০.০ পট (সমান)"
                                    },
                                    valueColor = when {
                                        st.remainingPots > 0.009 -> Color(0xFF0284C7)
                                        st.remainingPots < -0.009 -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }

                    generatedResult?.let { saved ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = PositiveGreen.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, PositiveGreen.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (saved.savedToDownloads) {
                                        if (language == Language.BENGALI)
                                            "✓ ডাউনলোড ফোল্ডারে সেভ হয়েছে: ${saved.fileName}"
                                        else
                                            "✓ Saved to Downloads/MessMate/${saved.fileName}"
                                    } else {
                                        if (language == Language.BENGALI)
                                            "✓ PDF তৈরি হয়েছে: ${saved.fileName}"
                                        else
                                            "✓ PDF Ready: ${saved.fileName}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = PositiveGreen
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { PdfReportGenerator.openPdfUri(context, saved.uri) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                    ) {
                                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (language == Language.BENGALI) "খুলুন" else "Open", fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            WhatsAppShareHelper.sharePdfFile(
                                                context,
                                                saved.cacheFile,
                                                "${selectedMember?.name ?: "Member"} Mess Statement"
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (language == Language.BENGALI) "শেয়ার" else "Share", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (statement != null) {
                Button(
                    onClick = {
                        isGenerating = true
                        try {
                            val file = PdfReportGenerator.generateMemberFullStatementPdf(
                                context = context,
                                messName = messName,
                                statement = statement
                            )
                            val saved = PdfReportGenerator.savePdfToDownloads(context, file)
                            generatedResult = saved
                            if (saved.savedToDownloads) {
                                Toast.makeText(
                                    context,
                                    if (language == Language.BENGALI)
                                        "Downloads/MessMate ফোল্ডারে PDF ডাউনলোড হয়েছে"
                                    else
                                        "PDF downloaded to Downloads/MessMate",
                                    Toast.LENGTH_LONG
                                ).show()
                            } else {
                                pendingSafCacheFile = file
                                safSaveLauncher.launch(file.name)
                            }
                        } catch (e: Exception) {
                            Toast.makeText(context, "PDF error: ${e.message}", Toast.LENGTH_SHORT).show()
                        } finally {
                            isGenerating = false
                        }
                    },
                    enabled = !isGenerating,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF059669),
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color(0xFF34D399)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("confirm_download_member_pdf_btn")
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (language == Language.BENGALI) "PDF ডাউনলোড" else "Download PDF",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isGenerating) {
                Text(if (language == Language.BENGALI) "বন্ধ করুন" else "Close")
            }
        }
    )
}

@Composable
private fun SummaryLine(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}
