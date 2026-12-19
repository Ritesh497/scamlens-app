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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.sp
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
import androidx.compose.runtime.withFrameNanos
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
import com.example.ui.components.AppleEaseOutCubic
import com.example.ui.components.FirstTimeBlackGreenOnboardingOverlay
import com.example.ui.components.GlassCard
import com.example.ui.components.ScamLensHeaderBar
import com.example.ui.components.SmsAlertConsentOverlay
import com.example.ui.components.SplashOverlay
import com.example.ui.components.WelcomeBackOverlay
import com.example.ui.components.bouncyPress
import com.example.ui.modals.AssistantDrawerModal
import com.example.ui.modals.MenuSheetModal
import com.example.ui.modals.QrScannerModal
import com.example.ui.modals.ScanDetailModal
import com.example.ui.modals.ShareAppSheet
import com.example.ui.screens.GoogleAuthScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingFlowScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.screens.YouScreen
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalScamLensColors
import com.example.ui.theme.ScamLensTheme
import com.example.viewmodel.ScamLensUiState
import com.example.viewmodel.ScamLensViewModel
import com.example.viewmodel.WelcomeDispatchReceipt
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class BottomNavTab(
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val ScamLensTabs = listOf(
    BottomNavTab(Icons.Rounded.Home, Icons.Outlined.Home, "nav_tab_home"),
    BottomNavTab(Icons.Rounded.Radar, Icons.Outlined.Radar, "nav_tab_scan"),
    BottomNavTab(Icons.Rounded.Person, Icons.Outlined.Person, "nav_tab_you")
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

private data class ActiveAuthIdentity(
    val uid: String,
    val email: String,
    val phone: String,
    val displayName: String
)

@Composable
private fun ScamLensAuthRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val prefsRepo = remember(context) { UserPreferencesRepository(context.applicationContext) }

    val firebaseUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
    val mobileSession by remember(prefsRepo) { prefsRepo.observeActiveMobileSession() }
        .collectAsStateWithLifecycle(initialValue = null)

    var showSplash by remember { mutableStateOf(true) }
    var isSessionBootstrapping by remember { mutableStateOf(true) }
    var hasAttemptedAutoSignIn by remember { mutableStateOf(false) }
    var hasSignedOutManually by remember { mutableStateOf(false) }
    var prefilledMobileDraft by remember { mutableStateOf("") }

    var hasRestoredMobileAtBoot by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val restored = withContext(Dispatchers.IO) {
            prefsRepo.observeActiveMobileSession().first()
        }
        hasRestoredMobileAtBoot = restored != null
        isSessionBootstrapping = false
    }

    LaunchedEffect(showSplash, isSessionBootstrapping) {
        if (!showSplash && !isSessionBootstrapping && !hasAttemptedAutoSignIn) {
            hasAttemptedAutoSignIn = true
            // Wait for the post-splash frame to commit before invoking CredentialManager IPC.
            withFrameNanos { }
            if (Firebase.auth.currentUser == null && !hasRestoredMobileAtBoot && mobileSession == null && !hasSignedOutManually) {
                attemptAutoSignIn(
                    context = context,
                    credentialManager = credentialManager,
                    scope = scope,
                    onAuthSuccess = { hasSignedOutManually = false },
                    onUnauthenticated = {}
                )
            }
        }
    }

    val activeIdentity = remember(firebaseUser, mobileSession) {
        when {
            firebaseUser != null -> ActiveAuthIdentity(
                uid = firebaseUser!!.uid,
                email = firebaseUser!!.email.orEmpty(),
                phone = firebaseUser!!.phoneNumber.orEmpty(),
                displayName = firebaseUser!!.displayName.orEmpty()
            )
            mobileSession != null -> ActiveAuthIdentity(
                uid = mobileSession!!.userId,
                email = mobileSession!!.optionalEmail,
                phone = mobileSession!!.phoneNumber,
                displayName = mobileSession!!.displayName
            )
            else -> null
        }
    }

    if (activeIdentity == null) {
        ScamLensTheme {
            Box(modifier = Modifier.fillMaxSize()) {
                if (isSessionBootstrapping) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                } else {
                    GoogleAuthScreen(
                        onAuthSuccess = { hasSignedOutManually = false },
                        onMobileSessionSignedIn = { normalizedPhone ->
                            scope.launch {
                                prefsRepo.saveActiveMobileSession(normalizedPhone)
                                hasSignedOutManually = false
                            }
                        },
                        onPreserveMobileDraft = { prefilledMobileDraft = it },
                        credentialManager = credentialManager
                    )
                }
                SplashOverlay(
                    visible = showSplash,
                    onTimeout = { showSplash = false }
                )
            }
        }
    } else {
        key(activeIdentity.uid) {
            val viewModel: ScamLensViewModel = viewModel(
                key = activeIdentity.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val db = ScamLensDatabase.getInstance(app)
                        ScamLensViewModel(
                            currentUserId = activeIdentity.uid,
                            verifiedEmail = activeIdentity.email,
                            verifiedDisplayName = activeIdentity.displayName,
                            verifiedPhone = activeIdentity.phone,
                            historyRepo = ScanHistoryRepository(db.scanDao(), app.applicationContext),
                            prefsRepo = prefsRepo,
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
                    prefsRepo.clearActiveMobileSession()
                    signOutGoogleSession(credentialManager)
                }
            }

            ScamLensTheme(
                themeId = state.userPrefs.themeId,
                accessibilityFontScale = state.userPrefs.accessibility.fontScaleMultiplier,
                highContrastBorders = state.userPrefs.accessibility.highContrastBorders,
                appLanguage = state.userPrefs.appLanguage
            ) {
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

                        state.onboardingRotationConfig != null -> {
                            val config = state.onboardingRotationConfig!!
                            val mergedConfig = if (config.initialMobile.isBlank() && prefilledMobileDraft.isNotBlank()) {
                                config.copy(initialMobile = prefilledMobileDraft)
                            } else {
                                config
                            }
                            OnboardingFlowScreen(
                                config = mergedConfig,
                                isSubmitting = state.isOnboardingSubmitting,
                                externalError = state.onboardingError,
                                onCompleteRotation = viewModel::completeOnboardingRotation,
                                onSwitchAccount = triggerAccountSwitch,
                                onClearError = viewModel::clearOnboardingError
                            )
                        }

                        else -> {
                            ScamLensRootApp(
                                viewModel = viewModel,
                                state = state,
                                isSplashVisible = showSplash,
                                onReplayIntro = {
                                    showSplash = true
                                    viewModel.replayIntro()
                                },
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
    isSplashVisible: Boolean,
    onReplayIntro: () -> Unit,
    onSwitchGoogleAccount: () -> Unit
) {
    val ext = LocalScamLensColors.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val tabLabels = listOf(strings.tabHome, strings.tabScan, strings.tabYou)

    val isIntroBlocking = isSplashVisible ||
        state.onboardingRotationConfig != null ||
        state.showFirstTimeOnboarding ||
        state.showSmsConsentPrompt

    LaunchedEffect(state.statusBannerMessage, isIntroBlocking) {
        if (!isIntroBlocking) {
            state.statusBannerMessage?.let { msg ->
                snackbarHostState.showSnackbar(msg)
                viewModel.clearBanner()
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && !isIntroBlocking) {
            state.welcomeDispatchReceipt?.let { receipt ->
                WelcomeMessageNotifier.showWelcomeNotification(
                    context = context,
                    recipientTarget = receipt.recipientTarget,
                    displayName = receipt.displayName
                )
            }
        }
    }

    LaunchedEffect(state.welcomeDispatchReceipt?.recipientTarget, isIntroBlocking) {
        if (isIntroBlocking) return@LaunchedEffect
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

    LaunchedEffect(state.latestVerdictNotification?.id, isIntroBlocking) {
        if (isIntroBlocking) return@LaunchedEffect
        val ntf = state.latestVerdictNotification ?: return@LaunchedEffect
        if (WelcomeMessageNotifier.canPostSystemNotification(context)) {
            WelcomeMessageNotifier.showScanVerdictNotification(
                context = context,
                recipientTarget = ntf.targetContact,
                categoryLabel = ntf.categoryLabel,
                verdictLabel = ntf.verdictLabel,
                riskScore = ntf.riskScore,
                summary = ntf.summary
            )
        }
        viewModel.clearLatestVerdictNotification()
    }

    var tabStatusMicroLabel by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(state.activeTab, state.userPrefs.appLanguage) {
        tabStatusMicroLabel = when (state.activeTab) {
            1 -> strings.statusScanOk
            0 -> strings.statusHomeOk
            else -> strings.statusYouOk
        }
        delay(1250L)
        tabStatusMicroLabel = null
    }

    BackHandler(enabled = state.activeTab != 0 && !state.isMenuOpen && !state.isShareSheetOpen) {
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

    val rootBgColor = MaterialTheme.colorScheme.background
    val rootSurfaceColor = MaterialTheme.colorScheme.surface
    val rootBgGradient = remember(rootBgColor, rootSurfaceColor) {
        Brush.verticalGradient(
            listOf(
                rootBgColor,
                rootBgColor,
                rootSurfaceColor.copy(alpha = 0.6f)
            )
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(rootBgGradient)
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
                            val selected = state.activeTab == index
                            val label = tabLabels[index]
                            val liftOffset by animateDpAsState(
                                targetValue = if (selected) (-4).dp else 0.dp,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                                label = "navIconLift_$index"
                            )
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.12f else 1.0f,
                                animationSpec = tween(durationMillis = 260, easing = AppleEaseOutCubic),
                                label = "navIconScale_$index"
                            )
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(index) },
                                icon = {
                                    Box(
                                        modifier = Modifier.graphicsLayer {
                                            translationY = liftOffset.toPx()
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = label
                                        )
                                    }
                                },
                                label = { Text(label) },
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
                            val selected = state.activeTab == index
                            val label = tabLabels[index]
                            val liftOffset by animateDpAsState(
                                targetValue = if (selected) (-3).dp else 0.dp,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                                label = "railIconLift_$index"
                            )
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(index) },
                                icon = {
                                    Box(modifier = Modifier.graphicsLayer { translationY = liftOffset.toPx() }) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = label
                                        )
                                    }
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        ScamLensHeaderBar(onMenuClick = null)

                        androidx.compose.animation.AnimatedVisibility(
                            visible = tabStatusMicroLabel != null,
                            enter = slideInVertically(tween(240, easing = AppleEaseOutCubic)) { it } + fadeIn(tween(160)),
                            exit = slideOutVertically(tween(200)) { -it } + fadeOut(tween(140)),
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 16.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ext.safeContainer,
                                border = BorderStroke(1.dp, ext.safe.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = tabStatusMicroLabel.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = ext.safe,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = state.activeTab,
                        transitionSpec = {
                            (slideInVertically(
                                animationSpec = tween(durationMillis = 360, easing = AppleEaseOutCubic)
                            ) { fullHeight -> (fullHeight * 0.08f).toInt().coerceAtLeast(56) } +
                                fadeIn(tween(durationMillis = 220, easing = AppleEaseOutCubic)))
                                .togetherWith(
                                    slideOutVertically(
                                        animationSpec = tween(durationMillis = 240, easing = AppleEaseOutCubic)
                                    ) { fullHeight -> (fullHeight * 0.06f).toInt().coerceAtLeast(36) } +
                                        fadeOut(tween(durationMillis = 160))
                                )
                        },
                        modifier = Modifier.weight(1f),
                        label = "scamlensTabTransition"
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
                                onDismissHomeChatReply = viewModel::dismissHomeChatReply,
                                onOpenAddEmail = { viewModel.selectTab(2) }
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
                                onUpdateOptionalEmail = viewModel::updateOptionalEmail,
                                onSelectTheme = viewModel::updateTheme,
                                onToggleAutoScanOnPaste = viewModel::updateAutoScanOnPaste,
                                onClearHistory = viewModel::clearAllHistory,
                                onSwitchAccountClick = onSwitchGoogleAccount,
                                onRetryAdminSync = { viewModel.retryPendingAdminSync(silent = false) },
                                onCheckForUpdates = { viewModel.checkForAppUpdates(silent = false) },
                                onUpdateNow = openUpdateUrl,
                                onReplayIntro = onReplayIntro,
                                onOpenMenuSection = { section -> viewModel.openMenu(section) },
                                onOpenShareApp = viewModel::openShareSheet,
                                onUpdateSmsAlertConsent = viewModel::submitSmsAlertConsent,
                                onSaveWebsiteIngestUrl = viewModel::saveWebsiteIngestUrlOverride,
                                onTestWebsiteConnection = viewModel::testWebsiteConnection
                            )
                        }
                    }
                }
            }
        }

        if (state.isAssistantOpen) {
            AssistantDrawerModal(
                userName = state.userPrefs.userName,
                folderTitle = state.activeChatFolderTitle,
                isReadOnlyArchive = state.isViewingArchivedChatFolder,
                lockedScan = state.assistantLockedScan,
                messages = state.chatMessages,
                isTyping = state.isAssistantTyping,
                onClearScanFocus = viewModel::clearAssistantScanFocus,
                onSendMessage = viewModel::sendAssistantMessage,
                onRetryLastMessage = viewModel::retryLastAssistantMessage,
                onStartFreshChat = { viewModel.openAssistant() },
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
            if (!isIntroBlocking) {
                WelcomeReceiptDialog(
                    receipt = receipt,
                    onDismiss = viewModel::dismissWelcomeReceipt
                )
            }
        }

        MenuSheetModal(
            visible = state.isMenuOpen,
            selectedSection = state.activeMenuSection,
            state = state,
            onSelectSection = viewModel::selectMenuSection,
            onDismiss = viewModel::closeMenu,
            onOpenShareSheet = viewModel::openShareSheet,
            onSelectSubscription = viewModel::updateSubscriptionPlan,
            onAddLinkedDevice = viewModel::addLinkedDevice,
            onRemoveLinkedDevice = viewModel::removeLinkedDevice,
            onInspectLinkedMessage = viewModel::inspectMessageFromLinkedDevice,
            onSwitchGoogleAccount = {
                viewModel.closeMenu()
                onSwitchGoogleAccount()
            },
            onUpdateOptionalEmail = viewModel::updateOptionalEmail,
            onToggleAutoScanOnPaste = viewModel::updateAutoScanOnPaste,
            onOpenScanDetail = { scan ->
                viewModel.closeMenu()
                viewModel.openHistoryDetail(scan)
            },
            onOpenIntelligentAi = {
                viewModel.closeMenu()
                viewModel.openAssistant()
            },
            onOpenSavedChatFolder = viewModel::openSavedChatFolder,
            onDeleteChatFolder = viewModel::deleteChatFolder,
            onSelectTheme = viewModel::updateTheme,
            onAddSafetyEvent = viewModel::addSafetyEvent,
            onToggleSafetyEvent = viewModel::toggleSafetyEvent,
            onDeleteSafetyEvent = viewModel::deleteSafetyEvent,
            onUpdateNotificationPrefs = viewModel::updateNotificationPrefs,
            onClearCacheOnly = viewModel::clearCacheOnly,
            onClearScanHistory = viewModel::clearAllHistory,
            onUpdateParentalControl = viewModel::updateParentalControl,
            onUpdateAccessibility = viewModel::updateAccessibility,
            onSelectLanguage = viewModel::selectAppLanguage
        )

        if (state.isShareSheetOpen) {
            ShareAppSheet(
                onDismiss = viewModel::closeShareSheet,
                onShareCompleted = { platform ->
                    viewModel.closeShareSheet()
                    viewModel.showBanner("$platform पर शेयर खुल गया")
                }
            )
        }

        FirstTimeBlackGreenOnboardingOverlay(
            visible = !isSplashVisible && state.showFirstTimeOnboarding,
            displayName = state.userPrefs.userName,
            onFinished = viewModel::completeFirstTimeOnboarding
        )

        SmsAlertConsentOverlay(
            visible = !isSplashVisible && !state.showFirstTimeOnboarding && state.showSmsConsentPrompt,
            mobileNumber = state.userPrefs.activeUser?.mobileNumber.orEmpty(),
            onAllow = { viewModel.submitSmsAlertConsent(true) },
            onDeny = { viewModel.submitSmsAlertConsent(false) }
        )

        WelcomeBackOverlay(
            visible = !isIntroBlocking && state.showWelcomeBackBanner,
            displayName = state.userPrefs.userName,
            onFinished = viewModel::dismissWelcomeBackBanner
        )
    }
}

@Composable
private fun WelcomeReceiptDialog(
    receipt: WelcomeDispatchReceipt,
    onDismiss: () -> Unit
) {
    val ext = LocalScamLensColors.current
    val strings = LocalAppStrings.current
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
                    text = strings.welcomeReceiptTitle,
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
                    Text(strings.continueBtn, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
