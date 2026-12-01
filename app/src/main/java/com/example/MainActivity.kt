package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.components.Admin3TierSecurityDialog
import com.example.ui.components.AdminOtpDialog
import com.example.ui.components.AdminPasswordVerificationDialog
import com.example.ui.components.InitialAdminClaimDialog
import com.example.ui.theme.AmberSecondary
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.repository.MessRepository
import com.example.data.service.GitHubLiveDiagnostics
import com.example.data.service.GitHubReleaseInfo
import com.example.data.service.GitHubUpdateService
import com.example.data.service.UpdateCheckResult
import com.example.ui.Language
import com.example.ui.MessViewModel
import com.example.ui.components.AdminDirectLoginDialog
import com.example.ui.components.MessTopBar
import com.example.ui.components.NavigationTabRow
import com.example.ui.screens.AdminAuditScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BazaarScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ForceUpdateScreen
import com.example.ui.screens.GitHubUpdateTabScreen
import com.example.ui.screens.JomaTkScreen
import com.example.ui.screens.MealSheetScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.RiceStockScreen
import com.example.ui.screens.UpdateCheckLoadingScreen
import com.example.ui.screens.UtilitiesScreen
import com.example.ui.screens.performSignOut
import com.example.ui.theme.MessMateTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MessMateTheme {
                AppRoot()
            }
        }
    }
}

@Composable
fun AppRoot() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val appContext = context.applicationContext
    val viewModelStoreOwner = androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner.current
    val viewModel = remember(viewModelStoreOwner) {
        val repo = MessRepository.create(appContext)
        if (viewModelStoreOwner != null) {
            androidx.lifecycle.ViewModelProvider(
                viewModelStoreOwner,
                object : androidx.lifecycle.ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                        return MessViewModel(repo) as T
                    }
                }
            )[MessViewModel::class.java]
        } else {
            MessViewModel(repo)
        }
    }

    val isFirebaseReady = remember(appContext) {
        com.google.firebase.FirebaseApp.getApps(appContext).isNotEmpty()
    }
    var currentUser by remember {
        mutableStateOf(
            if (isFirebaseReady) try { Firebase.auth.currentUser } catch (_: Exception) { null } else null
        )
    }
    val isGuest by viewModel.isGuestUser.collectAsState()
    val isAdminAuth by viewModel.isAdminAuthenticated.collectAsState()
    val mess by viewModel.messState.collectAsState()
    val language by viewModel.currentLanguage.collectAsState()
    var showAdmin3TierDialog by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    var requiredUpdate by remember {
        mutableStateOf<GitHubReleaseInfo?>(GitHubUpdateService.getCachedRequiredUpdate(appContext))
    }
    var isInitialUpdateCheckDone by remember { mutableStateOf(requiredUpdate != null) }
    var isManualUpdateChecking by remember { mutableStateOf(false) }
    var manualUpdateNotice by remember { mutableStateOf<String?>(null) }
    var liveDiagnostics by remember { mutableStateOf<GitHubLiveDiagnostics?>(null) }
    var preAuthTabIndex by remember { mutableIntStateOf(0) }
    var pendingCommitNotification by remember { mutableStateOf<Pair<String, String>?>(null) }
    var dismissedCommitSha by remember { mutableStateOf<String?>(null) }

    val runUpdateCheck: (Boolean) -> Unit = { manual ->
        coroutineScope.launch {
            if (manual) {
                isManualUpdateChecking = true
                manualUpdateNotice = null
            }
            val (res, diag) = GitHubUpdateService.fetchLiveDiagnostics(appContext)
            liveDiagnostics = diag
            when (res) {
                is UpdateCheckResult.UpdateRequired -> {
                    requiredUpdate = res.release
                    pendingCommitNotification = null
                    manualUpdateNotice = null
                }
                is UpdateCheckResult.NoReleasePublishedYet -> {
                    requiredUpdate = null
                    if (res.shortCommitSha != dismissedCommitSha) {
                        pendingCommitNotification = Pair(res.shortCommitSha, res.commitMessage)
                    }
                    if (manual) {
                        val msg = if (language == Language.BENGALI)
                            "GitHub-এ নতুন কোড (${res.shortCommitSha}) আছে, কিন্তু এখনো APK Release পাবলিশ হয়নি। GitHub Actions ট্যাবে বিল্ড চলছে বা ব্যর্থ হয়েছে কিনা দেখুন।"
                        else
                            "New commit (${res.shortCommitSha}) found on GitHub, but no APK Release is published yet. Check GitHub Actions."
                        manualUpdateNotice = msg
                        viewModel.showMessage(msg)
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    requiredUpdate = null
                    if (manual) {
                        val msg = if (language == Language.BENGALI)
                            "অ্যাপটি সর্বশেষ ভার্সনে আছে (v${BuildConfig.VERSION_NAME}, GitHub: v${res.latestVersionName})।"
                        else
                            "App is up to date (v${BuildConfig.VERSION_NAME}, GitHub: v${res.latestVersionName})."
                        manualUpdateNotice = msg
                        viewModel.showMessage(msg)
                    }
                }
                is UpdateCheckResult.CheckFailed -> {
                    // Preserve any cached mandatory update lock if already detected
                    requiredUpdate = GitHubUpdateService.getCachedRequiredUpdate(appContext)
                    if (manual && requiredUpdate == null) {
                        val msg = if (res.isRepoPrivateOrMissing) {
                            if (language == Language.BENGALI)
                                "GitHub রিপোজিটরি (404) পাওয়া যায়নি। Private repo হলে 'অ্যাপ আপডেট' ট্যাবে Token দিন অথবা repo Public করুন।"
                            else
                                "GitHub repo returned 404 (Private or unreachable). Add a token in the App Update tab or make the repo Public."
                        } else {
                            if (language == Language.BENGALI)
                                "GitHub থেকে আপডেট যাচাই করা যায়নি: ${res.message}"
                            else
                                "Could not check GitHub updates: ${res.message}"
                        }
                        manualUpdateNotice = msg
                        viewModel.showMessage(msg)
                    }
                }
            }
            isInitialUpdateCheckDone = true
            isManualUpdateChecking = false
        }
    }

    // Check GitHub for updates every time app starts or returns to foreground
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                runUpdateCheck(false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Periodic foreground check every 15 seconds (10s while waiting for a newly pushed APK to finish building)
    LaunchedEffect(requiredUpdate?.apkDownloadUrl) {
        while (true) {
            val interval = if (requiredUpdate != null && requiredUpdate?.apkDownloadUrl == null) 10_000L else 15_000L
            delay(interval)
            runUpdateCheck(false)
        }
    }

    DisposableEffect(isFirebaseReady) {
        if (!isFirebaseReady) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
            }
            Firebase.auth.addAuthStateListener(listener)
            onDispose {
                Firebase.auth.removeAuthStateListener(listener)
            }
        }
    }

    val canEnterMainApp = currentUser != null

    LaunchedEffect(currentUser?.uid, requiredUpdate) {
        if (currentUser != null && requiredUpdate == null) {
            viewModel.syncUserProfile()
        }
    }

    if (requiredUpdate != null && canEnterMainApp) {
        ForceUpdateScreen(
            release = requiredUpdate!!,
            language = language,
            isChecking = isManualUpdateChecking,
            onToggleLanguage = { viewModel.toggleLanguage() },
            onRecheckUpdate = { runUpdateCheck(true) }
        )
    } else if (!isInitialUpdateCheckDone) {
        UpdateCheckLoadingScreen(language = language)
    } else if (canEnterMainApp) {
        MainAppContent(
            viewModel = viewModel,
            showAdmin3TierDialogInitial = showAdmin3TierDialog,
            onDismissAdminDialog = { showAdmin3TierDialog = false },
            onRequestAdminDialog = { showAdmin3TierDialog = true },
            onSignedOut = {
                showAdmin3TierDialog = false
                viewModel.signOutAdmin()
                currentUser = null
                performSignOut(context, credentialManager, coroutineScope) {}
            },
            liveDiagnostics = liveDiagnostics,
            isCheckingUpdate = isManualUpdateChecking,
            onCheckForUpdate = { runUpdateCheck(true) },
            onTriggerForceUpdateGate = { release -> requiredUpdate = release }
        )
    } else {
        BackHandler(enabled = preAuthTabIndex == 1) {
            preAuthTabIndex = 0
        }
        val hasPreAuthUpdateNotice = requiredUpdate != null ||
            liveDiagnostics?.isUpdateRequired == true ||
            (liveDiagnostics?.latestCommit != null && liveDiagnostics?.latestRelease == null)
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Meal Management",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = { viewModel.toggleLanguage() },
                            modifier = Modifier.testTag("preauth_language_btn")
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
                    TabRow(
                        selectedTabIndex = preAuthTabIndex,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Tab(
                            selected = preAuthTabIndex == 0,
                            onClick = { preAuthTabIndex = 0 },
                            modifier = Modifier.testTag("preauth_tab_signin"),
                            text = {
                                Text(
                                    text = if (language == Language.BENGALI) "প্রবেশ / লগইন" else "Sign In",
                                    fontWeight = if (preAuthTabIndex == 0) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        )
                        Tab(
                            selected = preAuthTabIndex == 1,
                            onClick = {
                                preAuthTabIndex = 1
                                runUpdateCheck(true)
                            },
                            modifier = Modifier.testTag("preauth_tab_update"),
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (language == Language.BENGALI) "অ্যাপ আপডেট" else "App Update",
                                        fontWeight = if (preAuthTabIndex == 1) FontWeight.Bold else FontWeight.Normal
                                    )
                                    if (hasPreAuthUpdateNotice) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .background(
                                                    color = MaterialTheme.colorScheme.error,
                                                    shape = CircleShape
                                                )
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (preAuthTabIndex == 0) {
                    AuthScreen(
                        mess = mess,
                        language = language,
                        onEnterAsGuest = {
                            viewModel.enterAsGuest()
                        },
                        onMemberAuthSuccess = {
                            showAdmin3TierDialog = false
                            currentUser = if (isFirebaseReady) Firebase.auth.currentUser else null
                            viewModel.setAdminAuthenticated(false)
                            viewModel.syncUserProfile()
                        },
                        onAdminAuthRequested = {
                            showAdmin3TierDialog = true
                            currentUser = if (isFirebaseReady) Firebase.auth.currentUser else null
                            viewModel.syncUserProfile()
                        },
                        onAdminAuthSuccess = {
                            showAdmin3TierDialog = false
                            viewModel.setAdminAuthenticated(true)
                            currentUser = if (isFirebaseReady) Firebase.auth.currentUser else null
                            viewModel.syncUserProfile()
                        },
                        onClaimInitialAdmin = { password, onSuccess, onFailure ->
                            viewModel.claimInitialAdmin(password, onSuccess, onFailure)
                        },
                        onRecoverAdminPassword = { newPassword, onSuccess, onFailure ->
                            viewModel.recoverAdminPassword(newPassword, onSuccess, onFailure)
                        },
                        onVerifyAdminPasswordAsync = { password, onSuccess, onFailure ->
                            viewModel.verifyAdminPassword(password, onSuccess, onFailure)
                        },
                        onRequestAdminOtp = { email, onResult ->
                            viewModel.requestAdminOtp(email, onResult)
                        },
                        onVerifyAdminOtp = { code, email, onSuccess, onFailure ->
                            viewModel.verifyAdminOtp(code, email, onSuccess, onFailure)
                        },
                        isCheckingUpdate = isManualUpdateChecking,
                        updateCheckNotice = manualUpdateNotice,
                        liveDiagnostics = liveDiagnostics,
                        pendingUpdate = requiredUpdate,
                        onCheckForUpdate = { runUpdateCheck(true) },
                        onOpenUpdateTab = {
                            preAuthTabIndex = 1
                            runUpdateCheck(true)
                        }
                    )
                } else {
                    GitHubUpdateTabScreen(
                        language = language,
                        diagnostics = liveDiagnostics,
                        isChecking = isManualUpdateChecking,
                        onRefreshCheck = { runUpdateCheck(true) },
                        onTriggerForceUpdateGate = { release -> requiredUpdate = release }
                    )
                }
            }
        }
    }

    val activeCommitNotice = pendingCommitNotification
    if (requiredUpdate == null && activeCommitNotice != null) {
        AlertDialog(
            onDismissRequest = {
                dismissedCommitSha = activeCommitNotice.first
                pendingCommitNotification = null
            },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = AmberSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (language == Language.BENGALI)
                            "GitHub-এ নতুন কোড Push হয়েছে!"
                        else
                            "New GitHub Push Detected!",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                Text(
                    text = if (language == Language.BENGALI)
                        "Commit (${activeCommitNotice.first}): ${activeCommitNotice.second.ifBlank { "নতুন আপডেট" }}\n\nGitHub Actions থেকে APK Release তৈরি সম্পন্ন হলেই অ্যাপ অ্যাক্সেস লক হয়ে অটো আপডেট চাইবে। এখনই 'অ্যাপ আপডেট' ট্যাবে লাইভ স্ট্যাটাস দেখতে পারেন।"
                    else
                        "Commit (${activeCommitNotice.first}): ${activeCommitNotice.second.ifBlank { "New update" }}\n\nOnce GitHub Actions finishes publishing the APK Release, the app will lock until updated. You can inspect live status in the App Update tab."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        dismissedCommitSha = activeCommitNotice.first
                        pendingCommitNotification = null
                        if (!canEnterMainApp) {
                            preAuthTabIndex = 1
                        }
                        runUpdateCheck(true)
                    }
                ) {
                    Text(
                        text = if (language == Language.BENGALI) "আপডেট স্ট্যাটাস দেখুন" else "Check Update Status",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        dismissedCommitSha = activeCommitNotice.first
                        pendingCommitNotification = null
                    }
                ) {
                    Text(text = if (language == Language.BENGALI) "পরে" else "Later")
                }
            }
        )
    }
}

@Composable
fun MainAppContent(
    viewModel: MessViewModel,
    showAdmin3TierDialogInitial: Boolean = false,
    onDismissAdminDialog: () -> Unit = {},
    onRequestAdminDialog: () -> Unit = {},
    onSignedOut: () -> Unit,
    liveDiagnostics: GitHubLiveDiagnostics? = null,
    isCheckingUpdate: Boolean = false,
    onCheckForUpdate: () -> Unit = {},
    onTriggerForceUpdateGate: (GitHubReleaseInfo) -> Unit = {}
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showRecoveryDialog by remember { mutableStateOf(false) }
    var showSignOutConfirmDialog by remember { mutableStateOf(false) }

    val mess by viewModel.messState.collectAsState()
    val members by viewModel.membersState.collectAsState()
    val dailyMeals by viewModel.dailyMealsState.collectAsState()
    val expenses by viewModel.expensesState.collectAsState()
    val utilities by viewModel.utilitiesState.collectAsState()
    val auditLogs by viewModel.auditLogsState.collectAsState()
    val adminHistory by viewModel.adminHistoryState.collectAsState()
    val loans by viewModel.loansState.collectAsState()
    val summary by viewModel.summaryState.collectAsState()
    val backups by viewModel.backupsState.collectAsState()
    val depositHistories by viewModel.depositHistoriesState.collectAsState()
    val notices by viewModel.noticesState.collectAsState()
    val bazaarDuties by viewModel.bazaarDutiesState.collectAsState()

    val currentMonth by viewModel.currentMonth.collectAsState()
    val selectedDate by viewModel.selectedDate.collectAsState()
    val language by viewModel.currentLanguage.collectAsState()
    val userMessage by viewModel.userMessage.collectAsState()

    val isAdmin by viewModel.isUserAdminFlow.collectAsState()
    val copiedMealDates by viewModel.copiedMealDates.collectAsState()
    val available45Dates = remember(selectedDate) { viewModel.getAvailable45Dates() }

    var previousIsAdmin by remember { mutableStateOf(isAdmin) }
    LaunchedEffect(isAdmin) {
        if (previousIsAdmin != isAdmin) {
            if (!isAdmin) {
                when (selectedTabIndex) {
                    8 -> selectedTabIndex = 6
                    6, 7 -> selectedTabIndex = 0
                }
            } else {
                if (selectedTabIndex == 6) {
                    selectedTabIndex = 8
                }
            }
            previousIsAdmin = isAdmin
        }
    }

    val mainContext = LocalContext.current
    val currentAuthUser = try {
        if (com.google.firebase.FirebaseApp.getApps(mainContext).isNotEmpty()) Firebase.auth.currentUser else null
    } catch (_: Exception) {
        null
    }
    val currentEmail = currentAuthUser?.email?.trim()?.lowercase() ?: ""
    val managerEmail = mess?.managerEmail?.trim()?.lowercase() ?: ""

    val hasManagerEmail = managerEmail.isNotBlank() && !managerEmail.contains("placeholder")
    val hasAdminConfigured = hasManagerEmail && !mess?.adminPassword.isNullOrBlank()

    // Exactly 1 registered admin Gmail:
    val isRegisteredManager = currentEmail.isNotBlank() && (
            (hasManagerEmail && currentEmail.equals(managerEmail, ignoreCase = true)) ||
            (mess?.managerUid?.isNotBlank() == true && mess?.managerUid == currentAuthUser?.uid)
    )

    // If no admin Gmail is configured in the mess yet, the first user to set admin password becomes admin
    val canClaimFirstAdmin = !hasManagerEmail && currentEmail.isNotBlank()

    LaunchedEffect(showAdmin3TierDialogInitial) {
        if (showAdmin3TierDialogInitial && isRegisteredManager) {
            showPasswordDialog = true
        }
    }

    val requestAdminUnlock = {
        showPasswordDialog = true
        onRequestAdminDialog()
    }

    if (showPasswordDialog) {
        if (!hasAdminConfigured) {
            if (!hasManagerEmail || isRegisteredManager) {
                // Rule 1: No admin exists yet (or handover target needs to create password) -> Create initial password
                InitialAdminClaimDialog(
                    userEmail = currentEmail,
                    language = language,
                    onDismiss = {
                        showPasswordDialog = false
                        onDismissAdminDialog()
                    },
                    onClaimAdmin = { initialPassword, onSuccess, onFailure ->
                        viewModel.claimInitialAdmin(initialPassword, onSuccess, onFailure)
                    },
                    onSuccess = {
                        showPasswordDialog = false
                        onDismissAdminDialog()
                        viewModel.setAdminAuthenticated(true)
                    }
                )
            } else {
                showPasswordDialog = false
                onDismissAdminDialog()
            }
        } else {
            AdminDirectLoginDialog(
                initialEmail = currentAuthUser?.email ?: "",
                currentConfiguredEmail = managerEmail,
                language = language,
                onDismiss = {
                    showPasswordDialog = false
                    onDismissAdminDialog()
                },
                onVerifyAdminCredentials = { email, password, onSuccess, onFailure ->
                    viewModel.verifyAdminCredentials(email, password, onSuccess, onFailure)
                },
                onSuccess = {
                    showPasswordDialog = false
                    onDismissAdminDialog()
                    viewModel.setAdminAuthenticated(true)
                },
                onForgotPassword = {
                    showPasswordDialog = false
                    showRecoveryDialog = true
                }
            )
        }
    }

    if (showRecoveryDialog) {
        val recoveryTargetEmail = if (hasManagerEmail) managerEmail else ""
        com.example.ui.components.AdminPasswordRecoveryDialog(
            targetEmail = recoveryTargetEmail,
            language = language,
            onDismiss = {
                showRecoveryDialog = false
                onDismissAdminDialog()
            },
            onRequestOtp = { email, onResult ->
                viewModel.requestAdminOtp(email, onResult)
            },
            onVerifyOtp = { code, email, onSuccess, onFailure ->
                viewModel.verifyAdminOtp(code, email, onSuccess, onFailure)
            },
            onRecoverPassword = { newPassword, onSuccess, onFailure ->
                viewModel.recoverAdminPassword(newPassword, onSuccess, onFailure)
            },
            onSuccess = {
                showRecoveryDialog = false
                onDismissAdminDialog()
                viewModel.setAdminAuthenticated(true)
            }
        )
    }

    if (showSignOutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirmDialog = false },
            title = {
                Text(
                    text = if (language == Language.BENGALI) "লগআউট নিশ্চিত করুন" else "Confirm Logout",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (isAdmin) {
                        if (language == Language.BENGALI)
                            "আপনি বর্তমানে অ্যাডমিন হিসেবে লগইন আছেন। আপনি কি নিশ্চিতভাবে লগআউট করতে চান? কনফার্ম না করা পর্যন্ত আপনি লগইন অবস্থায় থাকবেন।"
                        else
                            "You are currently signed in as Admin. Are you sure you want to log out? You will remain logged in until you confirm."
                    } else {
                        if (language == Language.BENGALI)
                            "আপনি কি নিশ্চিতভাবে আপনার অ্যাকাউন্ট থেকে লগআউট করতে চান? কনফার্ম না করা পর্যন্ত আপনি লগইন অবস্থায় থাকবেন।"
                        else
                            "Are you sure you want to log out? You will stay signed in until you confirm."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirmDialog = false
                        onSignedOut()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFDC2626),
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = if (language == Language.BENGALI) "লগআউট নিশ্চিত" else "Confirm Logout",
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isAdmin) {
                        TextButton(
                            onClick = {
                                showSignOutConfirmDialog = false
                                viewModel.setAdminAuthenticated(false)
                            }
                        ) {
                            Text(if (language == Language.BENGALI) "শুধু অ্যাডমিন লক" else "Lock Admin")
                        }
                    }
                    TextButton(onClick = { showSignOutConfirmDialog = false }) {
                        Text(if (language == Language.BENGALI) "বাতিল" else "Cancel")
                    }
                }
            }
        )
    }

    LaunchedEffect(userMessage) {
        userMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            MessTopBar(
                mess = mess,
                isAdmin = isAdmin,
                language = language,
                currentMonth = currentMonth,
                userEmail = currentAuthUser?.email,
                userPhotoUrl = currentAuthUser?.photoUrl?.toString(),
                onToggleLanguage = { viewModel.toggleLanguage() },
                onSignOut = { showSignOutConfirmDialog = true },
                // Rule 7: Admin access is completely HIDDEN from general users.
                // Only shown if current user's Gmail matches registered managerEmail OR if mess has no admin yet.
                onSwitchToAdmin = if (!isAdmin && (isRegisteredManager || canClaimFirstAdmin)) {
                    { requestAdminUnlock() }
                } else null,
                onCheckForUpdate = onCheckForUpdate
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Helper Banner for Manager who hasn't unlocked admin yet
            if (!isAdmin && isRegisteredManager) {
                Surface(
                    color = AmberSecondary.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = AmberSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (language == Language.BENGALI)
                                    "অ্যাডমিন পাসওয়ার্ড দিয়ে আনলক করুন"
                                else
                                    "Unlock with your admin password",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        TextButton(
                            onClick = { requestAdminUnlock() }
                        ) {
                            Text(
                                text = if (language == Language.BENGALI) "আনলক করুন" else "Unlock",
                                fontWeight = FontWeight.Bold,
                                color = AmberSecondary
                            )
                        }
                    }
                }
            }


            val hasPendingUpdate = liveDiagnostics?.isUpdateRequired == true ||
                (liveDiagnostics?.latestCommit != null && liveDiagnostics.latestRelease == null)
            val updateTabIndex = if (isAdmin) 8 else 6

            NavigationTabRow(
                selectedTabIndex = selectedTabIndex,
                onTabSelected = { selectedTabIndex = it },
                language = language,
                isAdmin = isAdmin,
                hasPendingUpdate = hasPendingUpdate
            )

            if (hasPendingUpdate && selectedTabIndex != updateTabIndex && liveDiagnostics?.latestCommit != null) {
                Surface(
                    color = AmberSecondary.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AmberSecondary.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .clickable { selectedTabIndex = updateTabIndex }
                        .testTag("main_push_notice_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = AmberSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (language == Language.BENGALI)
                                    "GitHub-এ নতুন Push (${liveDiagnostics.latestCommit.sha.take(7)}): ${liveDiagnostics.latestCommit.message}"
                                else
                                    "New GitHub Push (${liveDiagnostics.latestCommit.sha.take(7)}): ${liveDiagnostics.latestCommit.message}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (language == Language.BENGALI) "দেখুন" else "View",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = AmberSecondary
                        )
                    }
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                when (selectedTabIndex) {
                    0 -> DashboardScreen(
                        summary = summary,
                        members = members,
                        dailyMeals = dailyMeals,
                        expenses = expenses,
                        utilities = utilities,
                        auditLogs = auditLogs,
                        notices = notices,
                        bazaarDuties = bazaarDuties,
                        currentUserDisplayName = currentAuthUser?.displayName,
                        currentMonth = currentMonth,
                        messName = mess?.name ?: "Meal Management",
                        language = language,
                        isAdmin = isAdmin,
                        onNavigateToMealSheet = { selectedTabIndex = 1 },
                        onNavigateToBazaar = null,
                        onNavigateToReports = { if (isAdmin) selectedTabIndex = 6 },
                        onNavigateToJomaTk = { selectedTabIndex = 3 },
                        onNavigateToAdminPanel = { if (isAdmin) selectedTabIndex = 7 },
                        onToggleCalculationMode = { viewModel.setCalculationMode(it) },
                        onSaveNotice = { notice, onDone -> viewModel.saveNotice(notice, onDone) },
                        onDeleteNotice = { id, title -> viewModel.deleteNotice(id, title) }
                    )
                    1 -> MealSheetScreen(
                        selectedDate = selectedDate,
                        available45Dates = available45Dates,
                        onDateSelected = { viewModel.selectDate(it) },
                        members = members,
                        dailyMeals = dailyMeals,
                        isAdmin = isAdmin,
                        language = language,
                        messName = mess?.name ?: "Meal Management",
                        expenses = expenses,
                        calculationMode = summary.calculationMode,
                        fullMealRate = summary.fullMealRate,
                        partialMealRate = summary.partialMealRate,
                        summary = summary,
                        auditLogs = auditLogs,
                        onUpdateMeal = { date, memId, type, count ->
                            viewModel.updateMeal(date, memId, type, count)
                        },
                        onToggleFullDayMeal = { date, memId, turnOn ->
                            viewModel.toggleMemberFullDayMeal(date, memId, turnOn)
                        },
                        onSaveMember = { viewModel.saveMember(it) },
                        onDeleteMember = { id, name -> viewModel.deleteMember(id, name) },
                        copiedMealDates = copiedMealDates,
                        onCopyPreviousDayMeals = { viewModel.copyMealsFromPreviousDate(it) }
                    )
                    2 -> BazaarScreen(
                        expenses = expenses,
                        members = members,
                        bazaarDuties = bazaarDuties,
                        currentMonth = currentMonth,
                        isAdmin = isAdmin,
                        language = language,
                        onSaveExpense = { viewModel.saveExpense(it) },
                        onDeleteExpense = { id, title -> viewModel.deleteExpense(id, title) }
                    )
                    3 -> JomaTkScreen(
                        summary = summary,
                        currentMonth = currentMonth,
                        messName = mess?.name ?: "Meal Management",
                        isAdmin = isAdmin,
                        language = language,
                        depositHistories = depositHistories,
                        lastResetAt = mess?.lastResetAt,
                        onAddCashDeposit = { member, amount, note ->
                            viewModel.addCashDeposit(member, amount, note)
                        },
                        onUpdateMemberDeposit = { viewModel.saveMember(it) }
                    )
                    4 -> RiceStockScreen(
                        summary = summary,
                        isAdmin = isAdmin,
                        language = language,
                        depositHistories = depositHistories,
                        lastResetAt = mess?.lastResetAt,
                        onAddRiceDeposit = { member, pots, note ->
                            viewModel.addRiceDeposit(member, pots, note)
                        }
                    )
                    5 -> UtilitiesScreen(
                        utilities = utilities,
                        currentMonth = currentMonth,
                        activeMemberCount = members.count { it.active },
                        isAdmin = isAdmin,
                        language = language,
                        onSaveUtility = { viewModel.saveUtility(it) },
                        onDeleteUtility = { id, title -> viewModel.deleteUtility(id, title) }
                    )
                    6 -> if (isAdmin) {
                        ReportsScreen(
                            messName = mess?.name ?: "Meal Management",
                            currentMonth = currentMonth,
                            summary = summary,
                            utilities = utilities,
                            isAdmin = isAdmin,
                            language = language,
                            onUpdateMember = { viewModel.saveMember(it) }
                        )
                    } else {
                        GitHubUpdateTabScreen(
                            language = language,
                            diagnostics = liveDiagnostics,
                            isChecking = isCheckingUpdate,
                            onRefreshCheck = onCheckForUpdate,
                            onTriggerForceUpdateGate = onTriggerForceUpdateGate
                        )
                    }
                    7 -> if (isAdmin) {
                        AdminAuditScreen(
                            mess = mess,
                            auditLogs = auditLogs,
                            adminHistory = adminHistory,
                            loans = loans,
                            members = members,
                            backups = backups,
                            notices = notices,
                            bazaarDuties = bazaarDuties,
                            summary = summary,
                            messName = mess?.name ?: "Meal Management",
                            currentMonth = currentMonth,
                            isAdmin = isAdmin,
                            language = language,
                            onTransferManager = { newEmail, note, onDone ->
                                viewModel.transferManager(newEmail = newEmail, targetUid = null, note = note, onDone = onDone)
                            },
                            onTransferAdmin = { newEmail, newUid ->
                                viewModel.transferAdmin(newEmail, newUid)
                            },
                            onTransferAdminWithPassword = { currentPassword, newEmail, newPassword, onDone ->
                                viewModel.transferManagerWithPassword(currentPassword, newEmail, newPassword, onDone)
                            },
                            onChangePassword = { oldPass, newPass, onDone ->
                                viewModel.changeAdminPassword(oldPass, newPass, onDone)
                            },
                            onToggleCalculationMode = { viewModel.setCalculationMode(it) },
                            onSaveMealRates = { fullRate, partialRate, onDone ->
                                viewModel.updateMealRates(fullRate, partialRate, onDone)
                            },
                            onSaveLoan = { loan, onDone ->
                                viewModel.saveLoan(loan, onDone)
                            },
                            onRecordLoanRepayment = { loan, amount, onDone ->
                                viewModel.recordLoanRepayment(loan, amount, onDone)
                            },
                            onDeleteLoan = { loanId, onDone ->
                                viewModel.deleteLoan(loanId, onDone)
                            },
                            onDeleteMember = { id, name ->
                                viewModel.deleteMember(id, name)
                            },
                            onResetData = { pwd, label, onDone ->
                                viewModel.resetMessData(pwd, label, onDone)
                            },
                            onRestoreBackup = { backupId, onDone ->
                                viewModel.restoreBackup(backupId, onDone)
                            },
                            onCreateBackup = { label, onDone ->
                                viewModel.createManualBackup(label, onDone)
                            },
                            onSaveNotice = { notice, onDone -> viewModel.saveNotice(notice, onDone) },
                            onDeleteNotice = { id, title -> viewModel.deleteNotice(id, title) },
                            onSaveBazaarDuty = { duty, onDone -> viewModel.saveBazaarDuty(duty, onDone) },
                            onToggleBazaarDutyCompleted = { duty, completed -> viewModel.toggleBazaarDutyCompleted(duty, completed) },
                            onDeleteBazaarDuty = { id, label -> viewModel.deleteBazaarDuty(id, label) },
                            onUpdateMember = { viewModel.saveMember(it) }
                        )
                    }
                    8 -> if (isAdmin) {
                        GitHubUpdateTabScreen(
                            language = language,
                            diagnostics = liveDiagnostics,
                            isChecking = isCheckingUpdate,
                            onRefreshCheck = onCheckForUpdate,
                            onTriggerForceUpdateGate = onTriggerForceUpdateGate
                        )
                    }
                }
            }
        }
    }
}
