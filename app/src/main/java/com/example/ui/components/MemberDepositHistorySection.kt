package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.HorizontalDivider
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
import com.example.data.model.DEPOSIT_TYPE_CASH
import com.example.data.model.DepositHistoryRecord
import com.example.ui.Language
import com.example.util.AntiCorruptionPolicy
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun MemberDepositHistorySection(
    memberId: String,
    depositType: String,
    records: List<DepositHistoryRecord>,
    lastResetAt: Timestamp?,
    language: Language,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val isCash = depositType == DEPOSIT_TYPE_CASH
    val resetMs = lastResetAt?.toDate()?.time ?: 0L

    val memberRecords = remember(records, memberId, depositType, resetMs) {
        records.filter { record ->
            record.memberId == memberId &&
                record.depositType == depositType &&
                (resetMs == 0L || (record.createdAt?.toDate()?.time ?: Long.MAX_VALUE) >= resetMs)
        }.sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
    }

    var expanded by remember(memberId, depositType) { mutableStateOf(false) }
    val visibleRecords = if (expanded) memberRecords else memberRecords.take(2)
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("deposit_history_${depositType.lowercase()}_$memberId")
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = if (isCash) Color(0xFF059669) else Color(0xFF0284C7),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (language == Language.BENGALI) {
                                if (isCash) "টাকা জমার ইতিহাস (${memberRecords.size} বার)"
                                else "চাউল জমার ইতিহাস (${memberRecords.size} বার)"
                            } else {
                                if (isCash) "Cash Deposit History (${memberRecords.size})"
                                else "Rice Deposit History (${memberRecords.size})"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF059669).copy(alpha = 0.14f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857),
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = if (language == Language.BENGALI) "অপরিবর্তনীয়" else "Immutable",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                        )
                    }
                }

                if (memberRecords.isEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (language == Language.BENGALI)
                            "এই সাইকেলে এখনও কোনো জমার ইতিহাস নেই।"
                        else
                            "No deposit history recorded in this cycle yet.",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Spacer(modifier = Modifier.height(8.dp))
                    val recordsScrollState = rememberScrollState()
                    val listContainerModifier = if (expanded && memberRecords.size > 2) {
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .drawVerticalScrollbar(recordsScrollState)
                            .verticalScroll(recordsScrollState)
                            .padding(end = 10.dp)
                    } else {
                        Modifier.fillMaxWidth()
                    }
                    Column(modifier = listContainerModifier) {
                        visibleRecords.forEachIndexed { index, rec ->
                            val isLocked = AntiCorruptionPolicy.isDepositRecordLocked(rec)
                            val timeText = rec.createdAt?.toDate()?.let { dateFormat.format(it) } ?: rec.date
                            val remainingMs = AntiCorruptionPolicy.getRemainingTimeMs(rec.createdAt)
                            val remHours = remainingMs / (1000 * 60 * 60)
                            val remMins = (remainingMs / (1000 * 60)) % 60

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(
                                                    if (isCash) Color(0xFF059669).copy(alpha = 0.16f)
                                                    else Color(0xFF0284C7).copy(alpha = 0.16f)
                                                )
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = if (isCash) {
                                                    "+৳${String.format(Locale.US, "%.0f", rec.amount)}"
                                                } else {
                                                    "+${String.format(Locale.US, "%.1f", rec.amount)} ${if (language == Language.BENGALI) "পট" else "pots"}"
                                                },
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 11.5.sp,
                                                color = if (isCash) {
                                                    if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                                                } else {
                                                    if (isDark) Color(0xFF7DD3FC) else Color(0xFF0369A1)
                                                }
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isCash) {
                                                if (language == Language.BENGALI) "মোট: ৳${String.format(Locale.US, "%.0f", rec.newTotal)}"
                                                else "Total: ৳${String.format(Locale.US, "%.0f", rec.newTotal)}"
                                            } else {
                                                if (language == Language.BENGALI) "মোট: ${String.format(Locale.US, "%.1f", rec.newTotal)} পট"
                                                else "Total: ${String.format(Locale.US, "%.1f", rec.newTotal)} pots"
                                            },
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    // 24-hour lock pill
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                if (isLocked) Color(0xFFDC2626).copy(alpha = 0.14f)
                                                else Color(0xFFD97706).copy(alpha = 0.14f)
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.Schedule,
                                                contentDescription = null,
                                                tint = if (isLocked) Color(0xFFDC2626) else Color(0xFFD97706),
                                                modifier = Modifier.size(10.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = if (isLocked) {
                                                    if (language == Language.BENGALI) "২৪ঘ লক" else "24h Locked"
                                                } else {
                                                    if (language == Language.BENGALI) "${remHours}ঘ ${remMins}মি" else "${remHours}h ${remMins}m"
                                                },
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isLocked) {
                                                    if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                                                } else {
                                                    if (isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                                                }
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "$timeText • ${if (language == Language.BENGALI) "যোগ করেছেন:" else "By:"} ${rec.performedBy}",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (rec.note.isNotBlank()) {
                                    Text(
                                        text = "${if (language == Language.BENGALI) "নোট:" else "Note:"} ${rec.note}",
                                        fontSize = 10.5.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                                    )
                                }
                            }

                            if (index < visibleRecords.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 3.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }

                    if (memberRecords.size > 2) {
                        TextButton(
                            onClick = { expanded = !expanded },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier
                                .align(Alignment.End)
                                .height(32.dp)
                                .testTag("toggle_deposit_history_${depositType.lowercase()}_$memberId")
                        ) {
                            Icon(
                                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (expanded) {
                                    if (language == Language.BENGALI) "কম দেখুন" else "Show Less"
                                } else {
                                    if (language == Language.BENGALI) "আরও ${memberRecords.size - 2}টি ইতিহাস দেখুন" else "Show ${memberRecords.size - 2} more"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
