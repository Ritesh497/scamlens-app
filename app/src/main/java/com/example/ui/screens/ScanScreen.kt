package com.example.ui.screens

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.HistoryFilter
import com.example.model.InputTab
import com.example.model.QuickCheckTab
import com.example.model.ScanResult
import com.example.model.VerdictLevel
import com.example.ui.components.BottomToTopReveal
import com.example.ui.components.EngagingScanAnimationCard
import com.example.ui.components.GlassCard
import com.example.ui.components.QuickNumberUpiCard
import com.example.ui.components.ScanResultCard
import com.example.ui.components.bouncyPress
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalScamLensColors
import com.example.viewmodel.ScamLensUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val scanRowDateFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat =
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
}

@Composable
fun ScanScreen(
    state: ScamLensUiState,
    onSelectInputTab: (InputTab) -> Unit,
    onInputChange: (String) -> Unit,
    onCheckScam: () -> Unit,
    onPasteFromClipboard: (String) -> Unit,
    onOpenQrScanner: () -> Unit,
    onApplySample: (InputTab, String) -> Unit,
    onSelectQuickTab: (QuickCheckTab) -> Unit,
    onQuickInputChange: (String) -> Unit,
    onQuickSubmit: () -> Unit,
    onQuickSample: (Boolean) -> Unit,
    onCopyReport: (ScanResult) -> Unit,
    onShareReport: (ScanResult) -> Unit,
    onAskAssistantAbout: (ScanResult) -> Unit,
    onSelectHistoryFilter: (HistoryFilter) -> Unit,
    onOpenHistoryDetail: (ScanResult) -> Unit,
    onDeleteScan: (Long) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalScamLensColors.current
    val strings = LocalAppStrings.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { pickedUri ->
            scope.launch {
                val formatted = withContext(Dispatchers.IO) {
                    var fileName = "unknown_file"
                    var fileSizeKb = 0L
                    context.contentResolver.query(pickedUri, null, null, null, null)?.use { cursor ->
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (cursor.moveToFirst()) {
                            if (nameIdx >= 0) fileName = cursor.getString(nameIdx) ?: fileName
                            if (sizeIdx >= 0) fileSizeKb = cursor.getLong(sizeIdx) / 1024L
                        }
                    }
                    val mime = context.contentResolver.getType(pickedUri) ?: "application/octet-stream"
                    if (fileSizeKb > 0) {
                        "$fileName (Size: ${fileSizeKb} KB, Type: $mime)"
                    } else {
                        "$fileName (Type: $mime)"
                    }
                }
                onSelectInputTab(InputTab.FILE)
                onInputChange(formatted)
            }
        }
    }

    val filteredHistory = remember(state.scanHistory, state.historyFilter) {
        when (state.historyFilter) {
            HistoryFilter.ALL -> state.scanHistory
            HistoryFilter.HIGH_RISK -> state.scanHistory.filter { it.verdict == VerdictLevel.HIGH_RISK }
            HistoryFilter.SUSPICIOUS -> state.scanHistory.filter { it.verdict == VerdictLevel.SUSPICIOUS }
            HistoryFilter.SAFE -> state.scanHistory.filter { it.verdict == VerdictLevel.SAFE }
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(state.isScanning, state.latestScanResult?.timestampMillis) {
        if (state.isScanning || state.latestScanResult != null) {
            listState.animateScrollToItem(1)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Main Threat Scanner Card
            item {
                BottomToTopReveal(offsetPx = 42f) {
                    GlassCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)) {
                    Text(
                        text = strings.aiThreatScannerTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.aiThreatScannerSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.subtleText
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // 3 Input Tabs: Text / Link / File
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        InputTab.entries.forEach { tab ->
                            val selected = tab == state.scannerTab
                            val icon = when (tab) {
                                InputTab.TEXT -> Icons.Rounded.TextFields
                                InputTab.LINK -> Icons.Rounded.Link
                                InputTab.FILE -> Icons.Rounded.Description
                            }
                            Surface(
                                onClick = { onSelectInputTab(tab) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("scanner_tab_${tab.name.lowercase()}"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = strings.inputTabLabel(tab),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val placeholder = when (state.scannerTab) {
                        InputTab.TEXT -> "Paste a suspicious SMS, email or message..."
                        InputTab.LINK -> "https://suspicious-link.xyz/verify-kyc"
                        InputTab.FILE -> "e.g. SBI_KYC_Update.apk or Challan.pdf.exe"
                    }

                    OutlinedTextField(
                        value = state.scannerInput,
                        onValueChange = onInputChange,
                        minLines = 3,
                        maxLines = 6,
                        placeholder = { Text(placeholder, color = ext.subtleText) },
                        trailingIcon = {
                            if (state.scannerInput.isNotEmpty()) {
                                IconButton(onClick = { onInputChange("") }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Clear input")
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("scanner_main_input"),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = ext.glassBorder
                        )
                    )

                    if (state.scannerTab == InputTab.FILE) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .bouncyPress()
                                .testTag("pick_file_metadata_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.AttachFile, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.pickDeviceFileBtn)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Primary CTA: Check for Scam
                    Button(
                        onClick = onCheckScam,
                        enabled = !state.isScanning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .bouncyPress()
                            .testTag("check_scam_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        if (state.isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(strings.scanningNowBtn, fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.checkForScamBtn, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Secondary Row: पेस्ट करें & QR स्कैन
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val text = clipboard.getText()?.text.orEmpty()
                                onPasteFromClipboard(text)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .bouncyPress()
                                .testTag("paste_and_scan_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, ext.glassBorder)
                        ) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.pasteBtn)
                        }

                        OutlinedButton(
                            onClick = onOpenQrScanner,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .bouncyPress()
                                .testTag("open_qr_scan_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
                        ) {
                            Icon(
                                Icons.Rounded.QrCodeScanner,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.qrScanBtn, color = MaterialTheme.colorScheme.secondary)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = strings.oneTapSamplesTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.subtleText
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    // 1-Tap Test Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SampleChip(
                            label = strings.sampleScamChip,
                            accentColor = ext.danger,
                            tag = "sample_scam_chip",
                            onClick = {
                                onApplySample(
                                    InputTab.TEXT,
                                    "Dear SBI Customer, your YONO account & PAN KYC is suspended! Click http://sbi-kyc-update.xyz/verify and share OTP within 2 hours or account will be blocked."
                                )
                            }
                        )
                        SampleChip(
                            label = strings.sampleLotteryChip,
                            accentColor = ext.suspicious,
                            tag = "sample_lottery_chip",
                            onClick = {
                                onApplySample(
                                    InputTab.TEXT,
                                    "CONGRATULATIONS! You have won Rs 25,00,000 in KBC WhatsApp Lottery! Send Rs 2,500 processing fee to cashback-winner@ybl or call +92 3001234567 immediately."
                                )
                            }
                        )
                        SampleChip(
                            label = strings.sampleSafeChip,
                            accentColor = ext.safe,
                            tag = "sample_safe_chip",
                            onClick = {
                                onApplySample(
                                    InputTab.TEXT,
                                    "Your Amazon order #408-9211820 has been delivered at reception. Track safely in the Amazon app or amazon.in. We never ask for OTP or UPI PIN."
                                )
                            }
                        )
                    }
                }
                }
            }

            // 2. Engaging Cyber Radar Scan Animation + Result Card
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    EngagingScanAnimationCard(visible = state.isScanning || state.isQuickChecking)

                    AnimatedVisibility(
                        visible = !state.isScanning && !state.isQuickChecking && state.latestScanResult != null,
                        enter = fadeIn() + expandVertically(
                            animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy)
                        ),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        state.latestScanResult?.let { result ->
                            ScanResultCard(
                                result = result,
                                onCopyReport = { onCopyReport(result) },
                                onShareReport = { onShareReport(result) },
                                onAskAssistant = { onAskAssistantAbout(result) }
                            )
                        }
                    }
                }
            }

            // 3. Quick Number / UPI Checker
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

            // 4. Scan Folder (स्कैन फोल्डर)
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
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
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${strings.scanFolderTitle} (${state.scanHistory.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        if (state.scanHistory.isNotEmpty()) {
                            TextButton(onClick = onClearHistory) {
                                Text(strings.clearAllBtn, color = ext.danger)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HistoryFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = state.historyFilter == filter,
                                onClick = { onSelectHistoryFilter(filter) },
                                label = { Text(strings.historyFilterLabel(filter)) }
                            )
                        }
                    }
                }
            }

            if (filteredHistory.isEmpty()) {
                item {
                    GlassCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = ext.subtleText,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = strings.emptyFolderTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.emptyFolderDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.subtleText
                            )
                        }
                    }
                }
            } else {
                items(filteredHistory, key = { it.id }) { item ->
                    ScanHistoryRow(
                        item = item,
                        onClick = { onOpenHistoryDetail(item) },
                        onDelete = { onDeleteScan(item.id) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SampleChip(
    label: String,
    accentColor: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = accentColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        modifier = Modifier.bouncyPress().testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = accentColor,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun ScanHistoryRow(
    item: ScanResult,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val ext = LocalScamLensColors.current
    val accent = when (item.verdict) {
        VerdictLevel.SAFE -> ext.safe
        VerdictLevel.SUSPICIOUS -> ext.suspicious
        VerdictLevel.HIGH_RISK -> ext.danger
    }
    val timeText = remember(item.timestampMillis) {
        scanRowDateFormatter.get()?.format(Date(item.timestampMillis)).orEmpty()
    }

    GlassCard(
        onClick = onClick,
        accentBorderColor = accent.copy(alpha = 0.3f),
        modifier = Modifier.testTag("history_item_${item.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = item.category.badgeLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.subtleText
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "${item.riskScore}/100",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete scan",
                        tint = ext.subtleText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = item.snippet,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = item.summary,
            style = MaterialTheme.typography.bodyMedium,
            color = ext.subtleText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
