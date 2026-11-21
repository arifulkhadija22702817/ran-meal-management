package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MessBackup
import com.example.ui.Language
import com.example.ui.theme.PositiveGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DangerCrimson = Color(0xFFDC2626)

@Composable
fun AdminDangerZoneSection(
    backups: List<MessBackup>,
    language: Language,
    onResetData: (password: String, label: String, onComplete: (Boolean, String) -> Unit) -> Unit,
    onRestoreBackup: (backupId: String, onComplete: (Boolean, String) -> Unit) -> Unit,
    onCreateBackup: (label: String, onComplete: (Boolean, String) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    var showResetStep1Dialog by remember { mutableStateOf(false) }
    var showResetStep2Dialog by remember { mutableStateOf(false) }
    var resetAdminPasswordInput by remember { mutableStateOf("") }
    var resetPasswordVisible by remember { mutableStateOf(false) }
    var resetBackupLabelInput by remember { mutableStateOf("") }
    var isResettingInProgress by remember { mutableStateOf(false) }

    var showBackupsListDialog by remember { mutableStateOf(false) }
    var backupToRestore by remember { mutableStateOf<MessBackup?>(null) }
    var showCreateManualBackupDialog by remember { mutableStateOf(false) }
    var manualBackupLabelInput by remember { mutableStateOf("") }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, DangerCrimson.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_danger_zone_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(DangerCrimson.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = DangerCrimson,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (language == Language.ENGLISH)
                            "Danger Zone: Data Reset & Backups"
                        else
                            "ডেঞ্জার জোন: ডাটা রিসেট ও ব্যাকআপ",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = DangerCrimson
                    )
                    Text(
                        text = if (language == Language.ENGLISH)
                            "All data is auto-saved in cloud database before reset"
                        else
                            "রিসেট করলে সব তথ্য অটোমেটিক ডাটাবেজে ব্যাকআপ সেভ থাকবে",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Button 1: View Past Backups & Restore (Highlighted Blue)
            Button(
                onClick = { showBackupsListDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("admin_backups_list_btn"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF2563EB),
                    contentColor = Color.White
                ),
                border = BorderStroke(1.dp, Color(0xFF60A5FA))
            ) {
                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (language == Language.ENGLISH)
                        "Cloud Backups & Restore (${backups.size})"
                    else
                        "📂 ক্লাউড ব্যাকআপ তালিকা ও রিস্টোর (${backups.size}টি)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Button 2: Secure Reset with 2-step confirmation and admin password
            Button(
                onClick = { showResetStep1Dialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("admin_reset_mess_btn"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = DangerCrimson,
                    contentColor = Color.White
                ),
                border = BorderStroke(1.dp, Color(0xFFFCA5A5))
            ) {
                Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (language == Language.ENGLISH)
                        "Reset All Mess Data (Auto-Save Backup)"
                    else
                        "🚨 মেস ডাটা সম্পূর্ণ রিসেট (অটো-ব্যাকআপ সহ)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }

    // --- Danger Zone Step 1: Warning Dialog ---
    if (showResetStep1Dialog) {
        AlertDialog(
            onDismissRequest = { showResetStep1Dialog = false },
            icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = DangerCrimson) },
            title = {
                Text(
                    text = if (language == Language.ENGLISH) "Confirm Data Reset (Step 1/2)" else "মেস ডাটা রিসেট নিশ্চিতকরণ (ধাপ ১/২)",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (language == Language.ENGLISH)
                            "Warning: This will reset daily meals, bazaar expenses, utilities, and egg logs for a fresh cycle, and set member cash & rice deposits to 0."
                        else
                            "সতর্কতা: এই অপারেশনের মাধ্যমে বর্তমান মেসের সকল মিল শিট, বাজার খরচ, ইউটিলিটি বিল এবং ডিমের রেকর্ড নতুন সাইকেলের জন্য রিসেট হবে। সদস্যদের চাউল ও টাকা জমা শূন্য (০) করা হবে।",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = if (language == Language.ENGLISH)
                            "✓ Every record (members, meals, bazaar, utilities, eggs, and deposit history) will be automatically saved in the cloud database before resetting, and can be restored anytime."
                        else
                            "✓ রিসেট হওয়ার আগেই মেসের সকল তথ্য (সদস্য, মিল, বাজার, ইউটিলিটি, ডিম ও জমা হিস্ট্রি) স্বয়ংক্রিয়ভাবে ডাটাবেজে ব্যাকআপ সেভ হবে, যা দিয়ে যেকোনো সময় রিস্টোর করতে পারবেন।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PositiveGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetStep1Dialog = false
                        resetAdminPasswordInput = ""
                        resetBackupLabelInput = "Auto-Backup before Reset (${SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date())})"
                        showResetStep2Dialog = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DangerCrimson,
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                    modifier = Modifier.testTag("danger_zone_reset_step1_confirm")
                ) {
                    Text(
                        text = if (language == Language.ENGLISH) "Proceed to Step 2 (Password)" else "পরবর্তী ধাপ (পাসওয়ার্ড দিন)",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetStep1Dialog = false }) {
                    Text(if (language == Language.ENGLISH) "Cancel" else "বাতিল")
                }
            }
        )
    }

    // --- Danger Zone Step 2: Password Verification & Backup Label ---
    if (showResetStep2Dialog) {
        AlertDialog(
            onDismissRequest = { if (!isResettingInProgress) showResetStep2Dialog = false },
            icon = { Icon(Icons.Default.Lock, contentDescription = null, tint = DangerCrimson) },
            title = {
                Text(
                    text = if (language == Language.ENGLISH) "Admin Password Required (Step 2/2)" else "এডমিন পাসওয়ার্ড যাচাই (ধাপ ২/২)",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (language == Language.ENGLISH)
                            "Enter the admin password to confirm reset and auto-backup creation:"
                        else
                            "ভুলবশত ক্লিক রোধ করার জন্য মেস এডমিন পাসওয়ার্ড প্রদান করুন:",
                        style = MaterialTheme.typography.bodyMedium
                    )

                    OutlinedTextField(
                        value = resetAdminPasswordInput,
                        onValueChange = { resetAdminPasswordInput = it },
                        label = { Text(if (language == Language.ENGLISH) "Admin Password" else "এডমিন পাসওয়ার্ড") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        visualTransformation = if (resetPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { resetPasswordVisible = !resetPasswordVisible }) {
                                Icon(
                                    imageVector = if (resetPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (resetPasswordVisible) "Hide Password" else "Show Password"
                                )
                            }
                        }
                    )

                    OutlinedTextField(
                        value = resetBackupLabelInput,
                        onValueChange = { resetBackupLabelInput = it },
                        label = { Text(if (language == Language.ENGLISH) "Backup Snapshot Name" else "ব্যাকআপের নাম (ঐচ্ছিক)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        isResettingInProgress = true
                        onResetData(resetAdminPasswordInput, resetBackupLabelInput) { success, _ ->
                            isResettingInProgress = false
                            if (success) {
                                showResetStep2Dialog = false
                            }
                        }
                    },
                    enabled = resetAdminPasswordInput.isNotBlank() && !isResettingInProgress,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DangerCrimson,
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                    modifier = Modifier.testTag("danger_zone_reset_step2_confirm")
                ) {
                    Text(
                        text = if (language == Language.ENGLISH) "Confirm Reset & Backup" else "নিশ্চিত রিসেট ও ব্যাকআপ",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetStep2Dialog = false },
                    enabled = !isResettingInProgress
                ) {
                    Text(if (language == Language.ENGLISH) "Cancel" else "বাতিল")
                }
            }
        )
    }

    // --- Backups List & Restore Dialog ---
    if (showBackupsListDialog) {
        val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }
        AlertDialog(
            onDismissRequest = { showBackupsListDialog = false },
            icon = { Icon(Icons.Default.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (language == Language.ENGLISH) "Cloud Backups" else "ক্লাউড ব্যাকআপ ও রিস্টোর",
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = {
                            manualBackupLabelInput = "Manual Backup (${SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date())})"
                            showCreateManualBackupDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Backup, contentDescription = "New Backup", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (language == Language.BENGALI) "নতুন" else "New",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            text = {
                if (backups.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (language == Language.ENGLISH) "No saved backups found." else "কোনো ব্যাকআপ পাওয়া যায়নি।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                manualBackupLabelInput = "Manual Backup (${SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date())})"
                                showCreateManualBackupDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF059669),
                                contentColor = Color.White
                            ),
                            border = BorderStroke(1.dp, Color(0xFF34D399))
                        ) {
                            Text(
                                text = if (language == Language.ENGLISH) "Create New Backup Now" else "নতুন ব্যাকআপ তৈরি করুন",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else {
                    val backupsListState = rememberLazyListState()
                    LazyColumn(
                        state = backupsListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 350.dp)
                            .drawLazyListScrollbar(backupsListState)
                            .padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(backups) { backup ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = backup.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = { backupToRestore = backup },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color(0xFF059669),
                                                contentColor = Color.White
                                            ),
                                            border = BorderStroke(1.dp, Color(0xFF34D399)),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(14.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = if (language == Language.ENGLISH) "Restore" else "রিস্টোর",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    val dateDisplay = backup.timestamp?.toDate()?.let { dateFormat.format(it) } ?: backup.dateString
                                    Text(
                                        text = "${if (language == Language.ENGLISH) "Date:" else "তারিখ:"} $dateDisplay",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${if (language == Language.ENGLISH) "Members:" else "সদস্য:"} ${backup.membersCount} • ${if (language == Language.ENGLISH) "Meals:" else "মিল:"} ${backup.mealsCount} • ${if (language == Language.ENGLISH) "Bazaar:" else "বাজার:"} ${backup.expensesCount} • ${if (language == Language.ENGLISH) "Utilities:" else "ইউটিলিটি:"} ${backup.utilitiesCount} • ${if (language == Language.ENGLISH) "Deposits:" else "জমা:"} ${backup.depositHistoriesCount}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBackupsListDialog = false }) {
                    Text(if (language == Language.ENGLISH) "Close" else "বন্ধ করুন")
                }
            }
        )
    }

    // --- Confirm Restore Backup Dialog ---
    if (backupToRestore != null) {
        val target = backupToRestore!!
        AlertDialog(
            onDismissRequest = { backupToRestore = null },
            icon = { Icon(Icons.Default.Restore, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = {
                Text(
                    text = if (language == Language.ENGLISH) "Restore Data Backup?" else "ব্যাকআপ রিস্টোর করবেন?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (language == Language.ENGLISH)
                        "Are you sure you want to restore '${target.label}'? This will replace current mess data with the records from this backup snapshot."
                    else
                        "আপনি কি নিশ্চিতভাবে '${target.label}' ব্যাকআপটি বর্তমান মেস সিস্টেমে রিস্টোর করতে চান? এটি মেসের সকল তথ্যকে এই ব্যাকআপের অবস্থায় ফিরিয়ে আনবে।"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val backupId = target.id
                        backupToRestore = null
                        showBackupsListDialog = false
                        onRestoreBackup(backupId) { _, _ -> }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF059669),
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color(0xFF34D399))
                ) {
                    Text(
                        text = if (language == Language.ENGLISH) "Confirm Restore" else "হ্যাঁ, রিস্টোর করুন",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { backupToRestore = null }) {
                    Text(if (language == Language.ENGLISH) "Cancel" else "বাতিল")
                }
            }
        )
    }

    // --- Manual Backup Create Dialog ---
    if (showCreateManualBackupDialog) {
        AlertDialog(
            onDismissRequest = { showCreateManualBackupDialog = false },
            icon = { Icon(Icons.Default.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = {
                Text(
                    text = if (language == Language.ENGLISH) "Create Manual Backup" else "নতুন ক্লাউড ব্যাকআপ তৈরি করুন",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (language == Language.ENGLISH)
                            "Save a complete snapshot of current members, meals, expenses, utilities, and deposit histories into the cloud database."
                        else
                            "বর্তমান মেসের সকল সদস্য, মিল, বাজার খরচ, ইউটিলিটি এবং জমার ইতিহাসের একটি নিরাপদ ক্লাউড স্ন্যাপশট ব্যাকআপ রাখুন।"
                    )
                    OutlinedTextField(
                        value = manualBackupLabelInput,
                        onValueChange = { manualBackupLabelInput = it },
                        label = { Text(if (language == Language.ENGLISH) "Backup Label" else "ব্যাকআপের নাম") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val label = manualBackupLabelInput
                        showCreateManualBackupDialog = false
                        onCreateBackup(label) { _, _ -> }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF059669),
                        contentColor = Color.White
                    ),
                    border = BorderStroke(1.dp, Color(0xFF34D399))
                ) {
                    Text(
                        text = if (language == Language.ENGLISH) "Save Backup" else "ব্যাকআপ সেভ করুন",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateManualBackupDialog = false }) {
                    Text(if (language == Language.ENGLISH) "Cancel" else "বাতিল")
                }
            }
        )
    }
}
