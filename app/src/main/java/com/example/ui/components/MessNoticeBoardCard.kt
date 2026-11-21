package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MessNotice
import com.example.data.model.NOTICE_PRIORITY_IMPORTANT
import com.example.data.model.NOTICE_PRIORITY_URGENT
import com.example.ui.Language
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * High-luminance, ultra-high-contrast Mess Notice Board so announcements stand out clearly
 * for all members in both light and dark system themes.
 */
@Composable
fun MessNoticeBoardCard(
    notices: List<MessNotice>,
    isAdmin: Boolean,
    language: Language,
    onSaveNotice: (MessNotice, (Boolean, String) -> Unit) -> Unit,
    onDeleteNotice: (noticeId: String, title: String) -> Unit,
    modifier: Modifier = Modifier,
    allowManage: Boolean = isAdmin
) {
    var showEditorDialog by remember { mutableStateOf(false) }
    var editingNotice by remember { mutableStateOf<MessNotice?>(null) }
    var noticeToDelete by remember { mutableStateOf<MessNotice?>(null) }
    var showAllNotices by remember { mutableStateOf(false) }

    val activeNotices = remember(notices) {
        notices.filter { it.title.isNotBlank() || it.message.isNotBlank() }
    }

    if (activeNotices.isEmpty() && !allowManage) {
        return
    }

    val topNotice = activeNotices.firstOrNull()
    val isTopUrgent = topNotice?.priority == NOTICE_PRIORITY_URGENT

    // Ultra-bright high-contrast radiant palette for immediate readability
    val cardGradient = when {
        topNotice == null -> Brush.linearGradient(
            colors = listOf(Color(0xFFFEF9C3), Color(0xFFFEF08A))
        )
        isTopUrgent -> Brush.linearGradient(
            colors = listOf(Color(0xFFFEE2E2), Color(0xFFFECACA))
        )
        else -> Brush.linearGradient(
            colors = listOf(Color(0xFFFEF08A), Color(0xFFFDE047))
        )
    }

    val borderColor = when {
        topNotice != null && isTopUrgent -> Color(0xFFDC2626)
        else -> Color(0xFFD97706)
    }

    val headerPillColor = when {
        topNotice != null && isTopUrgent -> Color(0xFFB91C1C)
        else -> Color(0xFFB45309)
    }

    val primaryTextColor = if (topNotice != null && isTopUrgent) Color(0xFF450A0A) else Color(0xFF0F172A)
    val secondaryTextColor = if (topNotice != null && isTopUrgent) Color(0xFF7F1D1D) else Color(0xFF334155)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = borderColor.copy(alpha = 0.55f),
                spotColor = borderColor.copy(alpha = 0.65f)
            )
            .testTag("mess_notice_board_card"),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(2.5.dp, borderColor),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardGradient)
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = headerPillColor,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isTopUrgent) Icons.Default.Warning else Icons.Default.Campaign,
                                contentDescription = "Notice Board",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    topNotice != null && isTopUrgent -> if (language == Language.BENGALI)
                                        "জরুরি মেস নোটিশ" else "URGENT MESS NOTICE"
                                    else -> if (language == Language.BENGALI)
                                        "মেস নোটিশ বোর্ড (গুরুত্বপূর্ণ)" else "MESS NOTICE BOARD"
                                },
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                letterSpacing = 0.3.sp
                            )
                        }
                    }

                    if (allowManage) {
                        Button(
                            onClick = {
                                editingNotice = null
                                showEditorDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF047857),
                                contentColor = Color.White
                            ),
                            border = BorderStroke(1.dp, Color(0xFF34D399)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("add_notice_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (language == Language.BENGALI) "নতুন নোটিশ" else "Post Notice",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                if (topNotice == null) {
                    // Empty state shown only to Admin
                    Text(
                        text = if (language == Language.BENGALI)
                            "এখনো কোনো নোটিশ প্রকাশ করা হয়নি।"
                        else
                            "No announcements published yet.",
                        color = primaryTextColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = if (language == Language.BENGALI)
                            "মেস মিটিং, টাকা-চাউল জমার শেষ তারিখ বা জরুরি নির্দেশনা পিন করতে '+ নতুন নোটিশ' বাটনে চাপুন — সব মেম্বারের হোমে উজ্জ্বলভাবে দেখা যাবে।"
                        else
                            "Tap '+ Post Notice' to pin meeting dates, deposit deadlines, or hostel rules brightly for all members.",
                        color = secondaryTextColor,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                } else {
                    NoticeContentItem(
                        notice = topNotice,
                        primaryTextColor = primaryTextColor,
                        secondaryTextColor = secondaryTextColor,
                        accentColor = borderColor,
                        allowManage = allowManage,
                        language = language,
                        onEdit = {
                            editingNotice = topNotice
                            showEditorDialog = true
                        },
                        onDelete = { noticeToDelete = topNotice }
                    )

                    if (activeNotices.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.55f))
                                .clickable { showAllNotices = !showAllNotices }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (language == Language.BENGALI)
                                    "আরও ${activeNotices.size - 1}টি নোটিশ ${if (showAllNotices) "লুকান" else "দেখুন"}"
                                else
                                    "${if (showAllNotices) "Hide" else "Show"} ${activeNotices.size - 1} more notice(s)",
                                color = primaryTextColor,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp
                            )
                            Icon(
                                imageVector = if (showAllNotices) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = primaryTextColor
                            )
                        }

                        AnimatedVisibility(visible = showAllNotices) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                activeNotices.drop(1).forEach { extraNotice ->
                                    val extraUrgent = extraNotice.priority == NOTICE_PRIORITY_URGENT
                                    Surface(
                                        color = Color.White.copy(alpha = 0.85f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(
                                            1.5.dp,
                                            if (extraUrgent) Color(0xFFEF4444) else Color(0xFFF59E0B)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Box(modifier = Modifier.padding(12.dp)) {
                                            NoticeContentItem(
                                                notice = extraNotice,
                                                primaryTextColor = if (extraUrgent) Color(0xFF450A0A) else Color(0xFF0F172A),
                                                secondaryTextColor = if (extraUrgent) Color(0xFF7F1D1D) else Color(0xFF334155),
                                                accentColor = if (extraUrgent) Color(0xFFDC2626) else Color(0xFFD97706),
                                                allowManage = allowManage,
                                                language = language,
                                                onEdit = {
                                                    editingNotice = extraNotice
                                                    showEditorDialog = true
                                                },
                                                onDelete = { noticeToDelete = extraNotice }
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

    if (showEditorDialog) {
        NoticeEditorDialog(
            initial = editingNotice,
            language = language,
            onDismiss = { showEditorDialog = false },
            onClear = {
                editingNotice?.let { target ->
                    onDeleteNotice(target.id, target.title)
                }
                showEditorDialog = false
            },
            onSave = { draft ->
                onSaveNotice(draft) { success, _ ->
                    if (success) showEditorDialog = false
                }
            }
        )
    }

    if (noticeToDelete != null) {
        AlertDialog(
            onDismissRequest = { noticeToDelete = null },
            title = {
                Text(
                    text = if (language == Language.BENGALI) "নোটিশ মুছুন" else "Delete Notice",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (language == Language.BENGALI)
                        "আপনি কি '${noticeToDelete!!.title}' নোটিশটি মুছে ফেলতে চান?"
                    else
                        "Delete the notice '${noticeToDelete!!.title}'?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteNotice(noticeToDelete!!.id, noticeToDelete!!.title)
                        noticeToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFDC2626),
                        contentColor = Color.White
                    )
                ) {
                    Text(if (language == Language.BENGALI) "মুছুন" else "Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { noticeToDelete = null }) {
                    Text(if (language == Language.BENGALI) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun NoticeContentItem(
    notice: MessNotice,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    allowManage: Boolean,
    language: Language,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val timeText = remember(notice.updatedAt, notice.createdAt) {
        val ts = notice.updatedAt ?: notice.createdAt
        if (ts != null) {
            SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(ts.toDate())
        } else {
            ""
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (notice.pinned) {
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = "Pinned",
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = notice.title,
                    color = primaryTextColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 24.sp
                )
            }

            if (allowManage) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = if (language == Language.BENGALI) "নোটিশ এডিট করুন" else "Edit Notice",
                            tint = Color(0xFF1D4ED8),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = if (language == Language.BENGALI) "নোটিশ মুছুন" else "Delete Notice",
                            tint = Color(0xFFDC2626),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // High-brightness white inner box for crystal-clear reading contrast
        Surface(
            color = Color.White.copy(alpha = 0.88f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = notice.message,
                color = primaryTextColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 23.sp,
                modifier = Modifier.padding(12.dp)
            )
        }

        if (timeText.isNotBlank()) {
            Text(
                text = if (language == Language.BENGALI)
                    "প্রকাশিত/আপডেট: $timeText"
                else
                    "Updated: $timeText",
                color = secondaryTextColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun NoticeEditorDialog(
    initial: MessNotice?,
    language: Language,
    onDismiss: () -> Unit,
    onClear: (() -> Unit)? = null,
    onSave: (MessNotice) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var message by remember { mutableStateOf(initial?.message ?: "") }
    var priority by remember { mutableStateOf(initial?.priority ?: NOTICE_PRIORITY_IMPORTANT) }
    var pinned by remember { mutableStateOf(initial?.pinned ?: true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initial == null) {
                    if (language == Language.BENGALI) "📢 নতুন মেস নোটিশ লিখুন" else "📢 Publish Mess Notice"
                } else {
                    if (language == Language.BENGALI) "✏️ নোটিশ আপডেট করুন" else "✏️ Edit Mess Notice"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it.take(100)
                        errorText = null
                    },
                    label = {
                        Text(if (language == Language.BENGALI) "নোটিশের শিরোনাম" else "Notice Headline")
                    },
                    placeholder = {
                        Text(if (language == Language.BENGALI) "যেমন: মেস মিটিং / টাকা জমা" else "e.g. Mess Meeting / Deposit Deadline")
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notice_title_input")
                )

                OutlinedTextField(
                    value = message,
                    onValueChange = {
                        message = it.take(500)
                        errorText = null
                    },
                    label = {
                        Text(if (language == Language.BENGALI) "বিস্তারিত ঘোষণা" else "Announcement Details")
                    },
                    placeholder = {
                        Text(if (language == Language.BENGALI) "স্পষ্টভাবে পুরো বার্তাটি লিখুন..." else "Write full announcement message...")
                    },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notice_message_input")
                )

                Text(
                    text = if (language == Language.BENGALI) "হাইলাইট ধরন:" else "Highlight Style:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isImportant = priority == NOTICE_PRIORITY_IMPORTANT
                    Surface(
                        color = if (isImportant) Color(0xFFFDE047) else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            width = if (isImportant) 2.dp else 1.dp,
                            color = if (isImportant) Color(0xFFB45309) else Color.Gray.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { priority = NOTICE_PRIORITY_IMPORTANT }
                    ) {
                        Text(
                            text = if (language == Language.BENGALI) "⚡ গুরুত্বপূর্ণ (উজ্জ্বল)" else "⚡ Important",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            color = if (isImportant) Color(0xFF0F172A) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                        )
                    }

                    val isUrgent = priority == NOTICE_PRIORITY_URGENT
                    Surface(
                        color = if (isUrgent) Color(0xFFFCA5A5) else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            width = if (isUrgent) 2.dp else 1.dp,
                            color = if (isUrgent) Color(0xFFDC2626) else Color.Gray.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { priority = NOTICE_PRIORITY_URGENT }
                    ) {
                        Text(
                            text = if (language == Language.BENGALI) "🚨 অতি জরুরি" else "🚨 Urgent",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            color = if (isUrgent) Color(0xFF450A0A) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (language == Language.BENGALI) "উপরে পিন করে রাখুন" else "Pin to top",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Switch(
                        checked = pinned,
                        onCheckedChange = { pinned = it }
                    )
                }

                if (errorText != null) {
                    Text(
                        text = errorText!!,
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
                    val trimmedTitle = title.trim()
                    val trimmedMsg = message.trim()
                    when {
                        trimmedTitle.isBlank() && trimmedMsg.isBlank() && initial != null && onClear != null -> {
                            onClear()
                        }
                        trimmedTitle.isBlank() && trimmedMsg.isBlank() -> {
                            errorText = if (language == Language.BENGALI)
                                "কমপক্ষে শিরোনাম বা বার্তা লিখুন (ফাঁকা রাখলে ওভারভিউতে হাইড থাকবে)"
                            else
                                "Enter a title or message (leaving empty keeps it hidden on Overview)"
                        }
                        else -> {
                            val finalTitle = trimmedTitle.ifBlank {
                                if (language == Language.BENGALI) "গুরুত্বপূর্ণ ঘোষণা" else "Important Notice"
                            }
                            val finalMsg = trimmedMsg.ifBlank { trimmedTitle }
                            onSave(
                                MessNotice(
                                    id = initial?.id ?: "",
                                    messId = initial?.messId ?: "",
                                    title = finalTitle,
                                    message = finalMsg,
                                    priority = priority,
                                    pinned = pinned
                                )
                            )
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF059669),
                    contentColor = Color.White
                ),
                border = BorderStroke(1.dp, Color(0xFF34D399)),
                modifier = Modifier.testTag("save_notice_button")
            ) {
                Text(
                    text = if (initial != null && title.isBlank() && message.isBlank()) {
                        if (language == Language.BENGALI) "মুছে হাইড করুন" else "Clear & Hide"
                    } else {
                        if (language == Language.BENGALI) "প্রকাশ করুন" else "Publish"
                    },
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
