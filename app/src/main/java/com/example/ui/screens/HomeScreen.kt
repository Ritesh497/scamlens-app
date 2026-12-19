package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppUpdateConfig
import com.example.model.DailySafetyPoint
import com.example.model.LiveAlert
import com.example.model.QuickCheckTab
import com.example.model.ScanResult
import com.example.model.VerdictLevel
import com.example.ui.components.AppUpdateBanner
import com.example.ui.components.BottomToTopReveal
import com.example.ui.components.GlassCard
import com.example.ui.components.ProtectionScoreRing
import com.example.ui.components.QuickNumberUpiCard
import com.example.ui.components.bouncyPress
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalScamLensColors
import com.example.viewmodel.ScamLensUiState

@Composable
fun HomeScreen(
    state: ScamLensUiState,
    onOpenAssistant: () -> Unit,
    onGoToScan: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onSelectQuickTab: (QuickCheckTab) -> Unit,
    onQuickInputChange: (String) -> Unit,
    onQuickSubmit: () -> Unit,
    onQuickSample: (Boolean) -> Unit,
    onInspectAlert: (LiveAlert) -> Unit,
    onCycleAlert: () -> Unit,
    onMessageGuardInputChange: (String) -> Unit,
    onRunMessageGuard: (String?) -> Unit,
    onCopyText: (String) -> Unit,
    onShareText: (String) -> Unit,
    onUpdateNow: (AppUpdateConfig) -> Unit,
    onDismissUpdate: () -> Unit,
    onHomeChatInputChange: (String) -> Unit,
    onSendHomeChat: () -> Unit,
    onDismissHomeChatReply: () -> Unit,
    onOpenAddEmail: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ext = LocalScamLensColors.current
    val strings = LocalAppStrings.current
    val clipboard = LocalClipboardManager.current
    val highRiskCount = remember(state.scanHistory) {
        state.scanHistory.count { it.verdict == VerdictLevel.HIGH_RISK }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            state.availableUpdate?.let { update ->
                item {
                    AppUpdateBanner(
                        update = update,
                        onUpdateNowClick = { onUpdateNow(update) },
                        onDismissClick = onDismissUpdate
                    )
                }
            }

            if (state.pendingEmailReminderBadge) {
                item {
                    Surface(
                        onClick = onOpenAddEmail,
                        shape = RoundedCornerShape(14.dp),
                        color = ext.suspiciousContainer,
                        border = BorderStroke(1.dp, ext.suspicious.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_email_reminder_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Email जोड़ें — बैकअप व सुरक्षा रिपोर्ट के लिए",
                                style = MaterialTheme.typography.labelLarge,
                                color = ext.suspicious,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "जोड़ें →",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 1. Hero Section: Protection Score Ring + Assistant Card
            item {
                BottomToTopReveal(offsetPx = 42f) {
                    GlassCard(
                        accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            ProtectionScoreRing(score = state.protectionScore)
                            Column(modifier = Modifier.weight(1f)) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = ext.safeContainer
                                ) {
                                    Text(
                                        text = state.userPrefs.appLanguage.welcomePhrase.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.safe,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = strings.digitalSafetyStrong,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = strings.formatScansBlockedSummary(state.scanHistory.size, highRiskCount),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.subtleText
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Interactive Assistant Card
                        Surface(
                            onClick = onOpenAssistant,
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bouncyPress(0.985f)
                                .testTag("home_assistant_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_ai_guardian_1797076303778),
                                    contentDescription = "ScamLens technology AI",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "ScamLens technology AI",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val homeGreeting = if (state.userPrefs.userName.isNotBlank()) {
                                        "${state.userPrefs.appLanguage.homeGreetingPrefix} ${state.userPrefs.userName} — ${strings.askAnythingShort}"
                                    } else {
                                        "${state.userPrefs.appLanguage.homeGreetingPrefix} — ${strings.askAnythingShort}"
                                    }
                                    Text(
                                        text = homeGreeting,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Open Assistant",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // Quick Action Pills
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onGoToScan,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .bouncyPress()
                            .testTag("home_quick_scan_btn"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.openScanBtn)
                    }
                    OutlinedButton(
                        onClick = onOpenQrScanner,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .bouncyPress()
                            .testTag("home_quick_qr_btn"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.qrScanBtn, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }

            // 2. Live Scam Alert Feed (लाइव स्कैम अलर्ट)
            item {
                val alert = state.liveAlerts.getOrNull(state.activeAlertIndex) ?: state.liveAlerts.first()
                GlassCard(accentBorderColor = ext.danger.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = null,
                                tint = ext.danger
                            )
                            Text(
                                text = strings.liveScamAlertsTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ext.dangerContainer
                            ) {
                                Text(
                                    text = alert.tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.danger,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            IconButton(
                                onClick = onCycleAlert,
                                modifier = Modifier.testTag("cycle_live_alert")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Next alert",
                                    tint = ext.subtleText
                                )
                            }
                        }
                    }

                    AnimatedContent(targetState = alert, label = "liveAlert") { itemAlert ->
                        Column {
                            Text(
                                text = itemAlert.title,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = itemAlert.detail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.subtleText
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    state.liveAlerts.forEachIndexed { idx, _ ->
                                        Box(
                                            modifier = Modifier
                                                .size(if (idx == state.activeAlertIndex) 16.dp else 6.dp, 6.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (idx == state.activeAlertIndex) ext.danger
                                                    else ext.subtleText.copy(alpha = 0.35f)
                                                )
                                        )
                                    }
                                }
                                Button(
                                    onClick = { onInspectAlert(itemAlert) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ext.danger,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .height(42.dp)
                                        .bouncyPress()
                                        .testTag("inspect_alert_button")
                                ) {
                                    Text(strings.inspectThisBtn)
                                }
                            }
                        }
                    }
                }
            }

            // 3. Weekly Safety Graph (आपकी सप्ताहिक सुरक्षा)
            item {
                WeeklySafetyGraphCard(points = state.weeklySafety)
            }

            // 4. Quick Number / UPI Checker (नंबर / UPI जांच)
            item {
                QuickNumberUpiCard(
                    selectedTab = state.quickCheckTab,
                    input = state.quickCheckInput,
                    isLoading = state.isQuickChecking,
                    onSelectTab = onSelectQuickTab,
                    onInputChange = onQuickInputChange,
                    onCheckClick = onQuickSubmit,
                    onQuickSample = onQuickSample
                )
            }

            // 5. Message Guard (AUTO-CHECK)
            item {
                MessageGuardCard(
                    input = state.messageGuardInput,
                    isLoading = state.isMessageGuardLoading,
                    result = state.messageGuardResult,
                    onInputChange = onMessageGuardInputChange,
                    onPasteAndCheck = {
                        val clip = clipboard.getText()?.text.orEmpty()
                        onRunMessageGuard(clip.ifBlank { null })
                    },
                    onCheckNow = { onRunMessageGuard(null) },
                    onCopyReply = { reply ->
                        clipboard.setText(AnnotatedString(reply))
                        onCopyText(reply)
                    },
                    onShareReply = onShareText
                )
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }

        // Docked Bottom AI Typing Pad
        HomeAiTypingBar(
            input = state.homeChatInput,
            isSending = state.isHomeChatSending,
            promptText = state.homeChatPrompt,
            replyText = state.homeChatReply,
            usedFallback = state.homeChatUsedFallback,
            onInputChange = onHomeChatInputChange,
            onSend = onSendHomeChat,
            onDismissReply = onDismissHomeChatReply,
            onOpenFullAssistant = onOpenAssistant
        )
    }
}

@Composable
private fun HomeAiTypingBar(
    input: String,
    isSending: Boolean,
    promptText: String?,
    replyText: String?,
    usedFallback: Boolean,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onDismissReply: () -> Unit,
    onOpenFullAssistant: () -> Unit
) {
    val ext = LocalScamLensColors.current
    val strings = LocalAppStrings.current
    Surface(
        color = ext.glassCard.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, ext.glassBorder),
        tonalElevation = 6.dp,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 620.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(
                visible = replyText != null || isSending,
                enter = fadeIn() + expandVertically(
                    animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
                ),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_ai_reply_card")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = promptText?.let { "${strings.questionPrefix} $it" } ?: "ScamLens AI",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = onOpenFullAssistant,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("home_chat_open_full_btn")
                                ) {
                                    Text(strings.fullChatBtn, style = MaterialTheme.typography.labelSmall)
                                }
                                IconButton(
                                    onClick = onDismissReply,
                                    modifier = Modifier.testTag("home_chat_close_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss reply",
                                        modifier = Modifier.size(18.dp),
                                        tint = ext.subtleText
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        if (isSending && replyText.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(15.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = strings.aiPreparingReply,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.subtleText
                                )
                            }
                        } else {
                            Text(
                                text = replyText.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 6,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (usedFallback) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = strings.localOfflineNote,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.suspicious
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = onInputChange,
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = strings.homeAiPlaceholder,
                            color = ext.subtleText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_ai_typing_input"),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = ext.glassBorder
                    )
                )

                Button(
                    onClick = onSend,
                    enabled = !isSending && input.isNotBlank(),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .size(50.dp)
                        .bouncyPress()
                        .testTag("home_ai_send_button")
                ) {
                    if (isSending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send question to ScamLens AI"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklySafetyGraphCard(points: List<DailySafetyPoint>) {
    val ext = LocalScamLensColors.current
    val strings = LocalAppStrings.current
    val maxVal = remember(points) { (points.maxOfOrNull { it.scanCount } ?: 5).coerceAtLeast(4) }
    val totalScans = remember(points) { points.sumOf { it.scanCount } }
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryBrush = remember(primaryColor) {
        Brush.verticalGradient(listOf(primaryColor, primaryColor.copy(alpha = 0.45f)))
    }
    val warnBrush = remember(ext.suspicious) {
        Brush.verticalGradient(listOf(ext.suspicious, ext.suspicious.copy(alpha = 0.45f)))
    }

    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = strings.weeklySafetyTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = strings.last7DaysActivity,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.subtleText
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ext.safeContainer
            ) {
                Text(
                    text = "$totalScans ${strings.scansBadgeWord}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.safe,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            points.forEach { day ->
                val targetHeightRatio = (day.scanCount.toFloat() / maxVal.toFloat()).coerceIn(0.14f, 1f)
                val animatedRatio by animateFloatAsState(
                    targetValue = targetHeightRatio,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy),
                    label = "bar_${day.dayShortHindi}"
                )
                val barBrush = if (day.threatCount >= 2) warnBrush else primaryBrush
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "${day.scanCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.subtleText
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(20.dp)
                            .height((68 * animatedRatio).dp)
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                            .background(barBrush)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = day.dayShortHindi,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageGuardCard(
    input: String,
    isLoading: Boolean,
    result: ScanResult?,
    onInputChange: (String) -> Unit,
    onPasteAndCheck: () -> Unit,
    onCheckNow: () -> Unit,
    onCopyReply: (String) -> Unit,
    onShareReply: (String) -> Unit
) {
    val ext = LocalScamLensColors.current
    val strings = LocalAppStrings.current
    GlassCard(accentBorderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Column {
                    Text(
                        text = "Message Guard",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.messageGuardSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.subtleText
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = "AUTO-CHECK",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = input,
            onValueChange = onInputChange,
            maxLines = 3,
            placeholder = {
                Text(strings.messageGuardPlaceholder, color = ext.subtleText)
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("message_guard_input"),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.secondary,
                unfocusedBorderColor = ext.glassBorder
            )
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onPasteAndCheck,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .bouncyPress()
                    .testTag("message_guard_paste_btn"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ext.glassBorder)
            ) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.pasteAndCheckBtn, maxLines = 1)
            }

            Button(
                onClick = onCheckNow,
                enabled = !isLoading,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .bouncyPress()
                    .testTag("message_guard_verify_btn"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.generateSafeReplyBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        AnimatedVisibility(
            visible = result != null,
            enter = fadeIn() + expandVertically()
        ) {
            result?.let { guardResult ->
                val accent = when (guardResult.verdict) {
                    VerdictLevel.SAFE -> ext.safe
                    VerdictLevel.SUSPICIOUS -> ext.suspicious
                    VerdictLevel.HIGH_RISK -> ext.danger
                }
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "${guardResult.verdict.label} (${guardResult.riskScore}/100) — ${strings.safeReplyHeaderSuffix}",
                                style = MaterialTheme.typography.labelLarge,
                                color = accent,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = guardResult.safeReplyHindi,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { onCopyReply(guardResult.safeReplyHindi) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(40.dp).bouncyPress()
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(strings.copyReplyBtn)
                                }
                                Button(
                                    onClick = { onShareReply(guardResult.safeReplyHindi) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.height(40.dp).bouncyPress()
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(strings.sendReplyBtn)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
