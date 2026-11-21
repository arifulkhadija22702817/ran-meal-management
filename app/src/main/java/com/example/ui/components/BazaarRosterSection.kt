package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BazaarDuty
import com.example.data.model.Member
import com.example.ui.Language
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.EmeraldPrimary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Formats YYYY-MM-DD with its localized day of week, e.g. "21 Nov 2026 (শনিবার)"
 */
fun formatDutyDateWithDay(dateStr: String, language: Language): String {
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = parser.parse(dateStr) ?: return dateStr
        val cal = Calendar.getInstance().apply { time = parsed }
        val dayName = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> if (language == Language.BENGALI) "শনিবার" else "Sat"
            Calendar.SUNDAY -> if (language == Language.BENGALI) "রবিবার" else "Sun"
            Calendar.MONDAY -> if (language == Language.BENGALI) "সোমবার" else "Mon"
            Calendar.TUESDAY -> if (language == Language.BENGALI) "মঙ্গলবার" else "Tue"
            Calendar.WEDNESDAY -> if (language == Language.BENGALI) "বুধবার" else "Wed"
            Calendar.THURSDAY -> if (language == Language.BENGALI) "বৃহস্পতিবার" else "Thu"
            Calendar.FRIDAY -> if (language == Language.BENGALI) "শুক্রবার" else "Fri"
            else -> ""
        }
        val prettyDate = SimpleDateFormat("dd MMM yyyy", Locale.US).format(parsed)
        "$prettyDate ($dayName)"
    } catch (_: Exception) {
        dateStr
    }
}

private fun offsetDateFromToday(daysOffset: Int): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, daysOffset)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

/**
 * Compact highlight strip for Overview / Dashboard showing today's and tomorrow's scheduled bazaar shoppers.
 */
@Composable
fun TodayBazaarDutyStrip(
    duties: List<BazaarDuty>,
    language: Language,
    onOpenBazaarRoster: () -> Unit,
    modifier: Modifier = Modifier
) {
    val todayStr = remember { offsetDateFromToday(0) }
    val tomorrowStr = remember { offsetDateFromToday(1) }
    val todayDuty = duties.firstOrNull { it.date == todayStr }
    val tomorrowDuty = duties.firstOrNull { it.date == tomorrowStr }

    Card(
        onClick = onOpenBazaarRoster,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, Color(0xFF0EA5E9).copy(alpha = 0.55f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
            .fillMaxWidth()
            .testTag("dashboard_bazaar_duty_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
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
                        .background(Color(0xFF0EA5E9).copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ShoppingBag,
                        contentDescription = null,
                        tint = Color(0xFF0284C7),
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (language == Language.BENGALI)
                            "আজকের বাজারের পালা (${formatDutyDateWithDay(todayStr, language)})"
                        else
                            "Today's Bazaar Duty ($todayStr)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0284C7)
                    )
                    Text(
                        text = if (todayDuty != null) {
                            val statusTag = if (todayDuty.completed) {
                                if (language == Language.BENGALI) " ✅ সম্পন্ন" else " ✅ Done"
                            } else {
                                if (language == Language.BENGALI) " • নির্ধারিত" else " • Assigned"
                            }
                            "${todayDuty.memberName}$statusTag"
                        } else {
                            if (language == Language.BENGALI) "আজকের বাজারকারী নির্ধারিত নেই (সেট করতে ট্যাপ করুন)"
                            else "No shopper assigned today (tap to set)"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (tomorrowDuty != null) {
                        Text(
                            text = if (language == Language.BENGALI)
                                "আগামীকাল: ${tomorrowDuty.memberName}"
                            else
                                "Tomorrow: ${tomorrowDuty.memberName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full Interactive Bazaar Duty Roster Card for BazaarScreen where Admin picks dates & members
 * and everyone can track who shops when.
 */
@Composable
fun BazaarRosterSection(
    duties: List<BazaarDuty>,
    members: List<Member>,
    isAdmin: Boolean,
    language: Language,
    onSaveDuty: (BazaarDuty, (Boolean, String) -> Unit) -> Unit,
    onToggleCompleted: (BazaarDuty, Boolean) -> Unit,
    onDeleteDuty: (dutyId: String, label: String) -> Unit
) {
    var showAssignDialog by remember { mutableStateOf(false) }
    var editingDuty by remember { mutableStateOf<BazaarDuty?>(null) }
    var dutyToDelete by remember { mutableStateOf<BazaarDuty?>(null) }
    var showPastDuties by remember { mutableStateOf(false) }

    val todayStr = remember { offsetDateFromToday(0) }
    val tomorrowStr = remember { offsetDateFromToday(1) }

    val dutyCountsByMember = remember(duties) {
        duties.groupingBy { it.memberId }.eachCount()
    }

    val upcomingDuties = remember(duties, todayStr) {
        duties.filter { it.date >= todayStr }.sortedBy { it.date }
    }
    val pastDuties = remember(duties, todayStr) {
        duties.filter { it.date < todayStr }.sortedByDescending { it.date }
    }
    val visibleList = if (showPastDuties) {
        upcomingDuties + pastDuties
    } else {
        upcomingDuties
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, Color(0xFF0EA5E9).copy(alpha = 0.45f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bazaar_roster_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Section Title + Add Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0284C7)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "Bazaar Roster",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (language == Language.BENGALI)
                                "বাজার পালার রোস্টার"
                            else
                                "Bazaar Duty Roster",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (language == Language.BENGALI)
                                "কত তারিখে কে বাজার করবে তার তালিকা"
                            else
                                "Scheduled shopper by date",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isAdmin) {
                    Button(
                        onClick = {
                            editingDuty = null
                            showAssignDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0284C7),
                            contentColor = Color.White
                        ),
                        border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(42.dp)
                            .testTag("assign_bazaar_duty_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (language == Language.BENGALI) "পালা ঠিক করুন" else "Assign",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            if (visibleList.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isAdmin) {
                            if (language == Language.BENGALI)
                                "এখনো আগামী দিনগুলোর বাজার পালা সেট করা হয়নি। উপরের 'পালা ঠিক করুন' বাটনে চাপ দিয়ে তারিখ ও সদস্য সিলেক্ট করুন।"
                            else
                                "No upcoming bazaar duties scheduled. Tap 'Assign' to pick a date and member."
                        } else {
                            if (language == Language.BENGALI)
                                "আগামী দিনগুলোর জন্য এখনো কোনো বাজার পালা নির্ধারিত হয়নি।"
                            else
                                "No upcoming bazaar duty scheduled yet."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    visibleList.forEach { duty ->
                        val isToday = duty.date == todayStr
                        val isTomorrow = duty.date == tomorrowStr
                        val isPast = duty.date < todayStr

                        val rowBg = when {
                            isToday -> Color(0xFF0284C7).copy(alpha = 0.12f)
                            duty.completed -> Color(0xFF059669).copy(alpha = 0.08f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        }
                        val rowBorder = when {
                            isToday -> Color(0xFF0284C7)
                            duty.completed -> Color(0xFF10B981).copy(alpha = 0.6f)
                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                        }

                        Surface(
                            color = rowBg,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(if (isToday) 1.5.dp else 1.dp, rowBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bazaar_duty_row_${duty.date}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = formatDutyDateWithDay(duty.date, language),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isToday) Color(0xFF0284C7) else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (isToday || isTomorrow) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(
                                                        if (isToday) Color(0xFF0284C7) else AmberSecondary
                                                    )
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = if (isToday) {
                                                        if (language == Language.BENGALI) "আজ" else "TODAY"
                                                    } else {
                                                        if (language == Language.BENGALI) "আগামীকাল" else "TOMORROW"
                                                    },
                                                    color = Color.White,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                        } else if (isPast) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color.Gray.copy(alpha = 0.25f))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = if (language == Language.BENGALI) "পূর্বের" else "PAST",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(3.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Person,
                                            contentDescription = null,
                                            tint = EmeraldPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = duty.memberName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(
                                                    if (duty.completed) Color(0xFF059669).copy(alpha = 0.16f)
                                                    else AmberSecondary.copy(alpha = 0.18f)
                                                )
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = if (duty.completed) {
                                                    if (language == Language.BENGALI) "✅ সম্পন্ন" else "✅ Done"
                                                } else {
                                                    if (language == Language.BENGALI) "⏳ বাকি" else "⏳ Pending"
                                                },
                                                color = if (duty.completed) Color(0xFF047857) else Color(0xFFB45309),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    if (duty.note.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = duty.note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (isAdmin) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { onToggleCompleted(duty, !duty.completed) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (duty.completed) Icons.Default.CheckCircle else Icons.Default.PendingActions,
                                                contentDescription = if (language == Language.BENGALI)
                                                    "সম্পন্ন / বাকি টগল" else "Toggle Completed",
                                                tint = if (duty.completed) Color(0xFF059669) else AmberSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                editingDuty = duty
                                                showAssignDialog = true
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = if (language == Language.BENGALI)
                                                    "তারিখ বা সদস্য পরিবর্তন" else "Edit Bazaar Duty",
                                                tint = Color(0xFF2563EB),
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { dutyToDelete = duty },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = if (language == Language.BENGALI)
                                                    "বাতিল করুন" else "Remove Duty",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (pastDuties.isNotEmpty()) {
                TextButton(
                    onClick = { showPastDuties = !showPastDuties },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(
                        text = if (showPastDuties) {
                            if (language == Language.BENGALI) "পূর্বের তালিকা লুকান" else "Hide past schedule"
                        } else {
                            if (language == Language.BENGALI)
                                "পূর্বের ${pastDuties.size} দিনের রেকর্ড দেখুন"
                            else
                                "View ${pastDuties.size} past schedule(s)"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }

    if (showAssignDialog) {
        AssignBazaarDutyDialog(
            initial = editingDuty,
            members = members,
            dutyCountsByMember = dutyCountsByMember,
            language = language,
            onDismiss = { showAssignDialog = false },
            onConfirm = { newDuty ->
                onSaveDuty(newDuty) { ok, _ ->
                    if (ok) showAssignDialog = false
                }
            }
        )
    }

    if (dutyToDelete != null) {
        AlertDialog(
            onDismissRequest = { dutyToDelete = null },
            title = {
                Text(
                    text = if (language == Language.BENGALI) "বাজার পালা বাতিল করুন" else "Remove Bazaar Duty",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (language == Language.BENGALI)
                        "${dutyToDelete!!.date} তারিখে ${dutyToDelete!!.memberName}-এর বাজার পালা কি মুছে ফেলবেন?"
                    else
                        "Remove ${dutyToDelete!!.memberName}'s duty for ${dutyToDelete!!.date}?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val d = dutyToDelete!!
                        onDeleteDuty(d.id.ifBlank { d.date }, "${d.date} (${d.memberName})")
                        dutyToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFDC2626),
                        contentColor = Color.White
                    )
                ) {
                    Text(if (language == Language.BENGALI) "মুছুন" else "Remove", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { dutyToDelete = null }) {
                    Text(if (language == Language.BENGALI) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AssignBazaarDutyDialog(
    initial: BazaarDuty?,
    members: List<Member>,
    dutyCountsByMember: Map<String, Int>,
    language: Language,
    onDismiss: () -> Unit,
    onConfirm: (BazaarDuty) -> Unit
) {
    val activeMembers = remember(members) { members.filter { it.active } }
    var selectedDate by remember { mutableStateOf(initial?.date ?: offsetDateFromToday(0)) }
    var selectedMemberId by remember {
        mutableStateOf(
            initial?.memberId?.ifBlank { activeMembers.firstOrNull()?.id ?: "" }
                ?: activeMembers.firstOrNull()?.id.orEmpty()
        )
    }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val selectedMember = activeMembers.firstOrNull { it.id == selectedMemberId }

    if (showDatePicker) {
        val initialMillis = remember(selectedDate) {
            try {
                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                sdf.parse(selectedDate)?.time ?: System.currentTimeMillis()
            } catch (_: Exception) {
                System.currentTimeMillis()
            }
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                Button(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            selectedDate = sdf.format(Date(millis))
                        }
                        showDatePicker = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF059669),
                        contentColor = Color.White
                    )
                ) {
                    Text(if (language == Language.BENGALI) "সিলেক্ট করুন" else "Select", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(if (language == Language.BENGALI) "বাতিল" else "Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (language == Language.BENGALI)
                    "🛒 কত তারিখে কে বাজার করবে সিলেক্ট করুন"
                else
                    "🛒 Assign Bazaar Date & Member",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Step 1: Select Date
                Text(
                    text = if (language == Language.BENGALI) "১) কত তারিখ সিলেক্ট করুন:" else "1) Select Date:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0284C7)
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        0 to (if (language == Language.BENGALI) "আজ" else "Today"),
                        1 to (if (language == Language.BENGALI) "আগামীকাল" else "Tomorrow"),
                        2 to (if (language == Language.BENGALI) "পরশু" else "+2 Days"),
                        3 to (if (language == Language.BENGALI) "+৩ দিন" else "+3 Days")
                    ).forEach { (offset, label) ->
                        val chipDate = offsetDateFromToday(offset)
                        val isSelected = selectedDate == chipDate
                        Surface(
                            color = if (isSelected) Color(0xFF0284C7) else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedDate = chipDate }
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, Color(0xFF0284C7)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pick_bazaar_date_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = Color(0xFF0284C7),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatDutyDateWithDay(selectedDate, language),
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0284C7)
                    )
                }

                // Step 2: Select Member
                Text(
                    text = if (language == Language.BENGALI) "২) কে বাজার করবে সিলেক্ট করুন:" else "2) Select Member:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = EmeraldPrimary
                )

                if (activeMembers.isEmpty()) {
                    Text(
                        text = if (language == Language.BENGALI)
                            "কোনো সক্রিয় সদস্য পাওয়া যায়নি। প্রথমে সদস্য যোগ করুন।"
                        else
                            "No active members found.",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 13.sp
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 210.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(activeMembers, key = { it.id }) { member ->
                            val isSelected = member.id == selectedMemberId
                            val turns = dutyCountsByMember[member.id] ?: 0
                            Surface(
                                color = if (isSelected) EmeraldPrimary.copy(alpha = 0.14f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) EmeraldPrimary else Color.Transparent
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedMemberId = member.id
                                        errorMessage = null
                                    }
                                    .testTag("select_bazaar_member_${member.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = member.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        val roomText = if (member.roomNumber.isNotBlank()) "রুম: ${member.roomNumber} • " else ""
                                        Text(
                                            text = if (language == Language.BENGALI)
                                                "${roomText}পালা: $turns বার"
                                            else
                                                "${roomText}Duties: $turns",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Selected",
                                            tint = EmeraldPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = {
                        Text(if (language == Language.BENGALI) "নোট (ঐচ্ছিক, যেমন: সকালের বাজার)" else "Note (Optional)")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val member = selectedMember
                    if (member == null) {
                        errorMessage = if (language == Language.BENGALI)
                            "দয়া করে একজন সদস্য সিলেক্ট করুন"
                        else
                            "Please select a member"
                    } else {
                        onConfirm(
                            BazaarDuty(
                                id = if (initial != null && initial.date == selectedDate) initial.id else selectedDate,
                                messId = initial?.messId ?: "",
                                date = selectedDate,
                                memberId = member.id,
                                memberName = member.name,
                                note = note.trim(),
                                completed = if (initial != null && initial.date == selectedDate) initial.completed else false
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF059669),
                    contentColor = Color.White
                ),
                border = BorderStroke(1.dp, Color(0xFF34D399)),
                modifier = Modifier.testTag("confirm_bazaar_duty_button")
            ) {
                Text(
                    text = if (language == Language.BENGALI) "সংরক্ষণ করুন" else "Save Schedule",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (language == Language.BENGALI) "বাতিল" else "Cancel")
            }
        }
    )
}
