package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import com.example.data.model.Member
import com.example.data.model.MessSummary
import com.example.data.model.Utility
import com.example.ui.Language
import com.example.ui.components.BulkWhatsAppDispatchDialog
import com.example.ui.theme.EmeraldPrimary
import com.example.util.PdfReportGenerator
import com.example.util.WhatsAppShareHelper
import java.util.Locale

private val WhatsAppBrandGreen = Color(0xFF25D366)

@Composable
fun ReportsScreen(
    messName: String,
    currentMonth: String,
    summary: MessSummary,
    utilities: List<Utility>,
    isAdmin: Boolean = false,
    language: Language,
    onUpdateMember: ((Member) -> Unit)? = null
) {
    val context = LocalContext.current
    var isGeneratingPdf by remember { mutableStateOf(false) }
    var showBulkDispatchDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("reports_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // PDF & Monthly Audit Card (Visible to Everyone)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (language == Language.ENGLISH) "Monthly Mess Audit & Reports" else "মাসিক মেস অডিট ও রিপোর্ট",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (language == Language.ENGLISH)
                                    "Billing Month: $currentMonth • Meal Rate: ৳${String.format(Locale.US, "%.2f", summary.mealRate)}"
                                else
                                    "চলতি মাস: $currentMonth • বর্তমান মিল রেট: ৳${String.format(Locale.US, "%.2f", summary.mealRate)} / মিল",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(EmeraldPrimary.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // ACTION: Generate & Share PDF Report (Admin Only)
                    if (isAdmin) {
                        OutlinedButton(
                            onClick = {
                                isGeneratingPdf = true
                                try {
                                    val pdfFile = PdfReportGenerator.generateMonthlyReport(
                                        context = context,
                                        messName = messName,
                                        month = currentMonth,
                                        summary = summary,
                                        utilities = utilities
                                    )
                                    WhatsAppShareHelper.sharePdfFile(context, pdfFile, "$messName Statement $currentMonth")
                                } catch (e: Exception) {
                                    Toast.makeText(context, "PDF generation failed: ${e.message}", Toast.LENGTH_SHORT).show()
                                } finally {
                                    isGeneratingPdf = false
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            enabled = !isGeneratingPdf
                        ) {
                            if (isGeneratingPdf) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (language == Language.ENGLISH) "Export & Download PDF Audit" else "অডিট স্টেটমেন্টের PDF তৈরি করুন",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // WhatsApp Messaging & Dispatch Hub (ONLY FOR ADMIN - HIDDEN FOR MEMBERS)
        if (isAdmin) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, WhatsAppBrandGreen.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Send,
                                        contentDescription = null,
                                        tint = WhatsAppBrandGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (language == Language.ENGLISH)
                                            "WhatsApp Messaging Hub (Admin Only)"
                                        else
                                            "হোয়াটসঅ্যাপ মেসেজিং হাব (অ্যাডমিন)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // ACTION 1: Share Monthly Report directly to Mess WhatsApp Group
                        Button(
                            onClick = {
                                WhatsAppShareHelper.shareMessMonthlyStatusToGroup(
                                    context = context,
                                    month = currentMonth,
                                    messName = messName,
                                    summary = summary,
                                    utilities = utilities
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WhatsAppBrandGreen,
                                contentColor = Color.White
                            )
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (language == Language.ENGLISH)
                                        "Share Monthly Report to Mess WhatsApp Group"
                                    else
                                        "📢 হোয়াটসঅ্যাপ গ্রুপে পুরো মেসের মাসিক রিপোর্ট পাঠান",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // ACTION 2: 1-Click Send All Member Statements to Personal WhatsApp Inboxes
                        Button(
                            onClick = { showBulkDispatchDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF059669),
                                contentColor = Color.White
                            ),
                            border = BorderStroke(1.dp, Color(0xFF34D399))
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (language == Language.ENGLISH)
                                        "⚡ 1-Click Send All to Personal WhatsApp Inboxes"
                                    else
                                        "📱 ১ ক্লিকে সবার পার্সোনাল হোয়াটসঅ্যাপে হিসাব পাঠান",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBulkDispatchDialog) {
        BulkWhatsAppDispatchDialog(
            summary = summary,
            currentMonth = currentMonth,
            messName = messName,
            language = language,
            onDismiss = { showBulkDispatchDialog = false }
        )
    }
}
