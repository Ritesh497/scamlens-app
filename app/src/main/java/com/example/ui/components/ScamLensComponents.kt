package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AnalysisEngine
import com.example.model.AppUpdateConfig
import com.example.model.QuickCheckTab
import com.example.model.ScanResult
import com.example.model.VerdictLevel
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalScamLensColors
import kotlinx.coroutines.delay

@Composable
fun ScamLensLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 38.dp
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val shieldPath = Path().apply {
            moveTo(w * 0.5f, h * 0.06f)
            lineTo(w * 0.90f, h * 0.22f)
            lineTo(w * 0.86f, h * 0.56f)
            quadraticTo(w * 0.80f, h * 0.82f, w * 0.5f, h * 0.94f)
            quadraticTo(w * 0.20f, h * 0.82f, w * 0.14f, h * 0.56f)
            lineTo(w * 0.10f, h * 0.22f)
            close()
        }
        drawPath(
            path = shieldPath,
            brush = Brush.linearGradient(listOf(primary.copy(alpha = 0.28f), secondary.copy(alpha = 0.18f)))
        )
        drawPath(
            path = shieldPath,
            brush = Brush.linearGradient(listOf(primary, secondary)),
            style = Stroke(width = w * 0.065f)
        )
        // Magnifying lens aperture inside the shield
        val center = Offset(w * 0.48f, h * 0.48f)
        val radius = w * 0.18f
        drawCircle(
            color = primary,
            radius = radius,
            center = center,
            style = Stroke(width = w * 0.06f)
        )
        drawCircle(
            color = secondary.copy(alpha = 0.7f),
            radius = radius * 0.45f,
            center = center
        )
        drawLine(
            color = primary,
            start = Offset(center.x + radius * 0.72f, center.y + radius * 0.72f),
            end = Offset(w * 0.73f, h * 0.73f),
            strokeWidth = w * 0.07f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun ScamLensHeaderBar(
    isAiOnline: Boolean,
    onBadgeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalScamLensColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotAlpha"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ScamLensLogoMark(size = 38.dp)
            Column {
                Text(
                    text = "ScamLens",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "THREAT INTELLIGENCE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.4.sp
                )
            }
        }

        val badgeColor = if (isAiOnline) ext.safe else ext.suspicious
        val badgeBg = if (isAiOnline) ext.safeContainer else ext.suspiciousContainer
        Surface(
            onClick = onBadgeClick,
            shape = RoundedCornerShape(50),
            color = badgeBg,
            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)),
            modifier = Modifier.testTag("ai_status_badge")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .graphicsLayer { alpha = pulseAlpha }
                        .clip(CircleShape)
                        .background(badgeColor)
                )
                Text(
                    text = if (isAiOnline) "AI ON" else "RULE MODE",
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    accentBorderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = LocalScamLensColors.current
    val borderColor = accentBorderColor ?: ext.glassBorder
    val shape = RoundedCornerShape(22.dp)

    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = ext.glassCard),
            border = BorderStroke(1.dp, borderColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                content = content
            )
        }
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = ext.glassCard),
            border = BorderStroke(1.dp, borderColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                content = content
            )
        }
    }
}

@Composable
fun ProtectionScoreRing(
    score: Int,
    modifier: Modifier = Modifier,
    ringSize: Dp = 112.dp
) {
    val ext = LocalScamLensColors.current
    val animatedScore by animateIntAsState(
        targetValue = score,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "scoreInt"
    )
    val sweepFraction by animateFloatAsState(
        targetValue = (score.coerceIn(0, 100)) / 100f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "scoreSweep"
    )
    val ringColor = when {
        score >= 70 -> ext.safe
        score >= 45 -> ext.suspicious
        else -> ext.danger
    }
    val secondaryColor = MaterialTheme.colorScheme.secondary

    Box(
        modifier = modifier.size(ringSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 10.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            drawArc(
                color = ringColor.copy(alpha = 0.16f),
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(ringColor, secondaryColor, ringColor)),
                startAngle = 135f,
                sweepAngle = 270f * sweepFraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$animatedScore",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (score >= 70) "SAFE" else "ALERT",
                style = MaterialTheme.typography.labelSmall,
                color = ringColor,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScanResultCard(
    result: ScanResult,
    onCopyReport: () -> Unit,
    onShareReport: () -> Unit,
    onAskAssistant: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalScamLensColors.current
    val accentColor = when (result.verdict) {
        VerdictLevel.SAFE -> ext.safe
        VerdictLevel.SUSPICIOUS -> ext.suspicious
        VerdictLevel.HIGH_RISK -> ext.danger
    }
    val containerColor = when (result.verdict) {
        VerdictLevel.SAFE -> ext.safeContainer
        VerdictLevel.SUSPICIOUS -> ext.suspiciousContainer
        VerdictLevel.HIGH_RISK -> ext.dangerContainer
    }
    val verdictIcon = when (result.verdict) {
        VerdictLevel.SAFE -> Icons.Rounded.VerifiedUser
        VerdictLevel.SUSPICIOUS -> Icons.Rounded.WarningAmber
        VerdictLevel.HIGH_RISK -> Icons.Rounded.ErrorOutline
    }

    val animatedProgress by animateFloatAsState(
        targetValue = result.riskScore / 100f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "riskProgress"
    )

    GlassCard(
        modifier = modifier.testTag("scan_result_card"),
        accentBorderColor = accentColor.copy(alpha = 0.65f)
    ) {
        // Header row: Verdict badge + Risk Score pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(containerColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = verdictIcon,
                        contentDescription = result.verdict.label,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = result.verdict.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = accentColor,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${result.verdict.hindiLabel} • ${result.category.badgeLabel.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.subtleText
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = containerColor,
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${result.riskScore}/100",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = accentColor,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "RISK",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.subtleText
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Animated Risk Meter Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress.coerceIn(0.04f, 1f))
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(accentColor)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = result.summary,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Engine + Source Insight Pill
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (result.engine == AnalysisEngine.GEMINI_AI) Icons.Rounded.AutoAwesome else Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = result.engine.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = result.sourceInsight,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (!result.fallbackReason.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Note: ${result.fallbackReason}",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.suspicious
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = ext.glassBorder)
        Spacer(modifier = Modifier.height(12.dp))

        // Red flags breakdown
        Text(
            text = "DETECTED SIGNALS & RED FLAGS",
            style = MaterialTheme.typography.labelSmall,
            color = ext.subtleText
        )
        Spacer(modifier = Modifier.height(6.dp))
        result.redFlags.forEach { flag ->
            Row(
                modifier = Modifier.padding(vertical = 3.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (result.verdict == VerdictLevel.SAFE) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(15.dp)
                )
                Text(
                    text = flag,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // AI सलाह (Hindi Advice Box)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = containerColor.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "AI सलाह (सही कदम)",
                        style = MaterialTheme.typography.labelLarge,
                        color = accentColor,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = result.aiAdviceHindi,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Quick Actions: Copy Report & Share to SMS / WhatsApp
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onCopyReport,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("copy_report_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ext.glassBorder)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy Report",
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy Report", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            Button(
                onClick = onShareReport,
                modifier = Modifier
                    .weight(1.25f)
                    .height(48.dp)
                    .testTag("share_report_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Share to SMS or WhatsApp",
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share Alert", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (onAskAssistant != null) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onAskAssistant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("ask_assistant_about_scan"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "AI सहायक से इस बारे में पूछें",
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
fun QuickNumberUpiCard(
    selectedTab: QuickCheckTab,
    input: String,
    isLoading: Boolean,
    onSelectTab: (QuickCheckTab) -> Unit,
    onInputChange: (String) -> Unit,
    onCheckClick: () -> Unit,
    onQuickSample: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalScamLensColors.current
    GlassCard(modifier = modifier) {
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
                    imageVector = if (selectedTab == QuickCheckTab.PHONE) Icons.Rounded.Phone else Icons.Rounded.QrCode2,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Column {
                    Text(
                        text = "नंबर / UPI जांच",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Spam caller या fake UPI handle चेक करें",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.subtleText
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Toggle between फोन नंबर and UPI आईडी
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QuickCheckTab.entries.forEach { tab ->
                val active = tab == selectedTab
                Surface(
                    onClick = { onSelectTab(tab) },
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("quick_tab_${tab.name.lowercase()}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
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
                value = input,
                onValueChange = onInputChange,
                singleLine = true,
                placeholder = {
                    Text(
                        text = if (selectedTab == QuickCheckTab.PHONE) "98765 43210" else "name@upi",
                        color = ext.subtleText
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("quick_check_input"),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = ext.glassBorder
                )
            )

            Button(
                onClick = onCheckClick,
                enabled = !isLoading,
                modifier = Modifier
                    .height(54.dp)
                    .testTag("quick_check_submit"),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("जांचें", fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                onClick = { onQuickSample(true) },
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.testTag("sample_phone_chip")
            ) {
                Text(
                    text = "टेस्ट: +91 7099887766",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            Surface(
                onClick = { onQuickSample(false) },
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.testTag("sample_upi_chip")
            ) {
                Text(
                    text = "टेस्ट: cashback@ybl",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun SplashOverlay(
    visible: Boolean,
    onTimeout: () -> Unit
) {
    LaunchedEffect(visible) {
        if (visible) {
            delay(500L)
            onTimeout()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(160)),
        exit = fadeOut(animationSpec = tween(220))
    ) {
        val bgGradient = Brush.verticalGradient(
            listOf(
                MaterialTheme.colorScheme.background,
                MaterialTheme.colorScheme.surface
            )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgGradient),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ScamLensLogoMark(size = 88.dp)
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "ScamLens",
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "THREAT INTELLIGENCE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 2.4.sp
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "AI सुरक्षा सक्रिय हो रही है...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalScamLensColors.current.subtleText
                )
            }
        }
    }
}

@Composable
fun EngagingScanAnimationCard(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    val ext = LocalScamLensColors.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary

    val stages = remember {
        listOf(
            "संदेश और लिंक के पैटर्न पढ़े जा रहे हैं...",
            "Phishing, KYC और UPI फ्रॉड सिग्नेचर की जांच...",
            "AI Threat Intelligence विश्लेषण जारी है...",
            "0–100 रिस्क स्कोर तैयार हो रहा है..."
        )
    }
    var stageIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(visible) {
        if (visible) {
            stageIndex = 0
            while (true) {
                delay(750L)
                stageIndex = (stageIndex + 1) % stages.size
            }
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(160)),
        exit = fadeOut(animationSpec = tween(120))
    ) {
        val infiniteTransition = rememberInfiniteTransition(label = "radarScan")
        val sweepAngle by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "radarAngle"
        )
        val sweepBrush = remember(primary, secondary) {
            Brush.sweepGradient(
                listOf(
                    Color.Transparent,
                    primary.copy(alpha = 0.65f),
                    secondary
                )
            )
        }

        GlassCard(
            modifier = modifier.testTag("engaging_scan_animation"),
            accentBorderColor = primary.copy(alpha = 0.65f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier.size(68.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val radius = size.minDimension / 2f
                        val center = Offset(size.width / 2f, size.height / 2f)

                        drawCircle(
                            color = primary.copy(alpha = 0.18f),
                            radius = radius * 0.92f,
                            center = center,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                        drawCircle(
                            color = secondary.copy(alpha = 0.22f),
                            radius = radius * 0.56f,
                            center = center,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                        rotate(degrees = sweepAngle, pivot = center) {
                            drawArc(
                                brush = sweepBrush,
                                startAngle = 0f,
                                sweepAngle = 95f,
                                useCenter = true,
                                topLeft = Offset(center.x - radius * 0.92f, center.y - radius * 0.92f),
                                size = Size(radius * 1.84f, radius * 1.84f)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ext.safeContainer
                    ) {
                        Text(
                            text = "DEEP SCAN ACTIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.safe,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stages[stageIndex],
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "AI + Local Rule Verification",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.subtleText
                    )
                }
            }
        }
    }
}

@Composable
fun AppUpdateBanner(
    update: AppUpdateConfig,
    onUpdateNowClick: () -> Unit,
    onDismissClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalScamLensColors.current
    GlassCard(
        modifier = modifier.testTag("app_update_banner"),
        accentBorderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = "App Update Available",
                    tint = MaterialTheme.colorScheme.secondary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = update.updateTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ext.safeContainer
                    ) {
                        Text(
                            text = "v${update.latestVersionName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.safe,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = update.updateNotes,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.subtleText
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!update.forceUpdate && onDismissClick != null) {
                OutlinedButton(
                    onClick = onDismissClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("बाद में")
                }
            }
            Button(
                onClick = onUpdateNowClick,
                modifier = Modifier
                    .weight(1.3f)
                    .height(44.dp)
                    .testTag("app_update_now_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Update Now", fontWeight = FontWeight.Bold)
            }
        }
    }
}

