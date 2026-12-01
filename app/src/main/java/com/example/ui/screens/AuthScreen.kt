package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Security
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableLongStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.R
import com.example.data.model.Mess
import com.example.data.service.ApkLaunchResult
import com.example.data.service.GitHubReleaseInfo
import com.example.data.service.GitHubUpdateService
import com.example.data.service.InstallSessionEvent
import com.example.ui.Language
import com.example.ui.theme.NegativeRed
import java.io.File
import java.util.Locale
import com.example.ui.components.AdminPasswordRecoveryDialog
import com.example.ui.components.AdminPasswordVerificationDialog
import com.example.ui.components.InitialAdminClaimDialog
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.EmeraldPrimary
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
fun AuthScreen(
    mess: Mess?,
    language: Language,
    onEnterAsGuest: () -> Unit = {},
    onVerifyAdminPassword: (password: String) -> Boolean = { true },
    onVerifyAdminPasswordAsync: (password: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) -> Unit = { _, s, _ -> s() },
    onClaimInitialAdmin: (initialPassword: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) -> Unit = { _, s, _ -> s() },
    onRecoverAdminPassword: (newPassword: String, onSuccess: () -> Unit, onFailure: (String) -> Unit) -> Unit = { _, s, _ -> s() },
    onChangePassword: (newPass: String) -> Unit = {},
    onResetPasswordWithEmail: (email: String, newPass: String) -> Boolean = { _, _ -> true },
    onMemberAuthSuccess: () -> Unit = {},
    onAdminAuthRequested: () -> Unit = {},
    onAdminAuthSuccess: () -> Unit = {},
    onRequestAdminOtp: (String, (Boolean, String) -> Unit) -> Unit = { _, cb -> cb(true, "") },
    onVerifyAdminOtp: (String, String, () -> Unit, (String) -> Unit) -> Unit = { _, _, s, _ -> s() },
    onAuthSuccess: () -> Unit = onMemberAuthSuccess,
    pendingUpdate: GitHubReleaseInfo? = null,
    onCheckForUpdate: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showInitialAdminDialog by remember { mutableStateOf(false) }
    var showRecoveryDialog by remember { mutableStateOf(false) }
    var adminTargetEmail by remember { mutableStateOf("") }
    var signedInUserEmailForInitialClaim by remember { mutableStateOf("") }

    remember { GitHubUpdateService.consumeJustUpdatedNotice(context) }
    val installEvent by GitHubUpdateService.installEvents.collectAsState()

    var isDownloadingUpdate by remember(pendingUpdate?.tagName) { mutableStateOf(false) }
    var isInstallingUpdate by remember(pendingUpdate?.tagName) { mutableStateOf(false) }
    var pendingInstallAfterPermission by remember(pendingUpdate?.tagName) { mutableStateOf(false) }
    var autoInstallWhenApkReady by remember(pendingUpdate?.tagName) { mutableStateOf(false) }
    var downloadedBytes by remember(pendingUpdate?.tagName) { mutableLongStateOf(0L) }
    var totalBytes by remember(pendingUpdate?.tagName) { mutableLongStateOf(pendingUpdate?.apkSizeBytes ?: 0L) }
    var downloadedApk by remember(pendingUpdate?.tagName, pendingUpdate?.apkDownloadUrl) {
        mutableStateOf(pendingUpdate?.let { GitHubUpdateService.getDownloadedApkIfReady(context, it) })
    }
    var updateStatusMsg by remember(pendingUpdate?.tagName) { mutableStateOf<String?>(null) }

    LaunchedEffect(installEvent) {
        when (val evt = installEvent) {
            is InstallSessionEvent.PendingUserAction -> {
                GitHubUpdateService.clearInstallEvent()
                isInstallingUpdate = false
                try {
                    val launchIntent = android.content.Intent(evt.confirmIntent).apply {
                        if (context !is Activity) {
                            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                    context.startActivity(launchIntent)
                    errorMessage = null
                    updateStatusMsg = if (language == Language.BENGALI) {
                        "সিস্টেম ইনস্টলার খোলা হয়েছে। 'Update / Install' চাপুন — আপডেটের পর লগইন অপশন চালু হবে।"
                    } else {
                        "System installer opened. Tap Update / Install — login unlocks after updating."
                    }
                } catch (e: Exception) {
                    val readyFile = downloadedApk
                    if (readyFile != null && GitHubUpdateService.launchApkInstaller(context, readyFile)) {
                        updateStatusMsg = if (language == Language.BENGALI) {
                            "ইনস্টলার খোলা হয়েছে। Update / Install চাপুন।"
                        } else {
                            "Installer opened. Tap Update / Install."
                        }
                    } else {
                        errorMessage = if (language == Language.BENGALI) {
                            "ইনস্টল প্রম্পট খোলা যায়নি: ${e.localizedMessage ?: "সমস্যা"}"
                        } else {
                            "Could not open install prompt: ${e.localizedMessage ?: "Error"}"
                        }
                    }
                }
            }
            is InstallSessionEvent.Success -> {
                GitHubUpdateService.clearInstallEvent()
                isInstallingUpdate = false
                downloadedApk = null
                errorMessage = null
                updateStatusMsg = if (language == Language.BENGALI) {
                    "আপডেট সম্পন্ন হয়েছে! এখন গুগল দিয়ে লগইন করতে পারেন।"
                } else {
                    "Update complete! You can now sign in with Google."
                }
                onCheckForUpdate()
            }
            is InstallSessionEvent.Failure -> {
                GitHubUpdateService.clearInstallEvent()
                isInstallingUpdate = false
                if (evt.isSignatureConflict) {
                    downloadedApk = null
                    errorMessage = if (language == Language.BENGALI) {
                        "অ্যাপের সিগনেচার মিলছে না! পুরনো অ্যাপ Uninstall করে নিচে 'GitHub রিলিজ' থেকে নতুন APK ইনস্টল করুন — এরপর থেকে অটো আপডেট কাজ করবে।"
                    } else {
                        "App signature mismatch with current install! Uninstall this version once and install from 'GitHub Page' below."
                    }
                    updateStatusMsg = null
                } else if (evt.isCancelled) {
                    updateStatusMsg = if (language == Language.BENGALI) {
                        "ইনস্টল বাতিল করা হয়েছে। আবার চেষ্টা করতে বাটনে চাপুন।"
                    } else {
                        "Install cancelled. Tap the button to try again."
                    }
                } else {
                    downloadedApk = null
                    errorMessage = if (language == Language.BENGALI) {
                        "ইনস্টল ব্যর্থ: ${evt.message}"
                    } else {
                        "Install failed: ${evt.message}"
                    }
                    updateStatusMsg = null
                }
            }
            null -> Unit
        }
    }

    val launchUpdateInstallOrPermission: (File) -> Unit = { apkFile ->
        if (!GitHubUpdateService.canInstallPackages(context)) {
            pendingInstallAfterPermission = true
            errorMessage = null
            updateStatusMsg = if (language == Language.BENGALI) {
                "Settings থেকে 'Allow from this source' অন করে ব্যাক করলেই ইনস্টল শুরু হবে।"
            } else {
                "Enable 'Allow from this source' in Settings and return to start installing."
            }
            GitHubUpdateService.openUnknownSourcesSettings(context)
        } else {
            pendingInstallAfterPermission = false
            isInstallingUpdate = true
            errorMessage = null
            updateStatusMsg = if (language == Language.BENGALI) {
                "আপডেট ইনস্টলার প্রস্তুত হচ্ছে..."
            } else {
                "Preparing update installer..."
            }
            coroutineScope.launch {
                when (val res = GitHubUpdateService.startPackageInstallerSession(context, apkFile, pendingUpdate)) {
                    ApkLaunchResult.SessionStarted -> {
                        // BroadcastReceiver will deliver InstallSessionEvent.PendingUserAction / Success / Failure
                    }
                    ApkLaunchResult.OpenedFallbackInstaller -> {
                        isInstallingUpdate = false
                        updateStatusMsg = if (language == Language.BENGALI) {
                            "ইনস্টলার খোলা হয়েছে। Update / Install চাপুন — আপডেটের পর লগইন চালু হবে।"
                        } else {
                            "Installer opened. Complete the update, then reopen to sign in."
                        }
                    }
                    ApkLaunchResult.SignatureMismatch -> {
                        isInstallingUpdate = false
                        downloadedApk = null
                        updateStatusMsg = null
                        errorMessage = if (language == Language.BENGALI) {
                            "বর্তমান অ্যাপ ও GitHub APK-এর সিগনেচার ভিন্ন। পুরনো অ্যাপ Uninstall করে 'GitHub রিলিজ' থেকে নতুন APK ইনস্টল করুন।"
                        } else {
                            "Downloaded APK signature differs from installed app. Uninstall once and install from 'GitHub Page'."
                        }
                    }
                    ApkLaunchResult.InvalidOrStaleApk -> {
                        isInstallingUpdate = false
                        downloadedApk = null
                        updateStatusMsg = null
                        errorMessage = if (language == Language.BENGALI) {
                            "পুরনো বা অকার্যকর APK ফাইল সরানো হয়েছে। আবার 'Update Now' চাপুন।"
                        } else {
                            "Cleared stale/invalid APK file. Please tap 'Update Now' again."
                        }
                    }
                    is ApkLaunchResult.Error -> {
                        isInstallingUpdate = false
                        downloadedApk = null
                        updateStatusMsg = null
                        errorMessage = if (language == Language.BENGALI) {
                            "ইনস্টলার খোলা যায়নি (${res.message})। 'GitHub রিলিজ' থেকে ডাউনলোড করুন।"
                        } else {
                            "Could not open installer (${res.message}). Please use 'GitHub Page'."
                        }
                    }
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner, pendingUpdate?.tagName, pendingUpdate?.apkDownloadUrl, pendingInstallAfterPermission) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && !isDownloadingUpdate && !isInstallingUpdate) {
                val validatedApk = pendingUpdate?.let { GitHubUpdateService.getDownloadedApkIfReady(context, it) }
                downloadedApk = validatedApk
                if (validatedApk != null && GitHubUpdateService.canInstallPackages(context)) {
                    if (pendingInstallAfterPermission) {
                        pendingInstallAfterPermission = false
                        launchUpdateInstallOrPermission(validatedApk)
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val startPendingUpdateNow: (GitHubReleaseInfo) -> Unit = { release ->
        errorMessage = null
        val ready = GitHubUpdateService.getDownloadedApkIfReady(context, release)
        if (ready != null) {
            downloadedApk = ready
            launchUpdateInstallOrPermission(ready)
        } else if (release.apkDownloadUrl.isNullOrBlank()) {
            autoInstallWhenApkReady = true
            updateStatusMsg = if (language == Language.BENGALI) {
                "GitHub Actions-এ নতুন APK তৈরি হচ্ছে... তৈরি হওয়া মাত্রই অটো ডাউনলোড ও ইনস্টল শুরু হবে!"
            } else {
                "GitHub Actions is building the new APK... Download & install will start automatically once ready!"
            }
            onCheckForUpdate()
        } else {
            autoInstallWhenApkReady = false
            isDownloadingUpdate = true
            updateStatusMsg = if (language == Language.BENGALI) {
                "GitHub থেকে নতুন আপডেট ডাউনলোড হচ্ছে..."
            } else {
                "Downloading new update from GitHub..."
            }
            coroutineScope.launch {
                val res = GitHubUpdateService.downloadApk(
                    context = context,
                    release = release,
                    onProgress = { dl, total ->
                        downloadedBytes = dl
                        if (total > 0) totalBytes = total
                    }
                )
                isDownloadingUpdate = false
                res.onSuccess { file ->
                    downloadedApk = file
                    launchUpdateInstallOrPermission(file)
                }.onFailure { err ->
                    errorMessage = if (language == Language.BENGALI) {
                        "ডাউনলোড ব্যর্থ: ${err.localizedMessage ?: "নেটওয়ার্ক সমস্যা"}"
                    } else {
                        "Download failed: ${err.localizedMessage ?: "Network error"}"
                    }
                    updateStatusMsg = null
                }
            }
        }
    }

    LaunchedEffect(pendingUpdate?.tagName, pendingUpdate?.apkDownloadUrl, autoInstallWhenApkReady) {
        val currentPending = pendingUpdate
        if (autoInstallWhenApkReady &&
            currentPending != null &&
            !currentPending.apkDownloadUrl.isNullOrBlank() &&
            !isDownloadingUpdate &&
            !isInstallingUpdate
        ) {
            startPendingUpdateNow(currentPending)
        }
    }

    val managerEmail = mess?.managerEmail?.trim()?.lowercase() ?: ""
    val hasAdminConfigured = managerEmail.isNotBlank() &&
            !mess?.adminPassword.isNullOrBlank() &&
            !managerEmail.contains("placeholder")

    // Initial Admin Claim Dialog (When no admin exists yet in Firebase)
    if (showInitialAdminDialog && signedInUserEmailForInitialClaim.isNotBlank()) {
        InitialAdminClaimDialog(
            userEmail = signedInUserEmailForInitialClaim,
            language = language,
            onDismiss = {
                showInitialAdminDialog = false
                onMemberAuthSuccess()
            },
            onClaimAdmin = { initialPassword, onSuccess, onFailure ->
                onClaimInitialAdmin(initialPassword, onSuccess, onFailure)
            },
            onSuccess = {
                showInitialAdminDialog = false
                onAdminAuthSuccess()
            }
        )
    }

    // Admin Password Dialog (For verified admin Gmail)
    if (showPasswordDialog) {
        AdminPasswordVerificationDialog(
            targetEmail = adminTargetEmail,
            language = language,
            onDismiss = {
                showPasswordDialog = false
                // "onnothay user access pabe" -> If dismissed/cancelled, enter as regular member
                onMemberAuthSuccess()
            },
            onVerifyPassword = { password, onSuccess, onFailure ->
                onVerifyAdminPasswordAsync(password, onSuccess, onFailure)
            },
            onSuccess = {
                showPasswordDialog = false
                onAdminAuthSuccess()
            },
            onForgotPassword = {
                showPasswordDialog = false
                showRecoveryDialog = true
            }
        )
    }

    // Professional Admin Password Recovery Dialog (Forgot Password)
    if (showRecoveryDialog) {
        AdminPasswordRecoveryDialog(
            targetEmail = managerEmail.ifBlank { adminTargetEmail },
            language = language,
            onDismiss = {
                showRecoveryDialog = false
                onMemberAuthSuccess()
            },
            onRequestOtp = { email, onResult ->
                onRequestAdminOtp(email, onResult)
            },
            onVerifyOtp = { code, email, onSuccess, onFailure ->
                onVerifyAdminOtp(code, email, onSuccess, onFailure)
            },
            onRecoverPassword = { newPassword, onSuccess, onFailure ->
                onRecoverAdminPassword(newPassword, onSuccess, onFailure)
            },
            onSuccess = {
                showRecoveryDialog = false
                onAdminAuthSuccess()
            }
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // App Logo
            Surface(
                modifier = Modifier
                    .size(92.dp)
                    .testTag("auth_app_logo"),
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.5.dp, AmberSecondary.copy(alpha = 0.7f)),
                tonalElevation = 4.dp
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_messmate_logo_1793280490399),
                    contentDescription = "Meal Management Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(26.dp))
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Meal Management",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (language == Language.BENGALI)
                    "মেস মিল ও হিসাব ব্যবস্থাপনা"
                else
                    "Mess Meal & Expense Management",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))

            // App Version shown only above the Login / Update Now button
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(
                    text = if (language == Language.BENGALI)
                        "ভার্সন: v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE})"
                    else
                        "Version: v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .testTag("auth_version_label")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (errorMessage != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 440.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = errorMessage!!,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                        if (pendingUpdate != null) {
                            OutlinedButton(
                                onClick = { GitHubUpdateService.openReleaseInBrowser(context, pendingUpdate.htmlUrl) },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (language == Language.BENGALI) "GitHub থেকে ডাউনলোড" else "Download from GitHub",
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (pendingUpdate != null) {
                    // Login button transforms cleanly into "Update Now" until updated
                    Card(
                        onClick = { startPendingUpdateNow(pendingUpdate) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_update_now_btn"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = NegativeRed
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp, pressedElevation = 1.dp),
                        enabled = !isDownloadingUpdate && !isInstallingUpdate
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isDownloadingUpdate || isInstallingUpdate || (autoInstallWhenApkReady && pendingUpdate.apkDownloadUrl.isNullOrBlank())) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.5.dp,
                                        color = Color.White
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.SystemUpdate,
                                        contentDescription = "Update Now",
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        isDownloadingUpdate -> if (language == Language.BENGALI) "আপডেট ডাউনলোড হচ্ছে..." else "Downloading..."
                                        isInstallingUpdate -> if (language == Language.BENGALI) "ইনস্টল হচ্ছে..." else "Installing..."
                                        else -> "Update Now"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = if (isDownloadingUpdate && totalBytes > 0) {
                                        "${((downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) * 100).toInt()}% (${formatAuthBytes(downloadedBytes)} / ${formatAuthBytes(totalBytes)})"
                                    } else if (autoInstallWhenApkReady && pendingUpdate.apkDownloadUrl.isNullOrBlank()) {
                                        if (language == Language.BENGALI) "নতুন আপডেট তৈরি হচ্ছে, অটো ইনস্টল হবে..." else "Preparing update, installing automatically..."
                                    } else {
                                        if (language == Language.BENGALI) "আপডেট করার পর লগইন অপশন চালু হবে" else "Login unlocks right after updating"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    if (isDownloadingUpdate) {
                        val progress = if (totalBytes > 0) {
                            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        if (totalBytes > 0) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = EmeraldPrimary
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = EmeraldPrimary
                            )
                        }
                    }

                    if (!updateStatusMsg.isNullOrBlank()) {
                        Text(
                            text = updateStatusMsg!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    // PRIMARY SIGN-IN BUTTON: "গুগল দিয়ে প্রবেশ করুন" (Shown automatically when up to date)
                    Card(
                        onClick = {
                            isLoading = true
                            errorMessage = null
                            performGoogleSignIn(
                                context = context,
                                credentialManager = credentialManager,
                                coroutineScope = coroutineScope,
                                onSuccess = {
                                    isLoading = false
                                    onMemberAuthSuccess()
                                },
                                onError = { err ->
                                    isLoading = false
                                    errorMessage = err
                                },
                                onCancelled = {
                                    isLoading = false
                                }
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("google_signin_btn"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = EmeraldPrimary
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp, pressedElevation = 1.dp),
                        enabled = !isLoading
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(24.dp),
                                        strokeWidth = 2.5.dp,
                                        color = Color.White
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Group,
                                        contentDescription = "Sign In",
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (language == Language.BENGALI)
                                        "গুগল দিয়ে প্রবেশ করুন"
                                    else
                                        "Sign In with Google",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = if (language == Language.BENGALI)
                                        "মেস মিল ও খরচের হিসাব দেখতে প্রবেশ করুন"
                                    else
                                        "Sign in to view meals and expenses",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

fun performGoogleSignIn(
    context: Context,
    credentialManager: CredentialManager,
    coroutineScope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
    onCancelled: () -> Unit
) {
    if (com.google.firebase.FirebaseApp.getApps(context).isEmpty()) {
        onError("Firebase config (google-services.json) is missing in this build.")
        return
    }
    val clientId = try {
        val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
        if (resId != 0) context.getString(resId) else ""
    } catch (e: Exception) {
        ""
    }
    if (clientId.isBlank()) {
        onError("Google Sign-In configuration missing: default_web_client_id")
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()

    coroutineScope.launch {
        try {
            val result = credentialManager.getCredential(context as Activity, request)
            val credential = result.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authCredential = GoogleAuthProvider.getCredential(googleIdToken, null)
                Firebase.auth.signInWithCredential(authCredential).await()
                onSuccess()
            } else {
                onError("Unexpected credential type")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled: ${e.message}")
            onCancelled()
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onError(e.localizedMessage ?: "Sign-in failed")
        }
    }
}

fun performSignOut(
    context: Context,
    credentialManager: CredentialManager,
    coroutineScope: CoroutineScope,
    onSignedOut: () -> Unit
) {
    if (com.google.firebase.FirebaseApp.getApps(context).isNotEmpty()) {
        try {
            Firebase.auth.signOut()
        } catch (_: Exception) {
        }
    }
    coroutineScope.launch {
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
            Log.e("Auth", "Clear credentials failed", e)
        } finally {
            onSignedOut()
        }
    }
}

private fun formatAuthBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}
