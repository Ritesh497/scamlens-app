package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.GeminiThreatService
import com.example.ai.configureAppCheck
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOutGoogleSession
import com.example.data.local.ScamLensDatabase
import com.example.data.local.ScanHistoryRepository
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.remote.FirestoreUserRepository
import com.example.model.AppUpdateConfig
import com.example.network.AdminBackendClient
import com.example.notifications.WelcomeMessageNotifier
import com.example.ui.components.GlassCard
import com.example.ui.components.ScamLensHeaderBar
import com.example.ui.components.SplashOverlay
import com.example.ui.components.bouncyPress
import com.example.ui.modals.AssistantDrawerModal
import com.example.ui.modals.QrScannerModal
import com.example.ui.modals.ScanDetailModal
import com.example.ui.screens.EmailLinkOnboardingScreen
import com.example.ui.screens.GoogleAuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MobileOnboardingScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.screens.YouScreen
import com.example.ui.theme.LocalScamLensColors
import com.example.ui.theme.ScamLensTheme
import com.example.viewmodel.ScamLensUiState
import com.example.viewmodel.ScamLensViewModel
import com.example.viewmodel.WelcomeDispatchReceipt
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private data class BottomNavTab(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val ScamLensTabs = listOf(
    BottomNavTab("Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_tab_home"),
    BottomNavTab("Scan", Icons.Rounded.Radar, Icons.Outlined.Radar, "nav_tab_scan"),
    BottomNavTab("You", Icons.Rounded.Person, Icons.Outlined.Person, "nav_tab_you")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch Intent before any UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )

        setContent {
            ScamLensAuthRoot()
        }
    }
}

@Composable
private fun ScamLensAuthRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val authState by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var showSplash by remember { mutableStateOf(true) }
    var hasSignedOutManually by remember { mutableStateOf(false) }
    var prefilledMobileDraft by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (authState == null && !hasSignedOutManually) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = { hasSignedOutManually = false },
                onUnauthenticated = {}
            )
        }
    }

    val currentUser = authState
    if (currentUser == null) {
        ScamLensTheme {
            Box(modifier = Modifier.fillMaxSize()) {
                GoogleAuthScreen(
                    onAuthSuccess = { hasSignedOutManually = false },
                    onPreserveMobileDraft = { prefilledMobileDraft = it }
                )
                SplashOverlay(
                    visible = showSplash,
                    onTimeout = { showSplash = false }
                )
            }
        }
    } else {
        key(currentUser.uid) {
            val viewModel: ScamLensViewModel = viewModel(
                key = currentUser.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val db = ScamLensDatabase.getInstance(app)
                        ScamLensViewModel(
                            currentUserId = currentUser.uid,
                            verifiedEmail = currentUser.email.orEmpty(),
                            verifiedDisplayName = currentUser.displayName.orEmpty(),
                            verifiedPhone = currentUser.phoneNumber.orEmpty(),
                            historyRepo = ScanHistoryRepository(db.scanDao(), app.applicationContext),
                            prefsRepo = UserPreferencesRepository(app.applicationContext),
                            firestoreRepo = FirestoreUserRepository(app.applicationContext),
                            aiService = GeminiThreatService(app.applicationContext),
                            adminClient = AdminBackendClient()
                        )
                    }
                }
            )
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            val triggerAccountSwitch: () -> Unit = {
                hasSignedOutManually = true
                prefilledMobileDraft = ""
                scope.launch {
                    signOutGoogleSession(credentialManager)
                }
            }

            ScamLensTheme(themeId = state.userPrefs.themeId) {
                Box(modifier = Modifier.fillMaxSize()) {
                    when {
                        !state.isProfileReady -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            }
                        }

                        state.needsMobileOnboarding -> {
                            MobileOnboardingScreen(
                                verifiedEmail = currentUser.email.orEmpty(),
                                defaultDisplayName = state.userPrefs.userName,
                                initialMobile = prefilledMobileDraft,
                                isSubmitting = state.isOnboardingSubmitting,
                                errorMessage = state.onboardingError,
                                onSubmitMobile = viewModel::submitMobileOnboarding,
                                onSwitchGoogleAccount = triggerAccountSwitch,
                                onClearError = viewModel::clearOnboardingError
                            )
                        }

                        state.needsEmailOnboarding -> {
                            EmailLinkOnboardingScreen(
                                verifiedPhone = currentUser.phoneNumber.orEmpty(),
                                defaultDisplayName = state.userPrefs.userName,
                                isSubmitting = state.isOnboardingSubmitting,
                                errorMessage = state.onboardingError,
                                onSubmitEmail = viewModel::submitEmailOnboarding,
                                onSwitchAccount = triggerAccountSwitch,
                                onClearError = viewModel::clearOnboardingError
                            )
                        }

                        else -> {
                            ScamLensRootApp(
                                viewModel = viewModel,
                                state = state,
                                onSwitchGoogleAccount = triggerAccountSwitch
                            )
                        }
                    }

                    SplashOverlay(
                        visible = showSplash,
                        onTimeout = { showSplash = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun ScamLensRootApp(
    viewModel: ScamLensViewModel,
    state: ScamLensUiState,
    onSwitchGoogleAccount: () -> Unit
) {
    val ext = LocalScamLensColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }

    val pagerState = rememberPagerState(initialPage = state.activeTab) { ScamLensTabs.size }

    LaunchedEffect(state.activeTab) {
        if (pagerState.currentPage != state.activeTab) {
            pagerState.animateScrollToPage(
                page = state.activeTab,
                animationSpec = spring(
                    dampingRatio = 0.86f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled ->
                if (state.activeTab != settled) {
                    viewModel.selectTab(settled)
                }
            }
    }

    LaunchedEffect(state.statusBannerMessage) {
        state.statusBannerMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            state.welcomeDispatchReceipt?.let { receipt ->
                WelcomeMessageNotifier.showWelcomeNotification(
                    context = context,
                    recipientTarget = receipt.recipientTarget,
                    displayName = receipt.displayName
                )
            }
        }
    }

    LaunchedEffect(state.welcomeDispatchReceipt?.recipientTarget) {
        val receipt = state.welcomeDispatchReceipt ?: return@LaunchedEffect
        if (WelcomeMessageNotifier.canPostSystemNotification(context)) {
            WelcomeMessageNotifier.showWelcomeNotification(
                context = context,
                recipientTarget = receipt.recipientTarget,
                displayName = receipt.displayName
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BackHandler(enabled = state.activeTab != 0) {
        viewModel.selectTab(0)
    }

    val shareText: (String) -> Unit = { payload ->
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, payload)
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share ScamLens Alert"))
    }

    val copyText: (String) -> Unit = { payload ->
        clipboard.setText(AnnotatedString(payload))
        viewModel.showBanner("रिपोर्ट क्लिपबोर्ड पर कॉपी हो गई")
    }

    val openUpdateUrl: (AppUpdateConfig) -> Unit = { update ->
        val safeUrl = update.updateUrl.trim()
        if (safeUrl.startsWith("https://") || safeUrl.startsWith("http://")) {
            val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl))
            context.startActivity(viewIntent)
        } else {
            viewModel.showBanner("अपडेट लिंक उपलब्ध नहीं है")
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
                    )
                )
            )
    ) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = ext.glassCard,
                        tonalElevation = 4.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        ScamLensTabs.forEachIndexed { index, tab ->
                            val selected = pagerState.currentPage == index
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(index) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.title
                                    )
                                },
                                label = { Text(tab.title) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = ext.glassCard,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        ScamLensTabs.forEachIndexed { index, tab ->
                            val selected = pagerState.currentPage == index
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(index) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.title
                                    )
                                },
                                label = { Text(tab.title) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    ScamLensHeaderBar()

                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.weight(1f)
                    ) { page ->
                        when (page) {
                            0 -> HomeScreen(
                                state = state,
                                onOpenAssistant = { viewModel.openAssistant() },
                                onGoToScan = { viewModel.selectTab(1) },
                                onOpenQrScanner = { viewModel.openQrScanner() },
                                onSelectQuickTab = viewModel::selectQuickCheckTab,
                                onQuickInputChange = viewModel::updateQuickCheckInput,
                                onQuickSubmit = viewModel::runQuickNumberOrUpiCheck,
                                onQuickSample = viewModel::quickCheckSample,
                                onInspectAlert = viewModel::inspectLiveAlert,
                                onCycleAlert = viewModel::cycleLiveAlert,
                                onMessageGuardInputChange = viewModel::updateMessageGuardInput,
                                onRunMessageGuard = viewModel::runMessageGuardCheck,
                                onCopyText = { viewModel.showBanner("सुरक्षित उत्तर कॉपी हो गया") },
                                onShareText = shareText,
                                onUpdateNow = openUpdateUrl,
                                onDismissUpdate = viewModel::dismissOptionalUpdate,
                                onHomeChatInputChange = viewModel::updateHomeChatInput,
                                onSendHomeChat = viewModel::submitHomeChatQuery,
                                onDismissHomeChatReply = viewModel::dismissHomeChatReply
                            )

                            1 -> ScanScreen(
                                state = state,
                                onSelectInputTab = viewModel::selectScannerTab,
                                onInputChange = viewModel::updateScannerInput,
                                onCheckScam = viewModel::runMainScan,
                                onPasteFromClipboard = viewModel::pasteAndMaybeScan,
                                onOpenQrScanner = viewModel::openQrScanner,
                                onApplySample = { tab, sample -> viewModel.applySamplePayload(tab, sample, true) },
                                onSelectQuickTab = viewModel::selectQuickCheckTab,
                                onQuickInputChange = viewModel::updateQuickCheckInput,
                                onQuickSubmit = viewModel::runQuickNumberOrUpiCheck,
                                onQuickSample = viewModel::quickCheckSample,
                                onCopyReport = { res -> copyText(viewModel.buildShareReportText(res)) },
                                onShareReport = { res -> shareText(viewModel.buildShareReportText(res)) },
                                onAskAssistantAbout = { res ->
                                    viewModel.openAssistantForScan(res)
                                },
                                onSelectHistoryFilter = viewModel::selectHistoryFilter,
                                onOpenHistoryDetail = viewModel::openHistoryDetail,
                                onDeleteScan = viewModel::deleteScan,
                                onClearHistory = viewModel::clearAllHistory
                            )

                            2 -> YouScreen(
                                state = state,
                                onUpdateName = viewModel::updateUserName,
                                onSelectTheme = viewModel::updateTheme,
                                onToggleAutoScanOnPaste = viewModel::updateAutoScanOnPaste,
                                onClearHistory = viewModel::clearAllHistory,
                                onSwitchAccountClick = onSwitchGoogleAccount,
                                onRetryAdminSync = { viewModel.retryPendingAdminSync(silent = false) },
                                onCheckForUpdates = { viewModel.checkForAppUpdates(silent = false) },
                                onUpdateNow = openUpdateUrl
                            )
                        }
                    }
                }
            }
        }

        if (state.isAssistantOpen) {
            AssistantDrawerModal(
                userName = state.userPrefs.userName,
                lockedScan = state.assistantLockedScan,
                messages = state.chatMessages,
                isTyping = state.isAssistantTyping,
                onClearScanFocus = viewModel::clearAssistantScanFocus,
                onSendMessage = viewModel::sendAssistantMessage,
                onDismiss = viewModel::closeAssistant
            )
        }

        if (state.isQrScannerOpen) {
            QrScannerModal(
                onQrDecoded = viewModel::inspectQrPayload,
                onDismiss = viewModel::closeQrScanner
            )
        }

        state.selectedHistoryDetail?.let { detail ->
            ScanDetailModal(
                result = detail,
                onCopyReport = { copyText(viewModel.buildShareReportText(detail)) },
                onShareReport = { shareText(viewModel.buildShareReportText(detail)) },
                onDismiss = { viewModel.openHistoryDetail(null) }
            )
        }

        state.welcomeDispatchReceipt?.let { receipt ->
            WelcomeReceiptDialog(
                receipt = receipt,
                onDismiss = viewModel::dismissWelcomeReceipt
            )
        }
    }
}

@Composable
private fun WelcomeReceiptDialog(
    receipt: WelcomeDispatchReceipt,
    onDismiss: () -> Unit
) {
    val ext = LocalScamLensColors.current
    Dialog(onDismissRequest = onDismiss) {
        GlassCard(
            accentBorderColor = ext.safe.copy(alpha = 0.65f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("welcome_receipt_dialog")
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(ext.safeContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = "ScamLens स्वागत संदेश",
                        tint = ext.safe,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "स्वागत संदेश • ScamLens",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ext.safeContainer,
                    border = BorderStroke(1.dp, ext.safe.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = receipt.recipientTarget,
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.safe,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = receipt.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = receipt.bioSignature,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .bouncyPress()
                        .testTag("welcome_receipt_dismiss_btn")
                ) {
                    Text("आगे बढ़ें", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
