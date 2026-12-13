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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.model.AppUpdateConfig
import com.example.model.VerdictLevel
import com.example.ui.components.AppUpdateBanner
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalScamLensColors
import com.example.ui.theme.ScamLensThemeId
import com.example.viewmodel.ScamLensUiState

@Composable
fun YouScreen(
    state: ScamLensUiState,
    onUpdateName: (String) -> Unit,
    onSelectTheme: (ScamLensThemeId) -> Unit,
    onToggleAutoScanOnPaste: (Boolean) -> Unit,
    onTogglePreferRuleMode: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    onSwitchAccountClick: () -> Unit,
    onRetryAdminSync: () -> Unit,
    onUpdateAdminUrl: (String) -> Unit,
    onCheckForUpdates: () -> Unit,
    onUpdateNow: (AppUpdateConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalScamLensColors.current
    val context = LocalContext.current
    val activeUser = state.userPrefs.activeUser

    var nameDraft by remember(activeUser?.userId) { mutableStateOf(state.userPrefs.userName) }
    var adminUrlDraft by remember(state.userPrefs.adminApiBaseUrl) { mutableStateOf(state.userPrefs.adminApiBaseUrl) }
    val highRiskCount = remember(state.scanHistory) { state.scanHistory.count { it.verdict == VerdictLevel.HIGH_RISK } }
    val safeCount = remember(state.scanHistory) { state.scanHistory.count { it.verdict == VerdictLevel.SAFE } }

    LaunchedEffect(state.userPrefs.userName) {
        nameDraft = state.userPrefs.userName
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
            // 1. User Profile, Account Space (users/{userId}) & Switcher Card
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
                            Text(
                                text = "नमस्ते, ${state.userPrefs.userName}",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (activeUser != null) {
                                Text(
                                    text = "${activeUser.email} • ${activeUser.mobileNumber}",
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
                                            text = "users/${activeUser.userId}",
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
                                                text = if (activeUser.syncedToAdmin) "Admin Synced" else "Pending Sync",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (activeUser.syncedToAdmin) ext.safe else ext.suspicious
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
                                .height(46.dp)
                                .testTag("switch_account_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Switch Account / ID")
                        }
                        if (activeUser != null && !activeUser.syncedToAdmin) {
                            Button(
                                onClick = onRetryAdminSync,
                                modifier = Modifier
                                    .height(46.dp)
                                    .testTag("retry_admin_sync_btn"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Sync Now")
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
                            label = { Text("आपका नाम (Display Name)") },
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
                                .testTag("save_name_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Save")
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMiniCard(
                            label = "कुल स्कैन",
                            value = "${state.scanHistory.size}",
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniCard(
                            label = "घोटाले रोके",
                            value = "$highRiskCount",
                            color = ext.danger,
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniCard(
                            label = "सुरक्षित",
                            value = "$safeCount",
                            color = ext.safe,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 2. App Update Control (Controlled from Admin Website)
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
                                    text = "App Version & Updates",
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
                                .testTag("check_updates_button")
                        ) {
                            if (state.isCheckingUpdates) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text("Check Update")
                            }
                        }
                    }
                }
            }

            // 3. Admin Website Connection
            item {
                GlassCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Admin Website Connection",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "अपना निजी Admin सर्वर URL सेट या अपडेट करें",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.subtleText
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = adminUrlDraft,
                        onValueChange = { adminUrlDraft = it },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Public, contentDescription = null) },
                        label = { Text("Admin Website URL") },
                        placeholder = { Text("https://your-admin-site.com", color = ext.subtleText) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_url_input"),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = ext.glassBorder
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { onUpdateAdminUrl(adminUrlDraft) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("save_admin_url_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save Admin URL & Check Updates")
                    }
                }
            }

            // 4. Theme Switcher (5 Themes)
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
                                text = "Theme Switcher (5 Themes)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "अपनी पसंद का डैशबोर्ड थीम चुनें",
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

            // 5. Protection Controls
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
                            text = "सुरक्षा सेटिंग्स (Preferences)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    SettingSwitchRow(
                        title = "Auto-Scan on Paste",
                        subtitle = "पेस्ट करने पर तुरंत स्कैन शुरू करें",
                        checked = state.userPrefs.autoScanOnPaste,
                        onCheckedChange = onToggleAutoScanOnPaste,
                        tag = "switch_auto_scan"
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    SettingSwitchRow(
                        title = "Offline Rule Mode",
                        subtitle = "केवल लोकल नियम-आधारित इंजन चलाएं (AI बंद)",
                        checked = state.userPrefs.preferRuleMode,
                        onCheckedChange = onTogglePreferRuleMode,
                        tag = "switch_rule_mode"
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = onClearHistory,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("you_clear_history_btn"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.5f))
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = ext.danger)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("स्कैन फोल्डर इतिहास मिटाएं", color = ext.danger)
                    }
                }
            }

            // 6. National Cyber Crime Helpline Card
            item {
                GlassCard(accentBorderColor = ext.danger.copy(alpha = 0.45f)) {
                    Text(
                        text = "साइबर ठगी होने पर तुरंत मदद",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "अगर किसी फ्रॉड में पैसे कट गए हैं, तो पहले 1 घंटे (Golden Hour) में राष्ट्रीय हेल्पलाइन 1930 पर कॉल करें या cybercrime.gov.in पर रिपोर्ट करें।",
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
                            .testTag("call_1930_button")
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("1930 Cyber Helpline पर कॉल करें", fontWeight = FontWeight.Bold)
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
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
