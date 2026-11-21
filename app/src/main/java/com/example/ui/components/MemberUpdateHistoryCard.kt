package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AuditLog
import com.example.data.model.Member
import com.example.ui.Language
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.EmeraldPrimary
import com.example.util.AuditCategoryFilter
import com.example.util.AuditLogHelper
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Reusable, scrollable Update History card visible to Members & Admin.
 * Shows affected member name, what was changed, and exact date/time ("কবে ও কখন")
 * inside a bounded container with a visible vertical scrollbar.
 */
@Composable
fun MemberUpdateHistoryCard(
    auditLogs: List<AuditLog>,
    members: List<Member>,
    language: Language,
    initialCategory: AuditCategoryFilter = AuditCategoryFilter.ALL,
    initialExpanded: Boolean = false,
    titleBn: String = "সদস্যদের ডাটা আপডেট হিস্ট্রি (নাম ও সময়সহ)",
    titleEn: String = "Member Update History (With Name & Time)",
    showCategoryChips: Boolean = true,
    testTagPrefix: String = "member_update_history",
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val isBengali = language == Language.BENGALI
    var isExpanded by remember { mutableStateOf(initialExpanded) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedMemberName by remember { mutableStateOf<String?>(null) }
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }

    val publicLogs = remember(auditLogs) {
        AuditLogHelper.filterMemberVisibleLogs(auditLogs)
    }

    val effectiveQuery = remember(searchQuery, selectedMemberName) {
        selectedMemberName ?: searchQuery
    }

    val filteredLogs = remember(publicLogs, selectedCategory, effectiveQuery) {
        AuditLogHelper.filterLogs(publicLogs, selectedCategory, effectiveQuery)
    }

    val dateTimeFormatter = remember {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, EmeraldPrimary.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_card")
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
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(EmeraldPrimary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = null,
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isBengali) titleBn else titleEn,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isBengali)
                                "মোট ${filteredLogs.size}টি রেকর্ড • কার ডাটা কবে ও কখন আপডেট হয়েছে"
                            else
                                "${filteredLogs.size} records • Who was updated & when",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = { isExpanded = !isExpanded },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isExpanded) Color(0xFF475569) else EmeraldPrimary,
                        contentColor = Color.White
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isExpanded) Color(0xFF94A3B8) else Color(0xFF34D399)
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("${testTagPrefix}_toggle_btn")
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isExpanded) {
                            if (isBengali) "লুকান" else "Hide"
                        } else {
                            if (isBengali) "দেখুন (${filteredLogs.size})" else "View (${filteredLogs.size})"
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDark) Color(0xFF064E3B).copy(alpha = 0.35f) else Color(0xFFF0FDF4),
                        border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isBengali)
                                    "🔒 স্থায়ী হিস্ট্রি: অ্যাডমিন যেকোনো সদস্যের ডাটা আপডেট করলে সদস্যের নাম, তারিখ ও সময়সহ এখানে সেভ থাকে। এটি কেউ মুছতে পারেন না।"
                                else
                                    "🔒 Immutable Log: Every update is saved permanently with member name, date & time.",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isDark) Color(0xFFA7F3D0) else Color(0xFF065F46)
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
                                selected = selectedMemberName == null,
                                onClick = { selectedMemberName = null },
                                label = {
                                    Text(
                                        text = if (isBengali) "সকল সদস্য" else "All Members",
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selectedMemberName == null) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF2563EB),
                                    selectedLabelColor = Color.White
                                )
                            )
                            members.forEach { member ->
                                val isSelected = selectedMemberName == member.name
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedMemberName = if (isSelected) null else member.name
                                        if (!isSelected) searchQuery = ""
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

                    // Search by member name / keyword
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                            selectedMemberName = null
                        },
                        placeholder = {
                            Text(
                                text = if (isBengali) "সদস্যের নাম বা বিবরণ দিয়ে খুঁজুন..." else "Search by member name or details...",
                                fontSize = 12.5.sp
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (searchQuery.isNotBlank() || selectedMemberName != null) {
                                IconButton(onClick = {
                                    searchQuery = ""
                                    selectedMemberName = null
                                }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${testTagPrefix}_search_input")
                    )

                    if (showCategoryChips) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AuditCategoryFilter.entries.forEach { category ->
                                val isSelected = selectedCategory == category
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedCategory = category },
                                    label = {
                                        Text(
                                            text = if (isBengali) category.bnLabel else category.enLabel,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldPrimary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }
                    }

                    if (filteredLogs.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isBengali) "কোনো আপডেট হিস্ট্রি পাওয়া যায়নি।" else "No update history found.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val scrollState = rememberScrollState()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 310.dp)
                                .drawVerticalScrollbar(scrollState)
                                .verticalScroll(scrollState)
                                .padding(end = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filteredLogs.forEachIndexed { index, log ->
                                val timestampText = log.timestamp?.toDate()?.let {
                                    dateTimeFormatter.format(it)
                                } ?: if (isBengali) "এইমাত্র" else "Just now"

                                val badgeColor = when {
                                    log.action.contains("RESET", ignoreCase = true) || log.action.contains("DELETE", ignoreCase = true) -> Color(0xFFDC2626)
                                    log.action.contains("CASH", ignoreCase = true) || log.action.contains("RICE", ignoreCase = true) -> Color(0xFF059669)
                                    log.action.contains("MEAL", ignoreCase = true) -> Color(0xFF2563EB)
                                    log.action.contains("EXPENSE", ignoreCase = true) -> Color(0xFFD97706)
                                    log.action.contains("UTILITY", ignoreCase = true) || log.action.contains("EGG", ignoreCase = true) -> Color(0xFF7C3AED)
                                    else -> AmberSecondary
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(badgeColor.copy(alpha = 0.16f))
                                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = AuditLogHelper.actionDisplayLabel(log.action, isBengali),
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = badgeColor
                                                )
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.Schedule,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text(
                                                    text = timestampText,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(6.dp))

                                        Text(
                                            text = log.details,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )

                                        Spacer(modifier = Modifier.height(4.dp))

                                        Text(
                                            text = "${if (isBengali) "আপডেট করেছেন:" else "Updated by:"} ${log.performedBy}",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (index < filteredLogs.lastIndex) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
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
