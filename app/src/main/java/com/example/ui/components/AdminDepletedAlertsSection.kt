package com.example.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Member
import com.example.ui.Language
import com.example.ui.theme.EmeraldPrimary
import com.example.util.DepletedMemberItem
import com.example.util.WhatsAppShareHelper
import java.util.Locale

private val AlertCrimson = Color(0xFFDC2626)
private val AlertRose = Color(0xFFE11D48)
private val AlertAmber = Color(0xFFD97706)
private val WhatsAppGreen = Color(0xFF25D366)
private val SentEmerald = Color(0xFF059669)

private enum class AlertFilter { ALL, CASH, RICE }

@Composable
fun AdminDepletedAlertsSection(
    depletedMembers: List<DepletedMemberItem>,
    messName: String,
    currentMonth: String,
    language: Language,
    onUpdateMember: (Member) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val isBengali = language == Language.BENGALI

    var selectedFilter by remember { mutableStateOf(AlertFilter.ALL) }
    var customNote by remember { mutableStateOf("") }
    val notifiedMap = remember { mutableStateMapOf<String, Boolean>() }
    var memberToEditPhone by remember { mutableStateOf<Member?>(null) }

    val cashOutCount = remember(depletedMembers) { depletedMembers.count { it.isOutOfCash } }
    val riceOutCount = remember(depletedMembers) { depletedMembers.count { it.isOutOfRice } }

    val filteredAlerts = remember(depletedMembers, selectedFilter) {
        when (selectedFilter) {
            AlertFilter.ALL -> depletedMembers
            AlertFilter.CASH -> depletedMembers.filter { it.isOutOfCash }
            AlertFilter.RICE -> depletedMembers.filter { it.isOutOfRice }
        }
    }

    val nextPending = remember(filteredAlerts, notifiedMap.size, notifiedMap.values.count { it }) {
        filteredAlerts.firstOrNull {
            it.summary.member.phone.isNotBlank() && notifiedMap[it.summary.member.id] != true
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_depleted_alerts_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Vibrant Header Summary Banner
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            border = BorderStroke(
                1.4.dp,
                if (depletedMembers.isNotEmpty()) AlertRose.copy(alpha = 0.55f) else EmeraldPrimary.copy(alpha = 0.55f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = if (depletedMembers.isNotEmpty()) {
                                if (isDark) listOf(Color(0xFF4C0519), Color(0xFF7F1D1D))
                                else listOf(Color(0xFFFFF1F2), Color(0xFFFEF3C7))
                            } else {
                                if (isDark) listOf(Color(0xFF064E3B), Color(0xFF065F46))
                                else listOf(Color(0xFFECFDF5), Color(0xFFD1FAE5))
                            }
                        )
                    )
                    .padding(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (depletedMembers.isNotEmpty()) AlertRose
                                        else SentEmerald
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (depletedMembers.isNotEmpty()) Icons.Default.NotificationsActive else Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (isBengali)
                                        "টাকা ও চাউল শেষ — তাগাদা তালিকা"
                                    else
                                        "Low Balance & Rice Alerts",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) Color.White else Color(0xFF0F172A)
                                )
                                Text(
                                    text = if (depletedMembers.isEmpty()) {
                                        if (isBengali) "সব সদস্যের টাকা ও চাউল পর্যাপ্ত আছে"
                                        else "All members have positive balance & rice"
                                    } else {
                                        if (isBengali) "${depletedMembers.size} জন সদস্যের টাকা বা চাউল শেষ"
                                        else "${depletedMembers.size} member(s) need deposit notice"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (depletedMembers.isNotEmpty()) {
                                        if (isDark) Color(0xFFFDA4AF) else AlertCrimson
                                    } else {
                                        if (isDark) Color(0xFFA7F3D0) else SentEmerald
                                    }
                                )
                            }
                        }

                        if (depletedMembers.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AlertRose
                            ) {
                                Text(
                                    text = "${depletedMembers.size}",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    if (depletedMembers.isNotEmpty()) {
                        // Filter Pills
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedFilter == AlertFilter.ALL,
                                onClick = { selectedFilter = AlertFilter.ALL },
                                label = {
                                    Text(
                                        text = if (isBengali) "সব (${depletedMembers.size})" else "All (${depletedMembers.size})",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFF0F172A),
                                    selectedLabelColor = Color.White
                                )
                            )
                            FilterChip(
                                selected = selectedFilter == AlertFilter.CASH,
                                onClick = { selectedFilter = AlertFilter.CASH },
                                label = {
                                    Text(
                                        text = if (isBengali) "💵 টাকা শেষ ($cashOutCount)" else "💵 Cash ($cashOutCount)",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AlertCrimson,
                                    selectedLabelColor = Color.White
                                )
                            )
                            FilterChip(
                                selected = selectedFilter == AlertFilter.RICE,
                                onClick = { selectedFilter = AlertFilter.RICE },
                                label = {
                                    Text(
                                        text = if (isBengali) "🍚 চাউল শেষ ($riceOutCount)" else "🍚 Rice ($riceOutCount)",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AlertAmber,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }
        }

        if (depletedMembers.isEmpty()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = if (isBengali) "কোনো বকেয়া বা শূন্য ব্যালেন্স নেই" else "No Low Balance Alerts",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBengali)
                            "কারো টাকা বা চাউল শেষ হলে অটোমেটিক এখানে চলে আসবে।"
                        else
                            "Members will automatically appear here if their cash or rice runs out.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // 2. Optional Custom Message Input + Quick Next Dispatch
            OutlinedTextField(
                value = customNote,
                onValueChange = { customNote = it },
                label = {
                    Text(
                        text = if (isBengali) "অতিরিক্ত বার্তা (ঐচ্ছিক — নোটিশে যুক্ত হবে)" else "Optional note (appended to notice)",
                        fontSize = 12.sp
                    )
                },
                placeholder = {
                    Text(
                        text = if (isBengali) "যেমন: অনুগ্রহ করে আজকের মধ্যে জমা দিন" else "e.g. Please deposit by tonight",
                        fontSize = 12.sp
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("depleted_custom_note_input")
            )

            if (nextPending != null && filteredAlerts.size > 1) {
                Button(
                    onClick = {
                        val item = nextPending
                        notifiedMap[item.summary.member.id] = true
                        WhatsAppShareHelper.shareDepletedBalanceNoticeToWhatsApp(
                            context = context,
                            summary = item.summary,
                            messName = messName,
                            month = currentMonth,
                            isOutOfCash = item.isOutOfCash,
                            isOutOfRice = item.isOutOfRice,
                            customNote = customNote
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WhatsAppGreen,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("send_next_depleted_whatsapp_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isBengali)
                            "⚡ পরবর্তী (${nextPending.summary.member.name})-কে WhatsApp নোটিশ পাঠান"
                        else
                            "⚡ Send Next Notice (${nextPending.summary.member.name})",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (filteredAlerts.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isBengali) "এই ফিল্টারে কোনো সদস্য নেই।" else "No members match this filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                // 3. Individual Member Alert Cards
                filteredAlerts.forEachIndexed { idx, alertItem ->
                    val memSummary = alertItem.summary
                    val member = memSummary.member
                    val isSent = notifiedMap[member.id] == true
                    val hasPhone = member.phone.isNotBlank()
                    val cardAccent = if (alertItem.isOutOfCash) AlertCrimson else AlertAmber

                    val badgeText = when {
                        alertItem.isOutOfCash && alertItem.isOutOfRice ->
                            if (isBengali) "⚠️ টাকা ও চাউল শেষ" else "⚠️ Cash & Rice Out"
                        alertItem.isOutOfCash ->
                            if (isBengali) "💵 টাকা শেষ" else "💵 Cash Out"
                        else ->
                            if (isBengali) "🍚 চাউল শেষ" else "🍚 Rice Out"
                    }

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSent) {
                                if (isDark) Color(0xFF052E16) else Color(0xFFF0FDF4)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        border = BorderStroke(
                            width = 1.4.dp,
                            color = if (isSent) SentEmerald.copy(alpha = 0.65f) else cardAccent.copy(alpha = 0.55f)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("depleted_member_card_${member.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Top Row: Serial + Member Info + Status Pill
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
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(cardAccent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.sp,
                                            color = cardAccent
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = member.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (member.roomNumber.isNotBlank()) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "(${member.roomNumber})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = if (hasPhone) member.phone else (if (isBengali) "ফোন নম্বর নেই" else "No phone saved"),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontSize = 11.5.sp,
                                                color = if (hasPhone) MaterialTheme.colorScheme.onSurfaceVariant else AlertCrimson
                                            )
                                            IconButton(
                                                onClick = { memberToEditPhone = member },
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = if (isBengali) "ফোন নম্বর লিখুন" else "Edit phone",
                                                    tint = EmeraldPrimary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = cardAccent
                                ) {
                                    Text(
                                        text = badgeText,
                                        color = Color.White,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            // Middle Row: 2 Side-by-Side Cash & Rice Status Boxes
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Cash Balance Box
                                val cashValueLabel = when {
                                    memSummary.netBalance < 0.0 ->
                                        if (isBengali) "-৳${String.format(Locale.US, "%.0f", -memSummary.netBalance)} বকেয়া"
                                        else "-Tk ${String.format(Locale.US, "%.0f", -memSummary.netBalance)} Due"
                                    memSummary.netBalance == 0.0 || member.cashDeposits <= 0.0 ->
                                        if (isBengali) "৳0 (শেষ)" else "Tk 0 (Out)"
                                    else ->
                                        "+৳${String.format(Locale.US, "%.0f", memSummary.netBalance)}"
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (alertItem.isOutOfCash) {
                                        if (isDark) Color(0xFF450A0A) else Color(0xFFFEF2F2)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (alertItem.isOutOfCash) AlertCrimson.copy(alpha = 0.45f)
                                        else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = if (isBengali) "💵 টাকার অবস্থা" else "💵 Cash Balance",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = cashValueLabel,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (alertItem.isOutOfCash) {
                                                if (isDark) Color(0xFFFCA5A5) else AlertCrimson
                                            } else {
                                                SentEmerald
                                            }
                                        )
                                        Text(
                                            text = if (isBengali)
                                                "জমা: ৳${String.format(Locale.US, "%.0f", memSummary.cashDeposited)}"
                                            else
                                                "Dep: Tk ${String.format(Locale.US, "%.0f", memSummary.cashDeposited)}",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                // Rice Stock Box
                                val riceValueLabel = when {
                                    memSummary.remainingPots < 0.0 ->
                                        if (isBengali) "-${String.format(Locale.US, "%.1f", -memSummary.remainingPots)} পট ঘাটতি"
                                        else "-${String.format(Locale.US, "%.1f", -memSummary.remainingPots)}p Due"
                                    memSummary.remainingPots == 0.0 || member.potDeposits <= 0.0 ->
                                        if (isBengali) "0.0 পট (শেষ)" else "0.0p (Out)"
                                    else ->
                                        "+${String.format(Locale.US, "%.1f", memSummary.remainingPots)} ${if (isBengali) "পট" else "pots"}"
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (alertItem.isOutOfRice) {
                                        if (isDark) Color(0xFF451A03) else Color(0xFFFFFBEB)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (alertItem.isOutOfRice) AlertAmber.copy(alpha = 0.45f)
                                        else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = if (isBengali) "🍚 চাউলের অবস্থা" else "🍚 Rice Pots",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = riceValueLabel,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (alertItem.isOutOfRice) {
                                                if (isDark) Color(0xFFFCD34D) else AlertAmber
                                            } else {
                                                Color(0xFF0284C7)
                                            }
                                        )
                                        Text(
                                            text = if (isBengali)
                                                "জমা: ${String.format(Locale.US, "%.1f", member.potDeposits)} পট"
                                            else
                                                "Dep: ${String.format(Locale.US, "%.1f", member.potDeposits)} pots",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            // Bottom Action: Send WhatsApp Notice Button (48dp touch target)
                            Button(
                                onClick = {
                                    notifiedMap[member.id] = true
                                    WhatsAppShareHelper.shareDepletedBalanceNoticeToWhatsApp(
                                        context = context,
                                        summary = memSummary,
                                        messName = messName,
                                        month = currentMonth,
                                        isOutOfCash = alertItem.isOutOfCash,
                                        isOutOfRice = alertItem.isOutOfRice,
                                        customNote = customNote
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSent) SentEmerald else WhatsAppGreen,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("send_depleted_whatsapp_${member.id}")
                            ) {
                                Icon(
                                    imageVector = if (isSent) Icons.Default.Check else Icons.AutoMirrored.Filled.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isSent) {
                                        if (isBengali) "✓ নোটিশ পাঠানো হয়েছে • আবার পাঠান" else "✓ Notice Sent • Send Again"
                                    } else {
                                        if (isBengali) "হোয়াটসঅ্যাপে তাগাদা নোটিশ পাঠান" else "Send WhatsApp Notice"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Inline Edit Phone Dialog
    if (memberToEditPhone != null) {
        val targetMember = memberToEditPhone!!
        var phoneInput by remember(targetMember.id) { mutableStateOf(targetMember.phone) }
        AlertDialog(
            onDismissRequest = { memberToEditPhone = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Phone,
                    contentDescription = null,
                    tint = EmeraldPrimary,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = if (isBengali) "${targetMember.name}-এর মোবাইল নম্বর" else "${targetMember.name}'s Phone",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { phoneInput = it },
                    label = { Text(if (isBengali) "মোবাইল নম্বর (যেমন: 017xxxxxxxx)" else "Mobile Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateMember(targetMember.copy(phone = phoneInput.trim()))
                        memberToEditPhone = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SentEmerald,
                        contentColor = Color.White
                    )
                ) {
                    Text(if (isBengali) "সংরক্ষণ করুন" else "Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { memberToEditPhone = null }) {
                    Text(if (isBengali) "বাতিল" else "Cancel")
                }
            }
        )
    }
}
