package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.model.AppUpdateConfig
import kotlinx.coroutines.flow.distinctUntilChanged
import com.example.ui.components.ScamLensHeaderBar
import com.example.ui.components.SplashOverlay
import com.example.ui.modals.AssistantDrawerModal
import com.example.ui.modals.QrScannerModal
import com.example.ui.modals.ScanDetailModal
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.screens.YouScreen
import com.example.ui.theme.LocalScamLensColors
import com.example.ui.theme.ScamLensTheme
import com.example.viewmodel.ScamLensUiState
import com.example.viewmodel.ScamLensViewModel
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
            val viewModel: ScamLensViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            ScamLensTheme(themeId = state.userPrefs.themeId) {
                ScamLensEntry(
                    viewModel = viewModel,
                    state = state
                )
            }
        }
    }
}

@Composable
private fun ScamLensEntry(
    viewModel: ScamLensViewModel,
    state: ScamLensUiState
) {
    var showSplash by remember { mutableStateOf(true) }
    val activeUser = state.userPrefs.activeUser

    Box(modifier = Modifier.fillMaxSize()) {
        if (activeUser == null) {
            LoginScreen(
                knownAccounts = state.userPrefs.knownAccounts,
                adminApiBaseUrl = state.userPrefs.adminApiBaseUrl,
                isLoading = state.isLoggingIn,
                errorMessage = state.loginError,
                onSubmitLogin = viewModel::submitLogin,
                onSwitchAccount = viewModel::switchToExistingAccount,
                onUpdateAdminUrl = viewModel::updateAdminApiBaseUrl,
                onClearError = viewModel::clearLoginError
            )
        } else {
            key(activeUser.userId) {
                ScamLensRootApp(
                    viewModel = viewModel,
                    state = state
                )
            }
        }

        SplashOverlay(
            visible = showSplash,
            onTimeout = { showSplash = false }
        )
    }
}

@Composable
private fun ScamLensRootApp(
    viewModel: ScamLensViewModel,
    state: ScamLensUiState
) {
    val ext = LocalScamLensColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val pagerState = rememberPagerState(initialPage = state.activeTab) { ScamLensTabs.size }

    LaunchedEffect(state.activeTab) {
        if (pagerState.currentPage != state.activeTab) {
            pagerState.animateScrollToPage(
                page = state.activeTab,
                animationSpec = tween(durationMillis = 200)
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
            viewModel.showBanner("अमान्य अपडेट URL")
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
                    ScamLensHeaderBar(
                        isAiOnline = state.isAiOnline,
                        onBadgeClick = {
                            val nextRuleMode = !state.userPrefs.preferRuleMode
                            viewModel.updatePreferRuleMode(nextRuleMode)
                            viewModel.showBanner(
                                if (nextRuleMode) "Rule Mode सक्रिय (ऑफ़लाइन)" else "Gemini AI सक्रिय"
                            )
                        }
                    )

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
                                onDismissUpdate = viewModel::dismissOptionalUpdate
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
                                onTogglePreferRuleMode = viewModel::updatePreferRuleMode,
                                onClearHistory = viewModel::clearAllHistory,
                                onSwitchAccountClick = viewModel::logoutToAccountPrompt,
                                onRetryAdminSync = viewModel::retryPendingAdminSync,
                                onUpdateAdminUrl = viewModel::updateAdminApiBaseUrl,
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
                isAiOnline = state.isAiOnline,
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
    }
}
