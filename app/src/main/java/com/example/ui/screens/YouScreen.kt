package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SupervisorAccount
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.model.AppUpdateConfig
import com.example.model.MenuSection
import com.example.model.VerdictLevel
import com.example.ui.components.AppUpdateBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.bouncyPress
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalScamLensColors
import com.example.ui.theme.ScamLensThemeId
import com.example.viewmodel.ScamLensUiState

@Composable
fun YouScreen(
    state: ScamLensUiState,
    onUpdateName: (String) -> Unit,
    onUpdateOptionalEmail: (String) -> Unit,
    onSelectTheme: (ScamLensThemeId) -> Unit,
    onToggleAutoScanOnPaste: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    onSwitchAccountClick: () -> Unit,
    onRetryAdminSync: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onUpdateNow: (AppUpdateConfig) -> Unit,
    onReplayIntro: () -> Unit,
    onOpenMenuSection: (MenuSection) -> Unit,
    onOpenShareApp: () -> Unit,
    onUpdateSmsAlertConsent: (Boolean) -> Unit = {},
    onSaveWebsiteIngestUrl: (String) -> Unit = {},
    onTestWebsiteConnection: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val ext = LocalScamLensColors.current
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val activeUser = state.userPrefs.activeUser

    var nameDraft by remember(activeUser?.userId) { mutableStateOf(state.userPrefs.userName) }
    var emailDraft by remember(activeUser?.userId) { mutableStateOf(activeUser?.email.orEmpty()) }
    var websiteUrlDraft by remember(state.userPrefs.websiteIngestUrlOverride) {
        mutableStateOf(state.userPrefs.websiteIngestUrlOverride)
    }
    val highRiskCount = remember(state.scanHistory) { state.scanHistory.count { it.verdict == VerdictLevel.HIGH_RISK } }
    val safeCount = remember(state.scanHistory) { state.scanHistory.count { it.verdict == VerdictLevel.SAFE } }

    LaunchedEffect(state.userPrefs.userName) {
        nameDraft = state.userPrefs.userName
    }
    LaunchedEffect(activeUser?.email) {
        val currentEmail = activeUser?.email.orEmpty()
        if (currentEmail.isNotBlank()) {
            emailDraft = currentEmail
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. User Profile, Account Space (users/{userId}) & Google Switcher Card
            item {
                GlassCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_ai_guardian_1797076303778),
                            contentDescription = "User Guardian Avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            val youGreeting = if (state.userPrefs.userName.isNotBlank()) {
                                "${state.userPrefs.appLanguage.homeGreetingPrefix}, ${state.userPrefs.userName}"
                            } else {
                                state.userPrefs.appLanguage.homeGreetingPrefix
                            }
                            Text(
                                text = youGreeting,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (activeUser != null) {
                                val contactLine = listOf(
                                    activeUser.mobileNumber.takeIf { it.isNotBlank() },
                                    activeUser.email.ifBlank { strings.optionalEmailLabel }
                                ).filterNotNull().joinToString(" • ")
                                Text(
                                    text = contactLine,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.subtleText
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = strings.privateSpaceBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (activeUser.syncedToAdmin) ext.safeContainer else ext.suspiciousContainer
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (activeUser.syncedToAdmin) Icons.Rounded.CloudDone else Icons.Rounded.CloudUpload,
                                                contentDescription = null,
                                                tint = if (activeUser.syncedToAdmin) ext.safe else ext.suspicious,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = if (activeUser.syncedToAdmin) strings.profileSyncedBadge else strings.syncPendingBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (activeUser.syncedToAdmin) ext.safe else ext.suspicious
                                            )
                                        }
                                    }
                                    if (state.pendingEmailReminderBadge) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = ext.suspiciousContainer
                                        ) {
                                            Text(
                                                text = "Email बाकी",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ext.suspicious,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onSwitchAccountClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .bouncyPress()
                                .testTag("switch_account_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.switchAccountSignOutBtn)
                        }
                        if (activeUser != null && !activeUser.syncedToAdmin && activeUser.email.isNotBlank()) {
                            Button(
                                onClick = onRetryAdminSync,
                                modifier = Modifier
                                    .height(48.dp)
                                    .bouncyPress()
                                    .testTag("retry_admin_sync_btn"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(strings.syncNowBtn)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = nameDraft,
                            onValueChange = { nameDraft = it },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                            label = { Text(strings.displayNameLabel) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("you_name_input"),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = ext.glassBorder
                            )
                        )
                        Button(
                            onClick = { onUpdateName(nameDraft) },
                            modifier = Modifier
                                .height(54.dp)
                                .bouncyPress()
                                .testTag("save_name_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(strings.saveBtn)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = emailDraft,
                            onValueChange = { emailDraft = it },
                            singleLine = true,
                            leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                            label = { Text(strings.optionalEmailLabel) },
                            placeholder = { Text("name@gmail.com", color = ext.subtleText) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("optional_email_input"),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = ext.glassBorder
                            )
                        )
                        Button(
                            onClick = { onUpdateOptionalEmail(emailDraft) },
                            modifier = Modifier
                                .height(54.dp)
                                .bouncyPress()
                                .testTag("save_optional_email_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(strings.saveBtn)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMiniCard(
                            label = strings.totalScansStat,
                            value = "${state.scanHistory.size}",
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniCard(
                            label = strings.scamsBlockedStat,
                            value = "$highRiskCount",
                            color = ext.danger,
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniCard(
                            label = strings.safeStat,
                            value = "$safeCount",
                            color = ext.safe,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 2. App Version & User-Triggered Updates
            item {
                state.availableUpdate?.let { update ->
                    AppUpdateBanner(
                        update = update,
                        onUpdateNowClick = { onUpdateNow(update) },
                        onDismissClick = null
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                GlassCard {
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
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Column {
                                Text(
                                    text = strings.appVersionUpdatesTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Current: v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.subtleText
                                )
                            }
                        }

                        Button(
                            onClick = onCheckForUpdates,
                            enabled = !state.isCheckingUpdates,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(42.dp)
                                .bouncyPress()
                                .testTag("check_updates_button")
                        ) {
                            if (state.isCheckingUpdates) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text(strings.checkUpdateBtn)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = ext.glassBorder)
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = onReplayIntro,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .bouncyPress()
                            .testTag("replay_intro_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayCircleOutline,
                            contentDescription = strings.replayIntroBtn,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${strings.replayIntroBtn} — ${strings.replayIntroSubtitle}",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // 3. Theme Switcher (5 Themes)
            item {
                GlassCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = strings.themeSwitcherTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.themeSwitcherSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.subtleText
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScamLensThemeId.entries.forEach { themeItem ->
                            val selected = themeItem == state.userPrefs.themeId
                            Surface(
                                onClick = { onSelectTheme(themeItem) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else ext.glassBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bouncyPress(0.985f)
                                    .testTag("theme_option_${themeItem.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(themeItem.previewBackground)
                                                .border(2.dp, themeItem.previewPrimary, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(12.dp)
                                                    .clip(CircleShape)
                                                    .background(themeItem.previewPrimary)
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = themeItem.displayName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = themeItem.hindiLabel,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = ext.subtleText
                                            )
                                        }
                                    }

                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected theme",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Protection Controls
            item {
                GlassCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = strings.preferencesTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    SettingSwitchRow(
                        title = strings.autoScanPasteTitle,
                        subtitle = strings.autoScanPasteSubtitle,
                        checked = state.userPrefs.autoScanOnPaste,
                        onCheckedChange = onToggleAutoScanOnPaste,
                        tag = "switch_auto_scan"
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedButton(
                        onClick = onClearHistory,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .bouncyPress()
                            .testTag("you_clear_history_btn"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.5f))
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = ext.danger)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.clearScanHistoryBtn, color = ext.danger)
                    }
                }
            }

            // 4b. SMS Security Alert Consent ("ScamLens by Ritesh Technology")
            item {
                GlassCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sms,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "SMS सुरक्षा अलर्ट अनुमति",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "पहचान: \"ScamLens by Ritesh Technology\" • कतार में रसीदें: ${state.userPrefs.smsAlertQueue.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.subtleText
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingSwitchRow(
                        title = "संदिग्ध स्कैन पर मोबाइल SMS अलर्ट",
                        subtitle = if (state.userPrefs.smsAlertConsent == true) {
                            "अनुमति चालू है (SMS गेटवे कॉन्फ़िगर न होने पर लोकल कतार में सेव होगा)"
                        } else {
                            "अनुमति बंद है — ऑन करने पर SMS अलर्ट सारांश कतार में जाएगा"
                        },
                        checked = state.userPrefs.smsAlertConsent == true,
                        onCheckedChange = onUpdateSmsAlertConsent,
                        tag = "switch_sms_alert_consent"
                    )
                }
            }

            // 4c. Dynamic Website Connection (HTTPS Endpoint Config & Test)
            item {
                GlassCard(accentBorderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudUpload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Website Connection (HTTPS Endpoint)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "अपना नया HTTPS एंडपॉइंट दर्ज करें (जैसे https://<your-domain>/api/login-events)।",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.subtleText
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = websiteUrlDraft,
                        onValueChange = { websiteUrlDraft = it },
                        singleLine = true,
                        label = { Text("Website Ingest HTTPS URL") },
                        placeholder = { Text("https://example.com/api/login-events", color = ext.subtleText) },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.secondary,
                            unfocusedBorderColor = ext.glassBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("website_url_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onSaveWebsiteIngestUrl(websiteUrlDraft) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .bouncyPress()
                                .testTag("website_url_save_btn"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Save URL")
                        }
                        Button(
                            onClick = { onTestWebsiteConnection(websiteUrlDraft) },
                            enabled = !state.isTestingWebsiteConnection,
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                                .bouncyPress()
                                .testTag("website_url_test_btn"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (state.isTestingWebsiteConnection) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text("Test Connection", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    val statusLine = state.websiteConnectionStatus
                        ?: if (state.userPrefs.websiteIngestUrlOverride.isBlank()) {
                            "नया Website HTTPS URL सेट करना बाकी है"
                        } else {
                            "सक्रिय URL: ${state.userPrefs.websiteIngestUrlOverride}"
                        }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = statusLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (statusLine.startsWith("कनेक्शन सफल")) ext.safe else ext.subtleText,
                        modifier = Modifier.testTag("website_connection_status_text")
                    )
                }
            }

            // 5. National Cyber Crime Helpline Card
            item {
                GlassCard(accentBorderColor = ext.danger.copy(alpha = 0.45f)) {
                    Text(
                        text = strings.cyberHelplineTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.cyberHelplineDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.subtleText
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:1930"))
                            context.startActivity(dialIntent)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.danger,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .bouncyPress()
                            .testTag("call_1930_button")
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.call1930Btn, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 6. Scrollable 14-Item ScamLens Menu (inside You tab, Share Your App at #14)
            item {
                GlassCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)) {
                    Text(
                        text = strings.menuSectionHeader,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = strings.menuSectionSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.subtleText
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    val orderedMenu = remember { MenuSection.entries.sortedBy { it.order } }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        orderedMenu.forEach { item ->
                            val isShareLast = item == MenuSection.SHARE_APP
                            val badgeText = when (item) {
                                MenuSection.SUBSCRIBE -> state.userPrefs.subscriptionPlan.title
                                MenuSection.LINK_DEVICE -> "${state.userPrefs.linkedDevices.size}/3"
                                MenuSection.MY_CHATS -> "${state.scanHistory.size}"
                                MenuSection.AI_MODE_CHATS -> "${state.userPrefs.chatFolders.size}"
                                MenuSection.NOTIFICATIONS -> if (state.userPrefs.verdictReceipts.isNotEmpty()) "${state.userPrefs.verdictReceipts.size}" else null
                                MenuSection.APP_LANGUAGE -> state.userPrefs.appLanguage.englishLabel
                                MenuSection.SHARE_APP -> "Share"
                                else -> null
                            }

                            Surface(
                                onClick = {
                                    if (isShareLast) onOpenShareApp() else onOpenMenuSection(item)
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = if (isShareLast) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                border = BorderStroke(
                                    width = if (ext.highContrastBorders || isShareLast) 1.4.dp else 1.dp,
                                    color = if (isShareLast) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f) else ext.glassBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bouncyPress(0.985f)
                                    .testTag("you_menu_item_${item.name.lowercase()}")
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(
                                                    if (isShareLast) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.surface
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = youMenuIconFor(item),
                                                contentDescription = strings.menuTitle(item),
                                                tint = if (isShareLast) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${item.order}. ${strings.menuTitle(item)}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = strings.menuSubtitle(item),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ext.subtleText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (badgeText != null) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.surface
                                            ) {
                                                Text(
                                                    text = badgeText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = ext.subtleText
                                        )
                                    }

                                    if (isShareLast) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = strings.sharePlatformsPreviewLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        YouSharePlatformsStrip()
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                RiteshTechnologyBioFooter()
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

private fun youMenuIconFor(section: MenuSection): ImageVector = when (section) {
    MenuSection.SUBSCRIBE -> Icons.Rounded.WorkspacePremium
    MenuSection.LINK_DEVICE -> Icons.Rounded.Devices
    MenuSection.ACCOUNTS_PRIVACY -> Icons.Rounded.ManageAccounts
    MenuSection.MY_CHATS -> Icons.Rounded.Forum
    MenuSection.AI_MODE_CHATS -> Icons.Rounded.AutoAwesome
    MenuSection.APPEARANCE_THEME -> Icons.Rounded.Palette
    MenuSection.EVENTS -> Icons.Rounded.EventAvailable
    MenuSection.NOTIFICATIONS -> Icons.Rounded.NotificationsActive
    MenuSection.STORAGE_DATA -> Icons.Rounded.Storage
    MenuSection.PARENTAL_CONTROL -> Icons.Rounded.SupervisorAccount
    MenuSection.ACCESSIBILITY -> Icons.Rounded.AccessibilityNew
    MenuSection.APP_LANGUAGE -> Icons.Rounded.Language
    MenuSection.HELP_FEEDBACK -> Icons.AutoMirrored.Rounded.HelpOutline
    MenuSection.SHARE_APP -> Icons.Rounded.Share
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun YouSharePlatformsStrip() {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // WhatsApp
        ShareBrandMiniPill(label = "WhatsApp") {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF25D366)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = "WhatsApp", tint = Color.White, modifier = Modifier.size(13.dp))
            }
        }
        // Facebook
        ShareBrandMiniPill(label = "Facebook") {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1877F2)),
                contentAlignment = Alignment.Center
            ) {
                Text("f", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            }
        }
        // Instagram
        ShareBrandMiniPill(label = "Instagram") {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFFFEDA75), Color(0xFFD62976), Color(0xFF4F5BD5))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(13.dp)) {
                    drawRoundRect(
                        color = Color.White,
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                    drawCircle(
                        color = Color.White,
                        radius = size.minDimension * 0.22f,
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                }
            }
        }
        // Snapchat
        ShareBrandMiniPill(label = "Snapchat") {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFFFFFC00)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(13.dp)) {
                    drawCircle(
                        color = Color.White,
                        radius = size.minDimension * 0.34f,
                        center = Offset(size.width / 2f, size.height * 0.44f)
                    )
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(size.width * 0.22f, size.height * 0.45f),
                        size = Size(size.width * 0.56f, size.height * 0.36f),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                }
            }
        }
        // SMS
        ShareBrandMiniPill(label = "SMS") {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF10B981)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Sms, contentDescription = "SMS", tint = Color.White, modifier = Modifier.size(13.dp))
            }
        }
        // Email
        ShareBrandMiniPill(label = "Email") {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0284C7)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.AlternateEmail, contentDescription = "Email", tint = Color.White, modifier = Modifier.size(13.dp))
            }
        }
    }
}

@Composable
private fun ShareBrandMiniPill(
    label: String,
    badge: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalScamLensColors.current.glassBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            badge()
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun StatMiniCard(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = color,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = LocalScamLensColors.current.subtleText
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = LocalScamLensColors.current.subtleText
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag)
        )
    }
}
