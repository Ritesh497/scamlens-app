package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalAppStrings
import kotlinx.coroutines.delay

private data class OnboardingBeat(
    val badge: String,
    val title: String,
    val body: String,
    val icon: ImageVector
)

private val PitchBlack = Color(0xFF000000)
private val NeonEmerald = Color(0xFF10B981)
private val BrightMintGreen = Color(0xFF34D399)

/**
 * First-Time Sign-In 9.6-second animated onboarding on deep pitch-black canvas
 * with large green "Welcome to ScamLens" typography and Accessibility + Protection highlights.
 */
@Composable
fun FirstTimeBlackGreenOnboardingOverlay(
    visible: Boolean,
    displayName: String,
    onFinished: () -> Unit
) {
    val strings = LocalAppStrings.current
    val beats = remember {
        listOf(
            OnboardingBeat(
                badge = "SCAMLENS • LATEST TECHNOLOGY",
                title = "360° फ्रॉड और फ़िशिंग सुरक्षा",
                body = "संदिग्ध SMS, नकली KYC लिंक, फ़ोन नंबर, UPI Collect और खतरनाक APK फ़ाइलों को तुरंत पहचानें।",
                icon = Icons.Rounded.Security
            ),
            OnboardingBeat(
                badge = "ACCESSIBILITY & FAMILY CARE",
                title = "बड़ा फ़ॉन्ट, हाई-कंट्रास्ट और आसान रीडिंग",
                body = "परिवार व बुज़ुर्गों के लिए 1.0x से 1.30x Live Font Scaling, स्पष्ट हाई-कंट्रास्ट बॉर्डर और पैरेंटल सेफ़्टी मोड।",
                icon = Icons.Rounded.AccessibilityNew
            ),
            OnboardingBeat(
                badge = "SCAMLENS TECHNOLOGY AI",
                title = "आपका निजी व सुरक्षित डेटा स्पेस",
                body = "हर अकाउंट का अलग डेटा (users/{userId}), ईमेल/मोबाइल पर जाँच परिणाम सूचना और 1930 साइबर मदद।",
                icon = Icons.Rounded.AutoAwesome
            )
        )
    }

    var beatIndex by remember { mutableIntStateOf(0) }
    val progressAnim = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (visible) {
            beatIndex = 0
            progressAnim.snapTo(0f)
            // Step through 3 beats over ~9.6 seconds (within 5–15 seconds spec)
            progressAnim.animateTo(
                targetValue = 0.34f,
                animationSpec = tween(durationMillis = 3200, easing = AppleEaseOutCubic)
            )
            beatIndex = 1
            progressAnim.animateTo(
                targetValue = 0.68f,
                animationSpec = tween(durationMillis = 3200, easing = AppleEaseOutCubic)
            )
            beatIndex = 2
            progressAnim.animateTo(
                targetValue = 1.0f,
                animationSpec = tween(durationMillis = 3200, easing = AppleEaseOutCubic)
            )
            delay(250L)
            onFinished()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fullSheetBottomToTopEnter(),
        exit = fullSheetTopToBottomExit()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            PitchBlack,
                            Color(0xFF02110B),
                            PitchBlack
                        )
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .testTag("first_time_onboarding_overlay")
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Row: Creator Badge + Skip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = NeonEmerald.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "by Ritesh Technology",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrightMintGreen,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    TextButton(
                        onClick = onFinished,
                        modifier = Modifier.testTag("onboarding_skip_button")
                    ) {
                        Text(
                            text = strings.skipOnboardingBtn,
                            style = MaterialTheme.typography.labelLarge,
                            color = NeonEmerald
                        )
                    }
                }

                // Center Hero: Large Green "Welcome to ScamLens" + Animated Beat Card
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ScamLensLogoMark(size = 86.dp)
                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = strings.welcomeToTitle,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 40.sp,
                            lineHeight = 46.sp
                        ),
                        color = NeonEmerald,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    val greetingSub = if (displayName.isNotBlank()) {
                        "$displayName — ${strings.welcomeGreetingSubSuffix}"
                    } else {
                        strings.welcomeGreetingSubSuffix
                    }
                    Text(
                        text = greetingSub,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color(0xFFD1FAE5),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    AnimatedContent(
                        targetState = beatIndex,
                        transitionSpec = {
                            (slideInVertically(tween(420, easing = AppleEaseOutCubic)) { it / 2 } + fadeIn(tween(260)))
                                .togetherWith(
                                    slideOutVertically(tween(220)) { -it / 3 } + fadeOut(tween(180))
                                )
                        },
                        label = "onboardingBeat"
                    ) { idx ->
                        val beat = beats[idx]
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = Color(0xFF071A12),
                            border = BorderStroke(1.2.dp, NeonEmerald.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(NeonEmerald.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = beat.icon,
                                            contentDescription = null,
                                            tint = BrightMintGreen,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Text(
                                        text = beat.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrightMintGreen
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = beat.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = beat.body,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color(0xFFA7F3D0)
                                )
                            }
                        }
                    }
                }

                // Bottom Progress
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        beats.indices.forEach { idx ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (idx <= beatIndex) NeonEmerald else Color(0xFF1F3B2E),
                                modifier = Modifier
                                    .width(if (idx == beatIndex) 28.dp else 10.dp)
                                    .height(6.dp)
                            ) {}
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { progressAnim.value },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50)),
                        color = NeonEmerald,
                        trackColor = Color(0xFF0E291D)
                    )
                }
            }
        }
    }
}

/**
 * Returning user fast (~1.8s) bottom-to-top Welcome Back toast overlay.
 */
@Composable
fun WelcomeBackOverlay(
    visible: Boolean,
    displayName: String,
    onFinished: () -> Unit
) {
    val strings = LocalAppStrings.current
    LaunchedEffect(visible) {
        if (visible) {
            delay(2100L)
            onFinished()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            animationSpec = tween(durationMillis = 360, easing = AppleEaseOutCubic)
        ) { fullHeight -> fullHeight } + fadeIn(tween(220)),
        exit = slideOutVertically(
            animationSpec = tween(durationMillis = 280, easing = AppleEaseOutCubic)
        ) { fullHeight -> fullHeight } + fadeOut(tween(180))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 92.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF061A12),
                border = BorderStroke(1.2.dp, NeonEmerald.copy(alpha = 0.7f)),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("welcome_back_overlay")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = BrightMintGreen,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.welcomeBackTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = NeonEmerald,
                            fontWeight = FontWeight.Bold
                        )
                        val subLine = if (displayName.isNotBlank()) {
                            "$displayName • ${strings.welcomeBackSubSuffix}"
                        } else {
                            strings.welcomeBackSubSuffix
                        }
                        Text(
                            text = subLine,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFD1FAE5)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Post-intro SMS Alert Consent screen asking whether ScamLens by Ritesh Technology
 * may send scan summary alerts to the user's mobile number.
 */
@Composable
fun SmsAlertConsentOverlay(
    visible: Boolean,
    mobileNumber: String,
    onAllow: () -> Unit,
    onDeny: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fullSheetBottomToTopEnter(),
        exit = fullSheetTopToBottomExit()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            PitchBlack,
                            Color(0xFF041C13),
                            PitchBlack
                        )
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp)
                .testTag("sms_consent_overlay"),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Color(0xFF071A12),
                border = BorderStroke(1.3.dp, NeonEmerald.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(NeonEmerald.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sms,
                            contentDescription = "SMS alert consent",
                            tint = BrightMintGreen,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "आपके mobile पर हम message भेज सकते हैं या नहीं?",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    val targetLine = if (mobileNumber.isNotBlank()) {
                        "नंबर: $mobileNumber"
                    } else {
                        "आपके रजिस्टर्ड मोबाइल नंबर पर"
                    }
                    Text(
                        text = "$targetLine\n\nयदि आप अनुमति देते हैं, तो संदिग्ध SMS, मोबाइल नंबर या UPI ID स्कैन का सारांश \"ScamLens by Ritesh Technology\" पहचान से भेजा/कतार में जोड़ा जाएगा। (SMS गेटवे कॉन्फ़िगर न होने पर लोकल कतार में सुरक्षित रहेगा।)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFD1FAE5),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Button(
                        onClick = onAllow,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonEmerald,
                            contentColor = Color(0xFF022014)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("sms_consent_allow_btn")
                    ) {
                        Text(
                            text = "हाँ, अनुमति दें (Allow)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onDeny,
                        border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sms_consent_deny_btn")
                    ) {
                        Text(
                            text = "नहीं, अभी नहीं (Don't Allow)",
                            color = Color(0xFFA7F3D0),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "by Ritesh Technology",
                        style = MaterialTheme.typography.labelSmall,
                        color = BrightMintGreen.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}
