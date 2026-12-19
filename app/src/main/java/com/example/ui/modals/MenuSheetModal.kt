package com.example.ui.modals

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SupervisorAccount
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AccessibilitySettings
import com.example.model.AppLanguage
import com.example.model.ChatFolderSession
import com.example.model.MenuSection
import com.example.model.NotificationPreferences
import com.example.model.ParentalControlSettings
import com.example.model.ScanCategory
import com.example.model.ScanResult
import com.example.model.SubscriptionPlan
import com.example.ui.components.AppleEaseOutCubic
import com.example.ui.components.BottomToTopReveal
import com.example.ui.components.GlassCard
import com.example.ui.components.ScamLensLogoMark
import com.example.ui.components.bouncyPress
import com.example.ui.components.fullSheetBottomToTopEnter
import com.example.ui.components.fullSheetTopToBottomExit
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalScamLensColors
import com.example.ui.theme.ScamLensThemeId
import com.example.viewmodel.ScamLensUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val COMPANY_SUPPORT_EMAIL = "riteshnexus9@gmail.com"

@Composable
fun MenuSheetModal(
    visible: Boolean,
    selectedSection: MenuSection?,
    state: ScamLensUiState,
    onSelectSection: (MenuSection?) -> Unit,
    onDismiss: () -> Unit,
    onOpenShareSheet: () -> Unit,
    onSelectSubscription: (SubscriptionPlan) -> Unit,
    onAddLinkedDevice: (String, String) -> Unit,
    onRemoveLinkedDevice: (String) -> Unit,
    onInspectLinkedMessage: (String) -> Unit,
    onSwitchGoogleAccount: () -> Unit,
    onUpdateOptionalEmail: (String) -> Unit,
    onToggleAutoScanOnPaste: (Boolean) -> Unit,
    onOpenScanDetail: (ScanResult) -> Unit,
    onOpenIntelligentAi: () -> Unit,
    onOpenSavedChatFolder: (ChatFolderSession) -> Unit = {},
    onDeleteChatFolder: (String) -> Unit = {},
    onSelectTheme: (ScamLensThemeId) -> Unit,
    onAddSafetyEvent: (String, String) -> Unit,
    onToggleSafetyEvent: (String) -> Unit,
    onDeleteSafetyEvent: (String) -> Unit,
    onUpdateNotificationPrefs: (NotificationPreferences) -> Unit,
    onClearCacheOnly: () -> Unit,
    onClearScanHistory: () -> Unit,
    onUpdateParentalControl: (ParentalControlSettings) -> Unit,
    onUpdateAccessibility: (AccessibilitySettings) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit
) {
    if (visible) {
        BackHandler {
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fullSheetBottomToTopEnter(),
        exit = fullSheetTopToBottomExit()
    ) {
        val ext = LocalScamLensColors.current
        val strings = LocalAppStrings.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("menu_sheet_modal"),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 660.dp)
            ) {
                // Top Menu Header
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.glassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (selectedSection != null) {
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.testTag("menu_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = strings.backToYouDesc,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            } else {
                                ScamLensLogoMark(size = 34.dp)
                            }
                            Column {
                                Text(
                                    text = selectedSection?.let { strings.menuTitle(it) } ?: strings.menuHeaderTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = selectedSection?.let { strings.menuSubtitle(it) } ?: "LATEST TECHNOLOGY • by Ritesh Technology",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("menu_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = strings.closeMenuDesc,
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                AnimatedContent(
                    targetState = selectedSection,
                    transitionSpec = {
                        (slideInVertically(tween(340, easing = AppleEaseOutCubic)) { it / 5 } + fadeIn(tween(220)))
                            .togetherWith(
                                slideOutVertically(tween(220)) { it / 6 } + fadeOut(tween(160))
                            )
                    },
                    modifier = Modifier.weight(1f),
                    label = "menuSectionTransition"
                ) { section ->
                    if (section == null) {
                        val orderedSections = remember { MenuSection.entries.sortedBy { it.order } }
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(
                                items = orderedSections,
                                key = { _, item -> item.name }
                            ) { index, item ->
                                BottomToTopReveal(
                                    delayMillis = (index * 16).coerceAtMost(180),
                                    offsetPx = 32f
                                ) {
                                    MenuRowCard(
                                        section = item,
                                        badgeText = menuBadgeFor(item, state),
                                        isHighlightLast = item == MenuSection.SHARE_APP,
                                        onClick = {
                                            if (item == MenuSection.SHARE_APP) {
                                                onOpenShareSheet()
                                            } else {
                                                onSelectSection(item)
                                            }
                                        }
                                    )
                                }
                            }
                            item { Spacer(modifier = Modifier.height(16.dp)) }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            item {
                                BottomToTopReveal(offsetPx = 36f) {
                                    when (section) {
                                        MenuSection.SUBSCRIBE -> SubscribePanel(state, onSelectSubscription)
                                        MenuSection.LINK_DEVICE -> LinkDevicePanel(
                                            state = state,
                                            onAddLinkedDevice = onAddLinkedDevice,
                                            onRemoveLinkedDevice = onRemoveLinkedDevice,
                                            onInspectLinkedMessage = onInspectLinkedMessage
                                        )
                                        MenuSection.ACCOUNTS_PRIVACY -> AccountsPrivacyPanel(
                                            state = state,
                                            onSwitchGoogleAccount = onSwitchGoogleAccount,
                                            onUpdateOptionalEmail = onUpdateOptionalEmail,
                                            onToggleAutoScanOnPaste = onToggleAutoScanOnPaste
                                        )
                                        MenuSection.MY_CHATS -> MyChatsHistoryGroupPanel(
                                            state = state,
                                            onOpenScanDetail = onOpenScanDetail
                                        )
                                        MenuSection.AI_MODE_CHATS -> AiModeChatsPanel(
                                            state = state,
                                            onOpenIntelligentAi = onOpenIntelligentAi,
                                            onOpenSavedChatFolder = onOpenSavedChatFolder,
                                            onDeleteChatFolder = onDeleteChatFolder
                                        )
                                        MenuSection.APPEARANCE_THEME -> AppearanceThemePanel(
                                            state = state,
                                            onSelectTheme = onSelectTheme
                                        )
                                        MenuSection.EVENTS -> EventsPanel(
                                            state = state,
                                            onAddSafetyEvent = onAddSafetyEvent,
                                            onToggleSafetyEvent = onToggleSafetyEvent,
                                            onDeleteSafetyEvent = onDeleteSafetyEvent
                                        )
                                        MenuSection.NOTIFICATIONS -> NotificationsPanel(
                                            state = state,
                                            onUpdateNotificationPrefs = onUpdateNotificationPrefs
                                        )
                                        MenuSection.STORAGE_DATA -> StorageAndDataPanel(
                                            state = state,
                                            onClearCacheOnly = onClearCacheOnly,
                                            onClearScanHistory = onClearScanHistory
                                        )
                                        MenuSection.PARENTAL_CONTROL -> ParentalControlPanel(
                                            state = state,
                                            onUpdateParentalControl = onUpdateParentalControl
                                        )
                                        MenuSection.ACCESSIBILITY -> AccessibilityPanel(
                                            state = state,
                                            onUpdateAccessibility = onUpdateAccessibility
                                        )
                                        MenuSection.APP_LANGUAGE -> AppLanguagePanel(
                                            state = state,
                                            onSelectLanguage = onSelectLanguage
                                        )
                                        MenuSection.HELP_FEEDBACK -> HelpAndFeedbackEmailOnlyPanel(
                                            state = state,
                                            onOpenIntelligentAi = onOpenIntelligentAi
                                        )
                                        MenuSection.SHARE_APP -> Unit
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun menuIconFor(section: MenuSection): ImageVector = when (section) {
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

private fun menuBadgeFor(section: MenuSection, state: ScamLensUiState): String? = when (section) {
    MenuSection.SUBSCRIBE -> state.userPrefs.subscriptionPlan.title
    MenuSection.LINK_DEVICE -> "${state.userPrefs.linkedDevices.size}/3"
    MenuSection.MY_CHATS -> "${state.scanHistory.size}"
    MenuSection.AI_MODE_CHATS -> "${state.userPrefs.chatFolders.size}"
    MenuSection.NOTIFICATIONS -> if (state.userPrefs.verdictReceipts.isNotEmpty()) "${state.userPrefs.verdictReceipts.size}" else null
    MenuSection.APP_LANGUAGE -> state.userPrefs.appLanguage.englishLabel
    MenuSection.SHARE_APP -> "Share"
    else -> null
}

@Composable
private fun MenuRowCard(
    section: MenuSection,
    badgeText: String?,
    isHighlightLast: Boolean,
    onClick: () -> Unit
) {
    val ext = LocalScamLensColors.current
    val strings = LocalAppStrings.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (isHighlightLast) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        else ext.glassCard,
        border = BorderStroke(
            width = if (ext.highContrastBorders || isHighlightLast) 1.4.dp else 1.dp,
            color = if (isHighlightLast) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else ext.glassBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .bouncyPress(0.985f)
            .testTag("menu_item_${section.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isHighlightLast) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = menuIconFor(section),
                    contentDescription = strings.menuTitle(section),
                    tint = if (isHighlightLast) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(21.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${section.order}. ${strings.menuTitle(section)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = strings.menuSubtitle(section),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.subtleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (badgeText != null) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = ext.subtleText
            )
        }
    }
}

@Composable
private fun SubscribePanel(
    state: ScamLensUiState,
    onSelectSubscription: (SubscriptionPlan) -> Unit
) {
    val ext = LocalScamLensColors.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) {
            Text(
                text = "सक्रिय सदस्यता: ${state.userPrefs.subscriptionPlan.title}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "ScamLens सदस्यता आपके खाते (${state.userPrefs.activeUser?.email?.ifBlank { state.userPrefs.activeUser.mobileNumber } ?: "Private"}) से जुड़ी है।",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText
            )
        }

        SubscriptionPlan.entries.forEach { plan ->
            val selected = plan == state.userPrefs.subscriptionPlan
            GlassCard(
                accentBorderColor = if (selected) MaterialTheme.colorScheme.primary else null
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(plan.badge, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Text(plan.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    }
                    Surface(shape = RoundedCornerShape(10.dp), color = ext.safeContainer) {
                        Text(
                            text = plan.priceLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = ext.safe,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                plan.benefits.forEach { benefit ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 3.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ext.safe, modifier = Modifier.size(16.dp))
                        Text(benefit, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { onSelectSubscription(plan) },
                    enabled = !selected,
                    modifier = Modifier.fillMaxWidth().height(46.dp).bouncyPress(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(if (selected) "सक्रिय प्लान (Active)" else "${plan.title} चुनें")
                }
            }
        }
    }
}

@Composable
private fun LinkDevicePanel(
    state: ScamLensUiState,
    onAddLinkedDevice: (String, String) -> Unit,
    onRemoveLinkedDevice: (String) -> Unit,
    onInspectLinkedMessage: (String) -> Unit
) {
    val ext = LocalScamLensColors.current
    var deviceName by remember { mutableStateOf("") }
    var sourceApp by remember { mutableStateOf("WhatsApp Web / Companion") }
    var importedChat by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(accentBorderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)) {
            Text(
                text = "कंपैनियन डिवाइस लिंक (${state.userPrefs.linkedDevices.size} / 3)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "आप अधिकतम 3 डिवाइस जोड़ सकते हैं ताकि परिवार या दूसरे फोन पर आए WhatsApp/चैट संदेशों की जांच ScamLens में तुरंत कर सकें।",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = deviceName,
                onValueChange = { deviceName = it },
                label = { Text("डिवाइस नाम (उदा. Maa Phone / Office Laptop)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = sourceApp,
                onValueChange = { sourceApp = it },
                label = { Text("स्रोत ऐप (WhatsApp / Telegram / SMS)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    if (deviceName.isNotBlank()) {
                        onAddLinkedDevice(deviceName.trim(), sourceApp.trim().ifBlank { "WhatsApp" })
                        deviceName = ""
                    }
                },
                enabled = state.userPrefs.linkedDevices.size < 3 && deviceName.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(48.dp).bouncyPress(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (state.userPrefs.linkedDevices.size >= 3) "अधिकतम 3 डिवाइस पूरे हुए" else "डिवाइस जोड़ें")
            }
        }

        if (state.userPrefs.linkedDevices.isNotEmpty()) {
            GlassCard {
                Text("लिंक किए गए डिवाइस", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                state.userPrefs.linkedDevices.forEach { dev ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(dev.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Text(dev.sourceApp, style = MaterialTheme.typography.bodyMedium, color = ext.subtleText)
                        }
                        IconButton(onClick = { onRemoveLinkedDevice(dev.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Unlink ${dev.name}", tint = ext.danger)
                        }
                    }
                }
            }
        }

        GlassCard {
            Text(
                text = "WhatsApp / लिंक किए गए चैट संदेश जांचें",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "किसी दूसरे फोन या WhatsApp चैट से मिला संदिग्ध संदेश नीचे पेस्ट करें — ScamLens तुरंत AI जांच चलाएगा।",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = importedChat,
                onValueChange = { importedChat = it },
                placeholder = { Text("WhatsApp संदेश यहाँ पेस्ट करें...", color = ext.subtleText) },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    if (importedChat.isNotBlank()) {
                        onInspectLinkedMessage(importedChat.trim())
                        importedChat = ""
                    }
                },
                enabled = importedChat.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(48.dp).bouncyPress(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("ScamLens में जांचें", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AccountsPrivacyPanel(
    state: ScamLensUiState,
    onSwitchGoogleAccount: () -> Unit,
    onUpdateOptionalEmail: (String) -> Unit,
    onToggleAutoScanOnPaste: (Boolean) -> Unit
) {
    val ext = LocalScamLensColors.current
    val user = state.userPrefs.activeUser
    var emailDraft by remember(user?.userId, user?.email) { mutableStateOf(user?.email.orEmpty()) }
    GlassCard {
        Text("अकाउंट विवरण व प्राइवेसी नियंत्रण", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(10.dp))
        Text("नाम: ${state.userPrefs.userName}", style = MaterialTheme.typography.bodyLarge)
        Text(
            text = "ईमेल: ${user?.email?.ifBlank { "वैकल्पिक (जोड़ा नहीं गया)" } ?: "वैकल्पिक (जोड़ा नहीं गया)"}",
            style = MaterialTheme.typography.bodyMedium,
            color = ext.subtleText
        )
        Text(
            text = "मोबाइल: ${user?.mobileNumber?.ifBlank { "लिंक नहीं" } ?: "लिंक नहीं"}",
            style = MaterialTheme.typography.bodyMedium,
            color = ext.subtleText
        )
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
                label = { Text("वैकल्पिक Email ID जोड़ें / अपडेट करें") },
                placeholder = { Text("name@gmail.com", color = ext.subtleText) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("menu_optional_email_input"),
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
                    .testTag("menu_save_optional_email_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Save")
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ext.safeContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("Strict Isolation Path: users/${user?.userId?.take(12) ?: "uid"}...", style = MaterialTheme.typography.labelLarge, color = ext.safe, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "आईडी A का डेटा कभी भी आईडी B में मिक्स नहीं होता। जब तक आप स्वयं डिलीट न करें, आपका सारा स्कैन व चैट डेटा सुरक्षित रहता है।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Auto-Scan on Paste", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text("पेस्ट करते ही स्वचालित सुरक्षा जाँच", style = MaterialTheme.typography.bodyMedium, color = ext.subtleText)
            }
            Switch(checked = state.userPrefs.autoScanOnPaste, onCheckedChange = onToggleAutoScanOnPaste)
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = onSwitchGoogleAccount,
            modifier = Modifier.fillMaxWidth().height(48.dp).bouncyPress(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Switch Account / Sign Out")
        }
    }
}

@Composable
private fun MyChatsHistoryGroupPanel(
    state: ScamLensUiState,
    onOpenScanDetail: (ScanResult) -> Unit
) {
    val ext = LocalScamLensColors.current
    val grouped = remember(state.scanHistory) {
        state.scanHistory.groupBy { it.category }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard {
            Text(
                text = "समूहबद्ध जांच इतिहास (${state.scanHistory.size} सत्र)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "आपके द्वारा स्कैन किए गए संदेश, लिंक, फ़ोन, UPI और QR के समूह",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText
            )
        }

        if (state.scanHistory.isEmpty()) {
            GlassCard {
                Text("अभी तक कोई स्कैन सत्र नहीं है। Scan टैब से पहला संदेश जांचें!", style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            ScanCategory.entries.forEach { cat ->
                val items = grouped[cat].orEmpty()
                if (items.isNotEmpty()) {
                    GlassCard {
                        Text(
                            text = "${cat.badgeLabel.uppercase()} (${items.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        items.take(4).forEach { scan ->
                            Surface(
                                onClick = { onOpenScanDetail(scan) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = scan.snippet,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    Text(
                                        text = "${scan.riskScore}/100",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiModeChatsPanel(
    state: ScamLensUiState,
    onOpenIntelligentAi: () -> Unit,
    onOpenSavedChatFolder: (ChatFolderSession) -> Unit,
    onDeleteChatFolder: (String) -> Unit
) {
    val ext = LocalScamLensColors.current
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)) {
            Text(
                text = "ScamLens technology AI चैट फ़ोल्डर (${state.userPrefs.chatFolders.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "हर नया चैट सत्र अपने अलग फ़ोल्डर में सेव होता है ताकि पुरानी बातचीत सुरक्षित रहे और नई चैट हमेशा खाली शुरू हो।",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onOpenIntelligentAi,
                modifier = Modifier.fillMaxWidth().height(48.dp).bouncyPress().testTag("menu_new_chat_folder_btn"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("नया चैट फ़ोल्डर शुरू करें", fontWeight = FontWeight.Bold)
            }
        }

        if (state.userPrefs.chatFolders.isEmpty()) {
            GlassCard {
                Text(
                    text = "अभी कोई सेव किया गया चैट फ़ोल्डर नहीं है। 'नया चैट फ़ोल्डर शुरू करें' दबाएं।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.subtleText
                )
            }
        } else {
            state.userPrefs.chatFolders.forEach { folder ->
                val preview = folder.messages.lastOrNull { it.isUser }?.text
                    ?: folder.messages.lastOrNull()?.text.orEmpty()
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_folder_card_${folder.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenSavedChatFolder(folder) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = folder.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${fmt.format(Date(folder.updatedAtMillis))} • ${folder.messages.size} संदेश",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.subtleText
                            )
                            if (preview.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = preview,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = { onDeleteChatFolder(folder.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete chat folder",
                                tint = ext.danger
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceThemePanel(
    state: ScamLensUiState,
    onSelectTheme: (ScamLensThemeId) -> Unit
) {
    val ext = LocalScamLensColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onSelectTheme(ScamLensThemeId.CYBER_NAVY) },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Dark Mode")
                }
                OutlinedButton(
                    onClick = { onSelectTheme(ScamLensThemeId.ARCTIC_SHIELD) },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Light Mode")
                }
            }
        }

        ScamLensThemeId.entries.forEach { themeItem ->
            val selected = themeItem == state.userPrefs.themeId
            Surface(
                onClick = { onSelectTheme(themeItem) },
                shape = RoundedCornerShape(16.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else ext.glassCard,
                border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else ext.glassBorder),
                modifier = Modifier.fillMaxWidth().bouncyPress(0.985f)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(themeItem.previewBackground)
                                .border(2.dp, themeItem.previewPrimary, CircleShape)
                        )
                        Column {
                            Text(themeItem.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(themeItem.hindiLabel, style = MaterialTheme.typography.bodyMedium, color = ext.subtleText)
                        }
                    }
                    if (selected) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun EventsPanel(
    state: ScamLensUiState,
    onAddSafetyEvent: (String, String) -> Unit,
    onToggleSafetyEvent: (String) -> Unit,
    onDeleteSafetyEvent: (String) -> Unit
) {
    val ext = LocalScamLensColors.current
    var title by remember { mutableStateOf("") }
    var schedule by remember { mutableStateOf("सप्ताह के अंत • 11:00 AM") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard {
            Text("नया सुरक्षा रिमाइंडर इवेंट बनाएं", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("इवेंट नाम (उदा. बैंक पिन जांच / परिवार जांच)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = schedule,
                onValueChange = { schedule = it },
                label = { Text("समय / दिन") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onAddSafetyEvent(title.trim(), schedule.trim().ifBlank { "दैनिक" })
                        title = ""
                    }
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(48.dp).bouncyPress(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("इवेंट सेव करें")
            }
        }

        state.userPrefs.safetyEvents.forEach { evt ->
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(evt.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text(evt.scheduleLabel, style = MaterialTheme.typography.bodyMedium, color = ext.subtleText)
                    }
                    Switch(checked = evt.enabled, onCheckedChange = { onToggleSafetyEvent(evt.id) })
                    IconButton(onClick = { onDeleteSafetyEvent(evt.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete event", tint = ext.danger)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationsPanel(
    state: ScamLensUiState,
    onUpdateNotificationPrefs: (NotificationPreferences) -> Unit
) {
    val ext = LocalScamLensColors.current
    val prefs = state.userPrefs.notificationPrefs
    val fmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard {
            Text("जाँच परिणाम व सुरक्षा अलर्ट", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "किसी भी जांच या शिकायत का पूरा परिणाम \"ScamLens by Ritesh Technology\" के नाम से आपके साइन-इन मोबाइल/ईमेल पर तुरंत नोटिफिकेशन के रूप में भेजा जाता है।",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText
            )
            Spacer(modifier = Modifier.height(10.dp))
            MenuSwitchRow(
                title = "स्कैन निर्णय नोटिफिकेशन",
                subtitle = "हर स्कैन के बाद तुरंत परिणाम सूचना",
                checked = prefs.scanVerdictAlerts,
                onCheckedChange = { onUpdateNotificationPrefs(prefs.copy(scanVerdictAlerts = it)) }
            )
            Spacer(modifier = Modifier.height(8.dp))
            MenuSwitchRow(
                title = "हाई-रिस्क चेतावनी अलर्ट",
                subtitle = "खतरनाक लिंक/APK मिलने पर प्राथमिकता सूचना",
                checked = prefs.highRiskPushAlerts,
                onCheckedChange = { onUpdateNotificationPrefs(prefs.copy(highRiskPushAlerts = it)) }
            )
            Spacer(modifier = Modifier.height(8.dp))
            MenuSwitchRow(
                title = "ईमेल व मोबाइल डिलीवरी हुक",
                subtitle = "ScamLens by Ritesh Technology से रसीद भेजें",
                checked = prefs.sendVerdictToSignedInContact,
                onCheckedChange = { onUpdateNotificationPrefs(prefs.copy(sendVerdictToSignedInContact = it)) }
            )
        }

        GlassCard {
            Text(
                text = "भेजे गए निर्णय संदेश (${state.userPrefs.verdictReceipts.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (state.userPrefs.verdictReceipts.isEmpty()) {
                Text("जब आप कोई लिंक, SMS या UPI स्कैन करेंगे, तो डिलीवरी रसीद यहाँ दिखेगी।", style = MaterialTheme.typography.bodyMedium, color = ext.subtleText)
            } else {
                state.userPrefs.verdictReceipts.take(8).forEach { r ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "ScamLens by Ritesh Technology • ${r.verdictLabel} (${r.riskScore}/100)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text("To: ${r.targetContact} • ${fmt.format(Date(r.timestampMillis))}", style = MaterialTheme.typography.labelSmall, color = ext.subtleText)
                            Text(r.summary, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageAndDataPanel(
    state: ScamLensUiState,
    onClearCacheOnly: () -> Unit,
    onClearScanHistory: () -> Unit
) {
    val ext = LocalScamLensColors.current
    val estimatedKb = (state.scanHistory.size * 4) + (state.chatMessages.size * 2) + (state.userPrefs.verdictReceipts.size * 1)
    GlassCard {
        Text("आपका स्टोरेज उपयोग (Strict Private)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Text("कुल स्कैन रिकॉर्ड: ${state.scanHistory.size}", style = MaterialTheme.typography.bodyLarge)
        Text("AI चैट संदेश: ${state.chatMessages.size}", style = MaterialTheme.typography.bodyLarge)
        Text("नोटिफिकेशन रसीद कैश: ${state.userPrefs.verdictReceipts.size}", style = MaterialTheme.typography.bodyLarge)
        Text("अनुमानित स्थानीय स्थान: ~$estimatedKb KB", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(14.dp))
        OutlinedButton(
            onClick = onClearCacheOnly,
            modifier = Modifier.fillMaxWidth().height(48.dp).bouncyPress(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("अस्थायी कैश साफ करें (History सुरक्षित रहेगी)")
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onClearScanHistory,
            modifier = Modifier.fillMaxWidth().height(48.dp).bouncyPress(),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.6f))
        ) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = ext.danger)
            Spacer(modifier = Modifier.width(6.dp))
            Text("पूरा स्कैन इतिहास मिटाएं", color = ext.danger)
        }
    }
}

@Composable
private fun ParentalControlPanel(
    state: ScamLensUiState,
    onUpdateParentalControl: (ParentalControlSettings) -> Unit
) {
    val p = state.userPrefs.parentalControl
    GlassCard {
        Text("पैरेंटल व फैमिली सेफ़्टी कंट्रोल", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(10.dp))
        MenuSwitchRow(
            title = "हाई-रिस्क लिंक ब्लॉक चेतावनी",
            subtitle = "फ़िशिंग व .xyz/.click डोमेन पर कड़ा अलर्ट",
            checked = p.blockHighRiskLinks,
            onCheckedChange = { onUpdateParentalControl(p.copy(blockHighRiskLinks = it)) }
        )
        Spacer(modifier = Modifier.height(8.dp))
        MenuSwitchRow(
            title = "APK इंस्टॉल रक्षक",
            subtitle = "व्हाट्सएप .apk फ़ाइलों पर सख्त खतरा संकेत",
            checked = p.apkInstallGuard,
            onCheckedChange = { onUpdateParentalControl(p.copy(apkInstallGuard = it)) }
        )
        Spacer(modifier = Modifier.height(8.dp))
        MenuSwitchRow(
            title = "UPI PIN सुरक्षा लॉक गाइड",
            subtitle = "पैसे प्राप्त करते समय PIN डालने से रोकथाम सलाह",
            checked = p.upiPinLockWarning,
            onCheckedChange = { onUpdateParentalControl(p.copy(upiPinLockWarning = it)) }
        )
        Spacer(modifier = Modifier.height(8.dp))
        MenuSwitchRow(
            title = "किड-सेफ़ स्ट्रिक्ट फ़िल्टर",
            subtitle = "बच्चों व बुज़ुर्गों के डिवाइस पर अतिरिक्त सुरक्षा स्तर",
            checked = p.kidSafeFilter,
            onCheckedChange = { onUpdateParentalControl(p.copy(kidSafeFilter = it)) }
        )
    }
}

@Composable
private fun AccessibilityPanel(
    state: ScamLensUiState,
    onUpdateAccessibility: (AccessibilitySettings) -> Unit
) {
    val ext = LocalScamLensColors.current
    val acc = state.userPrefs.accessibility
    val scaleOptions = listOf(1.0f to "1.0x मानक", 1.15f to "1.15x बड़ा", 1.30f to "1.30x बहुत बड़ा")

    GlassCard {
        Text("पढ़ने में आसानी व एक्सेसिबिलिटी", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "फ़ॉन्ट आकार व हाई-कंट्रास्ट बॉर्डर तुरंत पूरे ScamLens ऐप में लागू होते हैं।",
            style = MaterialTheme.typography.bodyMedium,
            color = ext.subtleText
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            scaleOptions.forEach { (scale, label) ->
                val selected = kotlin.math.abs(acc.fontScaleMultiplier - scale) < 0.04f
                Surface(
                    onClick = { onUpdateAccessibility(acc.copy(fontScaleMultiplier = scale)) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.weight(1f).height(48.dp).bouncyPress()
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        MenuSwitchRow(
            title = "हाई-कंट्रास्ट कार्ड बॉर्डर",
            subtitle = "कम रोशनी या कमजोर दृष्टि के लिए स्पष्ट बॉर्डर",
            checked = acc.highContrastBorders,
            onCheckedChange = { onUpdateAccessibility(acc.copy(highContrastBorders = it)) }
        )
        Spacer(modifier = Modifier.height(8.dp))
        MenuSwitchRow(
            title = "वॉइस-फ्रेंडली सरल सारांश",
            subtitle = "स्क्रीन रीडर व TalkBack के अनुकूल छोटे वाक्य",
            checked = acc.voiceAssistSummary,
            onCheckedChange = { onUpdateAccessibility(acc.copy(voiceAssistSummary = it)) }
        )
    }
}

@Composable
private fun AppLanguagePanel(
    state: ScamLensUiState,
    onSelectLanguage: (AppLanguage) -> Unit
) {
    val ext = LocalScamLensColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AppLanguage.entries.forEach { lang ->
            val selected = lang == state.userPrefs.appLanguage
            Surface(
                onClick = { onSelectLanguage(lang) },
                shape = RoundedCornerShape(16.dp),
                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else ext.glassCard,
                border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else ext.glassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .bouncyPress(0.985f)
                    .testTag("language_option_${lang.code}")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(lang.nativeLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(lang.welcomePhrase, style = MaterialTheme.typography.bodyMedium, color = ext.subtleText)
                    }
                    if (selected) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected language", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun HelpAndFeedbackEmailOnlyPanel(
    state: ScamLensUiState,
    onOpenIntelligentAi: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalScamLensColors.current
    var userEmail by remember { mutableStateOf(state.userPrefs.activeUser?.email.orEmpty()) }
    var feedbackText by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(accentBorderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)) {
            Text(
                text = "आधिकारिक ईमेल सहायता (Email-Only Support)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Ritesh Technology से सीधे केवल ईमेल द्वारा संपर्क करें। कोई सीधा सहायता फ़ोन नंबर साझा नहीं किया जाता।",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText
            )
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.AlternateEmail, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(COMPANY_SUPPORT_EMAIL, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = userEmail,
                onValueChange = { userEmail = it },
                label = { Text("आपका ईमेल (Your Email)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = ext.glassBorder
                )
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = feedbackText,
                onValueChange = { feedbackText = it },
                label = { Text("समस्या या सुझाव लिखें (Feedback / Question)") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    val body = "From: $userEmail\nUID: ${state.userPrefs.activeUser?.userId ?: "guest"}\n\n$feedbackText"
                    val emailIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$COMPANY_SUPPORT_EMAIL")).apply {
                        putExtra(Intent.EXTRA_SUBJECT, "ScamLens Support / Feedback — ${userEmail.ifBlank { "User" }}")
                        putExtra(Intent.EXTRA_TEXT, body)
                    }
                    try {
                        context.startActivity(emailIntent)
                    } catch (_: Exception) {
                        Toast.makeText(context, "ईमेल ऐप उपलब्ध नहीं है: $COMPANY_SUPPORT_EMAIL", Toast.LENGTH_LONG).show()
                    }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp).bouncyPress().testTag("help_send_email_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.AlternateEmail, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Email Support भेजें", fontWeight = FontWeight.Bold)
            }
        }

        OutlinedButton(
            onClick = onOpenIntelligentAi,
            modifier = Modifier.fillMaxWidth().height(48.dp).bouncyPress(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("ScamLens technology AI से मदद लें")
        }
    }
}

@Composable
private fun MenuSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = LocalScamLensColors.current.subtleText)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
