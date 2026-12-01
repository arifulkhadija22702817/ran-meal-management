package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.service.GitHubLiveDiagnostics
import com.example.data.service.GitHubReleaseInfo
import com.example.data.service.GitHubUpdateService
import com.example.ui.Language
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NegativeRed
import com.example.ui.theme.PositiveGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GitHubUpdateTabScreen(
    language: Language,
    diagnostics: GitHubLiveDiagnostics?,
    isChecking: Boolean,
    onRefreshCheck: () -> Unit,
    onTriggerForceUpdateGate: (GitHubReleaseInfo) -> Unit,
    onToggleLanguage: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null
) {
    if (onBack != null) {
        BackHandler(enabled = true) { onBack() }
    }

    val context = LocalContext.current
    var tokenInput by remember { mutableStateOf(GitHubUpdateService.getGitHubToken(context)) }
    var showTokenSection by remember { mutableStateOf(false) }
    var showTokenPlaintext by remember { mutableStateOf(false) }
    var tokenSavedMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(diagnostics?.releasesHttpCode, diagnostics?.commitsHttpCode) {
        if (diagnostics != null && (diagnostics.releasesHttpCode == 404 || diagnostics.commitsHttpCode == 404)) {
            showTokenSection = true
        }
    }

    val bodyContent: @Composable (Modifier) -> Unit = { containerModifier ->
        Box(
            modifier = containerModifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val isUpdateRequired = diagnostics?.isUpdateRequired == true
                val hasCommitWithoutRelease = diagnostics != null &&
                    !isUpdateRequired &&
                    diagnostics.latestCommit != null &&
                    diagnostics.latestRelease == null
                val isError = diagnostics != null &&
                    !isUpdateRequired &&
                    !hasCommitWithoutRelease &&
                    (diagnostics.releasesHttpCode >= 400 || diagnostics.releasesHttpCode == 0) &&
                    diagnostics.latestRelease == null

                val statusAccent = when {
                    isUpdateRequired -> NegativeRed
                    hasCommitWithoutRelease -> AmberSecondary
                    isError -> NegativeRed
                    else -> PositiveGreen
                }

                // Live Update Notification & Status Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("update_tab_status_card"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = statusAccent.copy(alpha = 0.09f)
                    ),
                    border = BorderStroke(1.2.dp, statusAccent.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(statusAccent.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = when {
                                        isUpdateRequired -> Icons.Default.NotificationsActive
                                        hasCommitWithoutRelease -> Icons.Default.SystemUpdate
                                        isError -> Icons.Default.ErrorOutline
                                        else -> Icons.Default.CheckCircle
                                    },
                                    contentDescription = null,
                                    tint = statusAccent,
                                    modifier = Modifier.size(26.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (diagnostics == null) {
                                        if (language == Language.BENGALI) "GitHub স্ট্যাটাস যাচাই হচ্ছে..." else "Checking GitHub status..."
                                    } else {
                                        if (language == Language.BENGALI) diagnostics.statusTitleBn else diagnostics.statusTitleEn
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = statusAccent
                                )
                                if (diagnostics != null) {
                                    Text(
                                        text = (if (language == Language.BENGALI) "সর্বশেষ চেক: " else "Last checked: ") +
                                            formatCheckedTime(diagnostics.checkedAtMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (diagnostics != null) {
                            Text(
                                text = if (language == Language.BENGALI) diagnostics.statusDetailBn else diagnostics.statusDetailEn,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onRefreshCheck,
                                enabled = !isChecking,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldPrimary,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("update_tab_check_now_btn")
                            ) {
                                if (isChecking) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (language == Language.BENGALI) {
                                        if (isChecking) "চেক হচ্ছে..." else "এখনই GitHub চেক করুন"
                                    } else {
                                        if (isChecking) "Checking..." else "Check GitHub Now"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (diagnostics?.latestRelease != null && diagnostics.isUpdateRequired) {
                                Button(
                                    onClick = { onTriggerForceUpdateGate(diagnostics.latestRelease) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NegativeRed,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("update_tab_open_gate_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (language == Language.BENGALI) "আপডেট করুন" else "Update Gate",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Installed App Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (language == Language.BENGALI) "ইনস্টলকৃত অ্যাপের তথ্য" else "Installed App Info",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        DiagnosticKeyValueRow(
                            label = if (language == Language.BENGALI) "ভার্সন ও বিল্ড" else "Version & Build",
                            value = "v${BuildConfig.VERSION_NAME} (Build #${BuildConfig.VERSION_CODE})"
                        )
                        DiagnosticKeyValueRow(
                            label = if (language == Language.BENGALI) "বিল্ড Commit" else "Build Commit SHA",
                            value = BuildConfig.GIT_COMMIT_SHA.ifBlank {
                                if (language == Language.BENGALI) "লোকাল / AI Studio বিল্ড" else "Local / AI Studio Build"
                            }
                        )
                        DiagnosticKeyValueRow(
                            label = if (language == Language.BENGALI) "GitHub রিপো" else "GitHub Repo",
                            value = BuildConfig.GITHUB_REPO
                        )
                    }
                }

                // Latest GitHub Release & Commit Feed Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("update_tab_github_feed_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Code,
                                    contentDescription = null,
                                    tint = AmberSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (language == Language.BENGALI) "GitHub লাইভ পুশ ও রিলিজ ফিড" else "Live GitHub Push & Release Feed",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (diagnostics != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Releases HTTP: ${diagnostics.releasesHttpCode}  •  Commits HTTP: ${diagnostics.commitsHttpCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                        .testTag("update_tab_http_codes")
                                )
                            }
                        }

                        // Latest Commit Section (updates immediately on every git push)
                        HorizontalDivider()
                        Text(
                            text = if (language == Language.BENGALI) "সর্বশেষ GitHub Push (Commit):" else "Latest GitHub Push (Commit):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        val commit = diagnostics?.latestCommit
                        if (commit != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = AmberSecondary.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, AmberSecondary.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "SHA: ${commit.sha.take(7)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = AmberSecondary
                                        )
                                        if (commit.date.isNotBlank()) {
                                            Text(
                                                text = commit.date.take(19).replace("T", " "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Text(
                                        text = commit.message.ifBlank { "(No commit message)" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    TextButton(
                                        onClick = { GitHubUpdateService.openReleaseInBrowser(context, commit.htmlUrl) },
                                        modifier = Modifier.align(Alignment.End)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (language == Language.BENGALI) "GitHub Commit দেখুন" else "View Commit"
                                        )
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = if (language == Language.BENGALI)
                                    "কোনো GitHub Commit পড়া যায়নি (HTTP ${diagnostics?.commitsHttpCode ?: 0})।"
                                else
                                    "Could not load latest commit (HTTP ${diagnostics?.commitsHttpCode ?: 0}).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Latest Release APK Section
                        HorizontalDivider()
                        Text(
                            text = if (language == Language.BENGALI) "সর্বশেষ GitHub APK Release:" else "Latest GitHub APK Release:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldPrimary
                        )

                        val release = diagnostics?.latestRelease
                        if (release != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = EmeraldPrimary.copy(alpha = 0.08f),
                                border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${release.releaseTitle} (${release.tagName})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldPrimary
                                    )
                                    Text(
                                        text = if (release.apkDownloadUrl != null) {
                                            if (language == Language.BENGALI)
                                                "APK সংযুক্ত আছে: ${release.apkFileName ?: "app.apk"}"
                                            else
                                                "APK attached: ${release.apkFileName ?: "app.apk"}"
                                        } else {
                                            if (language == Language.BENGALI)
                                                "APK ফাইল এখনো তৈরি হচ্ছে বা যুক্ত হয়নি।"
                                            else
                                                "APK asset is still building or missing."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (release.releaseNotes.isNotBlank()) {
                                        Text(
                                            text = release.releaseNotes,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(
                                            onClick = { GitHubUpdateService.openReleaseInBrowser(context, release.htmlUrl) }
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = if (language == Language.BENGALI) "GitHub Release খুলুন" else "Open Release"
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = if (language == Language.BENGALI)
                                    "এখনো কোনো GitHub Release পাওয়া যায়নি। GitHub repo-তে `publish-apk.yml` workflow চালু হয়ে Release তৈরি হলেই এখানে APK দেখাবে এবং অ্যাপ লক হয়ে আপডেট চাইবে।"
                                else
                                    "No GitHub Release found yet. Once `publish-apk.yml` finishes creating a Release on GitHub, the APK will appear here and lock access until updated.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Private Repo Optional Token Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Key,
                                    contentDescription = null,
                                    tint = AmberSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = if (language == Language.BENGALI)
                                            "Private GitHub Repo টোকেন (ঐচ্ছিক)"
                                        else
                                            "Private GitHub Repo Token (Optional)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (tokenInput.isNotBlank()) {
                                            if (language == Language.BENGALI) "টোকেন সেট করা আছে" else "Token configured"
                                        } else {
                                            if (language == Language.BENGALI) "Repo Private হলে 404 এড়াতে ব্যবহার করুন" else "Only needed if repo is Private (HTTP 404)"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            TextButton(
                                onClick = { showTokenSection = !showTokenSection },
                                modifier = Modifier.testTag("update_tab_toggle_token_btn")
                            ) {
                                Text(
                                    text = if (showTokenSection) {
                                        if (language == Language.BENGALI) "লুকান" else "Hide"
                                    } else {
                                        if (language == Language.BENGALI) "সেট করুন" else "Configure"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        AnimatedVisibility(visible = showTokenSection) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = tokenInput,
                                    onValueChange = {
                                        tokenInput = it
                                        tokenSavedMessage = null
                                    },
                                    label = {
                                        Text(
                                            if (language == Language.BENGALI)
                                                "GitHub Personal Access Token (Read-only)"
                                            else
                                                "GitHub Personal Access Token (Read-only)"
                                        )
                                    },
                                    singleLine = true,
                                    visualTransformation = if (showTokenPlaintext) {
                                        VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    trailingIcon = {
                                        TextButton(onClick = { showTokenPlaintext = !showTokenPlaintext }) {
                                            Text(if (showTokenPlaintext) "Hide" else "Show", fontSize = 11.sp)
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("update_tab_token_input")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            GitHubUpdateService.saveGitHubToken(context, tokenInput)
                                            tokenSavedMessage = if (language == Language.BENGALI) {
                                                "টোকেন সেভ হয়েছে। GitHub যাচাই করা হচ্ছে..."
                                            } else {
                                                "Token saved. Re-checking GitHub..."
                                            }
                                            onRefreshCheck()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("update_tab_save_token_btn")
                                    ) {
                                        Text(
                                            text = if (language == Language.BENGALI) "সেভ ও চেক করুন" else "Save & Check",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            tokenInput = ""
                                            GitHubUpdateService.saveGitHubToken(context, "")
                                            tokenSavedMessage = if (language == Language.BENGALI) {
                                                "টোকেন মুছে ফেলা হয়েছে।"
                                            } else {
                                                "Token cleared."
                                            }
                                            onRefreshCheck()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("update_tab_clear_token_btn")
                                    ) {
                                        Text(if (language == Language.BENGALI) "মুছুন" else "Clear")
                                    }
                                }

                                if (!tokenSavedMessage.isNullOrBlank()) {
                                    Text(
                                        text = tokenSavedMessage!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = EmeraldPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (onBack != null) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = if (language == Language.BENGALI) "অ্যাপ আপডেট ও GitHub" else "App Update & GitHub",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("update_tab_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = if (language == Language.BENGALI) "ফিরে যান" else "Back"
                            )
                        }
                    },
                    actions = {
                        if (onToggleLanguage != null) {
                            TextButton(
                                onClick = onToggleLanguage,
                                modifier = Modifier.testTag("update_tab_language_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Language,
                                    contentDescription = "Language",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(language.label, fontWeight = FontWeight.Bold)
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        ) { innerPadding ->
            bodyContent(Modifier.padding(innerPadding))
        }
    } else {
        bodyContent(Modifier)
    }
}

@Composable
private fun DiagnosticKeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatCheckedTime(timeMs: Long): String {
    if (timeMs <= 0L) return "--:--"
    return try {
        SimpleDateFormat("hh:mm:ss a", Locale.getDefault()).format(Date(timeMs))
    } catch (_: Exception) {
        "--:--"
    }
}
