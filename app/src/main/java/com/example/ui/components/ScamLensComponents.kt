package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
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
import androidx.compose.ui.input.pointer.pointerInput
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
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalScamLensColors
import kotlinx.coroutines.delay

val AppleEaseOutCubic = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

fun bottomToTopScreenEnter(durationMillis: Int = 360): EnterTransition =
    slideInVertically(
        animationSpec = tween(durationMillis = durationMillis, easing = AppleEaseOutCubic)
    ) { fullHeight -> (fullHeight * 0.14f).toInt().coerceAtLeast(88) } +
        fadeIn(animationSpec = tween(durationMillis = (durationMillis * 0.65f).toInt()))

fun fullSheetBottomToTopEnter(): EnterTransition =
    slideInVertically(
        animationSpec = spring(
            dampingRatio = 0.86f,
            stiffness = Spring.StiffnessMediumLow
        )
    ) { fullHeight -> fullHeight } +
        fadeIn(animationSpec = tween(durationMillis = 220, easing = AppleEaseOutCubic))

fun fullSheetTopToBottomExit(): ExitTransition =
    slideOutVertically(
        animationSpec = tween(durationMillis = 260, easing = FastOutLinearInEasing)
    ) { fullHeight -> fullHeight } +
        fadeOut(animationSpec = tween(durationMillis = 180))

@Composable
fun BottomToTopReveal(
    modifier: Modifier = Modifier,
    delayMillis: Int = 0,
    offsetPx: Float = 44f,
    content: @Composable () -> Unit
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (delayMillis > 0) delay(delayMillis.toLong())
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 380, easing = AppleEaseOutCubic)
        )
    }
    Box(
        modifier = modifier.graphicsLayer {
            val p = progress.value
            alpha = p
            translationY = (1f - p) * offsetPx
        }
    ) {
        content()
    }
}

/**
 * Apple/iOS-grade spring press micro-interaction that never blocks clicks or scroll gestures.
 */
fun Modifier.bouncyPress(pressedScale: Float = 0.97f): Modifier = composed {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "bouncyPressScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    waitForUpOrCancellation()
                    pressed = false
                }
            }
        }
}

@Composable
fun ScamLensLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 38.dp
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val fillBrush = remember(primary, secondary) {
        Brush.linearGradient(listOf(primary.copy(alpha = 0.28f), secondary.copy(alpha = 0.18f)))
    }
    val strokeBrush = remember(primary, secondary) {
        Brush.linearGradient(listOf(primary, secondary))
    }
    val shieldPath = remember { Path() }
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        shieldPath.reset()
        shieldPath.moveTo(w * 0.5f, h * 0.06f)
        shieldPath.lineTo(w * 0.90f, h * 0.22f)
        shieldPath.lineTo(w * 0.86f, h * 0.56f)
        shieldPath.quadraticTo(w * 0.80f, h * 0.82f, w * 0.5f, h * 0.94f)
        shieldPath.quadraticTo(w * 0.20f, h * 0.82f, w * 0.14f, h * 0.56f)
        shieldPath.lineTo(w * 0.10f, h * 0.22f)
        shieldPath.close()
        drawPath(
            path = shieldPath,
            brush = fillBrush
        )
        drawPath(
            path = shieldPath,
            brush = strokeBrush,
            style = Stroke(width = w * 0.065f)
        )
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

/**
 * Clean header bar with custom ScamLens mark, "LATEST TECHNOLOGY", creator badge, and Menu button.
 */
@Composable
fun ScamLensHeaderBar(
    onMenuClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalScamLensColors.current
    val strings = LocalAppStrings.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            ScamLensLogoMark(size = 38.dp)
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "ScamLens",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "by Ritesh Technology",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = ext.subtleText,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = strings.headerTagline,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.4.sp
                )
            }
        }

        if (onMenuClick != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, ext.glassBorder)
            ) {
                IconButton(
                    onClick = onMenuClick,
                    modifier = Modifier
                        .bouncyPress(0.92f)
                        .testTag("header_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = "Open ScamLens Menu",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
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
    val strokeWidth = if (ext.highContrastBorders) 1.6.dp else 1.dp
    val shape = RoundedCornerShape(22.dp)

    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth().bouncyPress(0.985f),
            shape = shape,
            colors = CardDefaults.cardColors(containerColor = ext.glassCard),
            border = BorderStroke(strokeWidth, borderColor),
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
            border = BorderStroke(strokeWidth, borderColor),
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
    val strings = LocalAppStrings.current
    val animatedScore by animateIntAsState(
        targetValue = score,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "scoreInt"
    )
    val sweepFraction by animateFloatAsState(
        targetValue = (score.coerceIn(0, 100)) / 100f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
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
                text = if (score >= 70) strings.safeLabel else strings.alertLabel,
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
    val strings = LocalAppStrings.current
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
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "riskProgress"
    )

    GlassCard(
        modifier = modifier.testTag("scan_result_card"),
        accentBorderColor = accentColor.copy(alpha = 0.65f)
    ) {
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
                        imageVector = if (result.engine != AnalysisEngine.RULE_FALLBACK) Icons.Rounded.AutoAwesome else Icons.Rounded.Shield,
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

        Text(
            text = strings.detectedSignalsHeader,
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
                        text = strings.aiAdviceHeader,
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onCopyReport,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .bouncyPress()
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
                Text(strings.copyReportBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            Button(
                onClick = onShareReport,
                modifier = Modifier
                    .weight(1.25f)
                    .height(48.dp)
                    .bouncyPress()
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
                Text(strings.shareAlertBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (onAskAssistant != null) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onAskAssistant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .bouncyPress()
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
                    text = strings.askIntelligentAiBtn,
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
    val strings = LocalAppStrings.current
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
                        text = strings.quickCheckTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.quickCheckSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.subtleText
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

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
                        .bouncyPress()
                        .testTag("quick_tab_${tab.name.lowercase()}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = strings.quickTabLabel(tab),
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
                    .bouncyPress()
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
                    Text(strings.quickCheckBtn, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                onClick = { onQuickSample(true) },
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.bouncyPress().testTag("sample_phone_chip")
            ) {
                Text(
                    text = "${strings.testChipPrefix} +91 7099887766",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            Surface(
                onClick = { onQuickSample(false) },
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.bouncyPress().testTag("sample_upi_chip")
            ) {
                Text(
                    text = "${strings.testChipPrefix} cashback@ybl",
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
    val logoRise = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (visible) {
            logoRise.snapTo(0f)
            logoRise.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = AppleEaseOutCubic)
            )
            delay(360L)
            onTimeout()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(160)),
        exit = fadeOut(animationSpec = tween(260, easing = AppleEaseOutCubic))
    ) {
        val bgColor = MaterialTheme.colorScheme.background
        val surfaceColor = MaterialTheme.colorScheme.surface
        val bgGradient = remember(bgColor, surfaceColor) {
            Brush.verticalGradient(
                listOf(
                    Color(0xFF000000),
                    bgColor,
                    surfaceColor
                )
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgGradient),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    val p = logoRise.value
                    alpha = p
                    translationY = (1f - p) * 140f
                    val s = 0.88f + (0.12f * p)
                    scaleX = s
                    scaleY = s
                }
            ) {
                ScamLensLogoMark(size = 92.dp)
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "ScamLens",
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "LATEST TECHNOLOGY",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 2.4.sp
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "by Ritesh Technology",
                    style = MaterialTheme.typography.labelLarge,
                    color = LocalScamLensColors.current.subtleText
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "ScamLens technology AI सक्रिय हो रहा है...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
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
                            text = LocalAppStrings.current.deepScanActive,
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
                        text = "AI + Local Threat Engine",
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
                        .height(44.dp)
                        .bouncyPress(),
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
                    .bouncyPress()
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
