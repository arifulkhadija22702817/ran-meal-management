package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SecurityUpdateWarning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.app.Activity
import android.content.Intent
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.R
import com.example.data.service.ApkLaunchResult
import com.example.data.service.GitHubReleaseInfo
import com.example.data.service.GitHubUpdateService
import com.example.data.service.InstallSessionEvent
import com.example.ui.Language
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NegativeRed
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@Composable
fun ForceUpdateScreen(
    release: GitHubReleaseInfo,
    language: Language,
    isChecking: Boolean,
    onToggleLanguage: () -> Unit,
    onRecheckUpdate: () -> Unit
) {
    // Consume system back button so the mandatory update gate cannot be bypassed
    BackHandler(enabled = true) {}

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    val installEvent by GitHubUpdateService.installEvents.collectAsState()

    var isDownloading by remember(release.tagName) { mutableStateOf(false) }
    var isInstalling by remember(release.tagName) { mutableStateOf(false) }
    var pendingInstallAfterPermission by remember(release.tagName) { mutableStateOf(false) }
    var autoInstallWhenApkReady by remember(release.tagName) { mutableStateOf(false) }
    var downloadedBytes by remember(release.tagName) { mutableLongStateOf(0L) }
    var totalBytes by remember(release.tagName) { mutableLongStateOf(release.apkSizeBytes) }
    var downloadedApk by remember(release.tagName, release.apkDownloadUrl) {
        mutableStateOf(GitHubUpdateService.getDownloadedApkIfReady(context, release))
    }
    var statusMessage by remember(release.tagName) { mutableStateOf<String?>(null) }
    var errorMessage by remember(release.tagName) { mutableStateOf<String?>(null) }
    var needsInstallPermission by remember {
        mutableStateOf(!GitHubUpdateService.canInstallPackages(context))
    }

    LaunchedEffect(installEvent) {
        when (val evt = installEvent) {
            is InstallSessionEvent.PendingUserAction -> {
                GitHubUpdateService.clearInstallEvent()
                isInstalling = false
                try {
                    val launchIntent = Intent(evt.confirmIntent).apply {
                        if (context !is Activity) {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    }
                    context.startActivity(launchIntent)
                    errorMessage = null
                    statusMessage = if (language == Language.BENGALI) {
                        "সিস্টেম ইনস্টলার খোলা হয়েছে। অনুগ্রহ করে Update / Install চাপুন।"
                    } else {
                        "System installer opened. Please tap Update / Install to finish."
                    }
                } catch (e: Exception) {
                    val readyFile = downloadedApk
                    if (readyFile != null && GitHubUpdateService.launchApkInstaller(context, readyFile)) {
                        statusMessage = if (language == Language.BENGALI) {
                            "ইনস্টলার খোলা হয়েছে। অনুগ্রহ করে Update / Install চাপুন।"
                        } else {
                            "Installer opened. Please tap Update / Install to finish."
                        }
                    } else {
                        errorMessage = if (language == Language.BENGALI) {
                            "ইনস্টল প্রম্পট খোলা যায়নি: ${e.localizedMessage ?: "সমস্যা"}"
                        } else {
                            "Could not launch install prompt: ${e.localizedMessage ?: "Error"}"
                        }
                    }
                }
            }
            is InstallSessionEvent.Success -> {
                GitHubUpdateService.clearInstallEvent()
                isInstalling = false
                downloadedApk = null
                errorMessage = null
                onRecheckUpdate()
            }
            is InstallSessionEvent.Failure -> {
                GitHubUpdateService.clearInstallEvent()
                isInstalling = false
                if (evt.isSignatureConflict) {
                    downloadedApk = null
                    statusMessage = null
                    errorMessage = if (language == Language.BENGALI) {
                        "বর্তমান অ্যাপ ও GitHub APK-এর সিগনেচার মিলছে না! পুরনো অ্যাপ Uninstall করে নিচে 'GitHub রিলিজ' থেকে নতুন APK ইনস্টল করুন।"
                    } else {
                        "Signature conflict with installed app! Uninstall the old build and install from 'GitHub Page' below."
                    }
                } else if (evt.isCancelled) {
                    statusMessage = if (language == Language.BENGALI) {
                        "ইনস্টল বাতিল করা হয়েছে। আবার চেষ্টা করতে 'এখনই ইনস্টল করুন' চাপুন।"
                    } else {
                        "Install cancelled. Tap 'Install Downloaded Update' to retry."
                    }
                } else {
                    downloadedApk = null
                    statusMessage = null
                    errorMessage = if (language == Language.BENGALI) {
                        "ইনস্টল ব্যর্থ: ${evt.message}"
                    } else {
                        "Install failed: ${evt.message}"
                    }
                }
            }
            null -> Unit
        }
    }

    val startInstallOrPermission: (File) -> Unit = { apkFile ->
        if (!GitHubUpdateService.canInstallPackages(context)) {
            needsInstallPermission = true
            pendingInstallAfterPermission = true
            errorMessage = null
            statusMessage = if (language == Language.BENGALI) {
                "Settings থেকে 'Allow from this source' চালু করে ব্যাক করলেই ইনস্টল শুরু হবে।"
            } else {
                "Enable 'Allow from this source' in Settings and return to start installing."
            }
            GitHubUpdateService.openUnknownSourcesSettings(context)
        } else {
            needsInstallPermission = false
            pendingInstallAfterPermission = false
            isInstalling = true
            errorMessage = null
            statusMessage = if (language == Language.BENGALI) {
                "আপডেট ইনস্টলার প্রস্তুত হচ্ছে..."
            } else {
                "Preparing update installer..."
            }
            coroutineScope.launch {
                when (val res = GitHubUpdateService.startPackageInstallerSession(context, apkFile, release)) {
                    ApkLaunchResult.SessionStarted -> Unit
                    ApkLaunchResult.OpenedFallbackInstaller -> {
                        isInstalling = false
                        statusMessage = if (language == Language.BENGALI) {
                            "ইনস্টলার খোলা হয়েছে। অনুগ্রহ করে Update / Install চাপুন।"
                        } else {
                            "Installer opened. Please tap Update / Install to finish."
                        }
                    }
                    ApkLaunchResult.SignatureMismatch -> {
                        isInstalling = false
                        downloadedApk = null
                        statusMessage = null
                        errorMessage = if (language == Language.BENGALI) {
                            "বর্তমান অ্যাপ ও GitHub APK-এর সিগনেচার ভিন্ন। পুরনো অ্যাপ Uninstall করে 'GitHub রিলিজ' থেকে নতুন APK ইনস্টল করুন।"
                        } else {
                            "Signature mismatch with installed app. Uninstall once and install from 'GitHub Page' below."
                        }
                    }
                    ApkLaunchResult.InvalidOrStaleApk -> {
                        isInstalling = false
                        downloadedApk = null
                        statusMessage = null
                        errorMessage = if (language == Language.BENGALI) {
                            "পুরনো বা অকার্যকর APK ফাইল সরানো হয়েছে। আবার 'এখনই আপডেট করুন' চাপুন।"
                        } else {
                            "Removed stale/invalid APK file. Tap 'Update Now' again."
                        }
                    }
                    is ApkLaunchResult.Error -> {
                        isInstalling = false
                        downloadedApk = null
                        statusMessage = null
                        errorMessage = if (language == Language.BENGALI) {
                            "ইনস্টলার খোলা যায়নি (${res.message})। নিচে 'GitHub রিলিজ' থেকে ডাউনলোড করুন।"
                        } else {
                            "Could not open installer (${res.message}). Use 'GitHub Page' below."
                        }
                    }
                }
            }
        }
    }

    // Re-check install permission and auto-launch installer when returning from Settings
    DisposableEffect(lifecycleOwner, release.tagName, release.apkDownloadUrl, pendingInstallAfterPermission) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && !isDownloading && !isInstalling) {
                val canInstall = GitHubUpdateService.canInstallPackages(context)
                needsInstallPermission = !canInstall
                val validatedApk = GitHubUpdateService.getDownloadedApkIfReady(context, release)
                downloadedApk = validatedApk
                if (canInstall && validatedApk != null && pendingInstallAfterPermission) {
                    pendingInstallAfterPermission = false
                    startInstallOrPermission(validatedApk)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val startDownloadAndInstall: () -> Unit = {
        val readyFile = GitHubUpdateService.getDownloadedApkIfReady(context, release)
        if (readyFile != null) {
            downloadedApk = readyFile
            startInstallOrPermission(readyFile)
        } else if (release.apkDownloadUrl.isNullOrBlank()) {
            autoInstallWhenApkReady = true
            errorMessage = null
            statusMessage = if (language == Language.BENGALI) {
                "GitHub Actions-এ নতুন APK তৈরি হচ্ছে... তৈরি হওয়া মাত্রই অটো ডাউনলোড শুরু হবে।"
            } else {
                "GitHub Actions is building the new APK... Download will start automatically when ready."
            }
            onRecheckUpdate()
        } else {
            autoInstallWhenApkReady = false
            isDownloading = true
            errorMessage = null
            statusMessage = if (language == Language.BENGALI) {
                "GitHub থেকে নতুন APK ডাউনলোড হচ্ছে..."
            } else {
                "Downloading latest APK from GitHub..."
            }
            coroutineScope.launch {
                val result = GitHubUpdateService.downloadApk(
                    context = context,
                    release = release,
                    onProgress = { dl, total ->
                        downloadedBytes = dl
                        if (total > 0) totalBytes = total
                    }
                )
                isDownloading = false
                result.onSuccess { file ->
                    downloadedApk = file
                    startInstallOrPermission(file)
                }.onFailure { err ->
                    errorMessage = if (language == Language.BENGALI) {
                        "ডাউনলোড ব্যর্থ হয়েছে: ${err.localizedMessage ?: "নেটওয়ার্ক সমস্যা"}"
                    } else {
                        "Download failed: ${err.localizedMessage ?: "Network error"}"
                    }
                    statusMessage = null
                }
            }
        }
    }

    LaunchedEffect(release.tagName, release.apkDownloadUrl, autoInstallWhenApkReady) {
        if (autoInstallWhenApkReady && !release.apkDownloadUrl.isNullOrBlank() && !isDownloading && !isInstalling) {
            startDownloadAndInstall()
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Language Switcher Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onToggleLanguage,
                        modifier = Modifier.testTag("force_update_language_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = "Language",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = language.label,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // App Logo with Notification Badge
                Box(contentAlignment = Alignment.BottomEnd) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(2.dp, AmberSecondary.copy(alpha = 0.7f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier.size(88.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_messmate_logo_1793280490399),
                            contentDescription = "MessMate Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(24.dp))
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(NegativeRed),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "Update Alert",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Mandatory Lock Badge
                Surface(
                    shape = RoundedCornerShape(50),
                    color = NegativeRed.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, NegativeRed.copy(alpha = 0.4f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = NegativeRed,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (language == Language.BENGALI)
                                "আবশ্যিক অ্যাপ আপডেট (অ্যাক্সেস লকড)"
                            else
                                "MANDATORY UPDATE • ACCESS LOCKED",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = NegativeRed
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = if (language == Language.BENGALI)
                        "GitHub-এ নতুন আপডেট পাওয়া গেছে!"
                    else
                        "New GitHub Update Available!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (language == Language.BENGALI)
                        "নতুন কোড ও ফিচার GitHub-এ যুক্ত হয়েছে। সঠিক হিসাব ও নিরাপত্তার জন্য অ্যাপটি আপডেট না করা পর্যন্ত আপনি ব্যবহার করতে পারবেন না।"
                    else
                        "New code has been released on GitHub. To keep calculations consistent and secure, you must update the app before continuing.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Version Comparison Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = if (language == Language.BENGALI) "বর্তমান ভার্সন" else "Current Version",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(20.dp)
                            )

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (language == Language.BENGALI) "নতুন GitHub ভার্সন" else "Latest GitHub",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldPrimary
                                )
                                Text(
                                    text = "${release.tagName}" + if (release.versionCode > 0) " (#${release.versionCode})" else "",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = EmeraldPrimary
                                )
                            }
                        }

                        if (release.apkSizeBytes > 0) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = (if (language == Language.BENGALI) "ফাইল সাইজ: " else "APK Size: ") +
                                    formatBytes(release.apkSizeBytes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (release.releaseNotes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = if (language == Language.BENGALI) "কী কী আপডেট হয়েছে:" else "What's New:",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = release.releaseNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Download Progress Card
                if (isDownloading) {
                    val progress = if (totalBytes > 0) {
                        (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = EmeraldPrimary.copy(alpha = 0.08f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (language == Language.BENGALI) "আপডেট ডাউনলোড হচ্ছে..." else "Downloading Update...",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldPrimary
                                )
                                Text(
                                    text = if (totalBytes > 0) "${(progress * 100).toInt()}%" else formatBytes(downloadedBytes),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldPrimary
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            if (totalBytes > 0) {
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = EmeraldPrimary
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = EmeraldPrimary
                                )
                            }
                            if (totalBytes > 0) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${formatBytes(downloadedBytes)} / ${formatBytes(totalBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }

                if (release.apkDownloadUrl.isNullOrBlank() && !isDownloading) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AmberSecondary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, AmberSecondary.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (language == Language.BENGALI)
                                "GitHub-এ নতুন কোড পুশ হয়েছে! APK বিল্ড সম্পন্ন হলেই 'পুনরায় চেক' চাপলে সরাসরি ইন-অ্যাপ ডাউনলোড চালু হবে।"
                            else
                                "New code was pushed to GitHub! Once the APK build finishes, tap 'Check Again' to download in-app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Unknown Sources Permission Notice
                if (needsInstallPermission && !isDownloading) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AmberSecondary.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, AmberSecondary.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SecurityUpdateWarning,
                                contentDescription = null,
                                tint = AmberSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (language == Language.BENGALI)
                                    "ইনস্টল করার জন্য Settings থেকে 'Allow from this source' অনুমতি অন করতে হবে।"
                                else
                                    "To install updates, allow 'Install unknown apps' for MessMate in Settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                if (!statusMessage.isNullOrBlank() && !isDownloading) {
                    Text(
                        text = statusMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = NegativeRed.copy(alpha = 0.1f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = NegativeRed,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Primary Update CTA Button
                Button(
                    onClick = startDownloadAndInstall,
                    enabled = !isDownloading && !isInstalling,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldPrimary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("force_update_primary_btn")
                ) {
                    if (isDownloading || isInstalling) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Icon(
                            imageVector = if (downloadedApk != null) Icons.Default.InstallMobile else Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            isDownloading -> if (language == Language.BENGALI) "ডাউনলোড হচ্ছে..." else "Downloading..."
                            isInstalling -> if (language == Language.BENGALI) "ইনস্টলার খোলা হচ্ছে..." else "Opening Installer..."
                            downloadedApk != null -> if (language == Language.BENGALI) "এখনই ইনস্টল করুন" else "Install Downloaded Update"
                            release.apkDownloadUrl != null -> if (language == Language.BENGALI) "এখনই আপডেট করুন" else "Update Now (Download & Install)"
                            else -> if (language == Language.BENGALI) {
                                if (autoInstallWhenApkReady) "APK তৈরি হচ্ছে (অপেক্ষা করুন)..." else "আপডেট প্রস্তুত আছে কিনা চেক করুন"
                            } else {
                                if (autoInstallWhenApkReady) "Building APK (Auto-downloading soon)..." else "Check When Build Finishes"
                            }
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }

                if (downloadedApk != null && !isDownloading && !isInstalling) {
                    TextButton(
                        onClick = {
                            GitHubUpdateService.clearDownloadedApks(context)
                            downloadedApk = null
                            errorMessage = null
                            startDownloadAndInstall()
                        },
                        modifier = Modifier.testTag("force_update_redownload_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (language == Language.BENGALI)
                                "ইনস্টল না হলে পুনরায় ডাউনলোড করুন"
                            else
                                "Re-download Update APK",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Secondary Actions Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onRecheckUpdate,
                        enabled = !isChecking && !isDownloading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("force_update_recheck_btn")
                    ) {
                        if (isChecking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (language == Language.BENGALI) "পুনরায় চেক" else "Check Again",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    OutlinedButton(
                        onClick = { GitHubUpdateService.openReleaseInBrowser(context, release.htmlUrl) },
                        enabled = !isDownloading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("force_update_browser_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (language == Language.BENGALI) "GitHub রিলিজ" else "GitHub Page",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun UpdateCheckLoadingScreen(language: Language) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.5.dp, AmberSecondary.copy(alpha = 0.6f)),
                    modifier = Modifier.size(80.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_messmate_logo_1793280490399),
                        contentDescription = "MessMate Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(22.dp))
                    )
                }
                CircularProgressIndicator(
                    color = EmeraldPrimary,
                    modifier = Modifier.size(32.dp),
                    strokeWidth = 3.dp
                )
                Text(
                    text = if (language == Language.BENGALI)
                        "GitHub থেকে নতুন আপডেট যাচাই করা হচ্ছে..."
                    else
                        "Checking GitHub for updates...",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}
