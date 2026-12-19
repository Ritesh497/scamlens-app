package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.auth.InAppOtpChallenge
import com.example.auth.PhoneValidationResult
import com.example.auth.createInAppOtpChallenge
import com.example.auth.launchInteractiveGoogleSignIn
import com.example.auth.normalizePhoneForOtp
import com.example.auth.sendPhoneOtp
import com.example.auth.validateMobileForOtp
import com.example.auth.verifyInAppOtp
import com.example.auth.verifyPhoneOtpCode
import com.example.notifications.WelcomeMessageNotifier
import com.example.ui.components.GlassCard
import com.example.ui.components.ScamLensLogoMark
import com.example.ui.components.bouncyPress
import com.example.ui.theme.LocalScamLensColors
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.delay

private enum class AuthScreenMode {
    CHOOSER,
    PHONE_OTP
}

/**
 * Primary Entry Auth Screen:
 * Shows ONLY 2 crisp options on launch:
 * 1) "Mobile Number से Sign In"
 * 2) "Email से Sign In"
 * "by Ritesh Technology" bio signature at bottom.
 */
@Composable
fun GoogleAuthScreen(
    onAuthSuccess: () -> Unit,
    onMobileSessionSignedIn: (normalizedPhone: String) -> Unit = {},
    onPreserveMobileDraft: (String) -> Unit = {},
    credentialManager: CredentialManager? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalScamLensColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val resolvedCredentialManager = credentialManager ?: remember(context) { CredentialManager.create(context) }

    var authMode by remember { mutableStateOf(AuthScreenMode.CHOOSER) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Phone sign-in & 6-digit OTP state (live SMS or ScamLens by Ritesh Technology in-app OTP fallback)
    var phoneInput by remember { mutableStateOf("") }
    var otpInput by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var inAppChallenge by remember { mutableStateOf<InAppOtpChallenge?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var resendCooldownSec by remember { mutableIntStateOf(0) }

    val hasActiveOtpStep = verificationId != null || inAppChallenge != null

    LaunchedEffect(hasActiveOtpStep, resendCooldownSec) {
        if (hasActiveOtpStep && resendCooldownSec > 0) {
            delay(1000L)
            resendCooldownSec -= 1
        }
    }

    val bgColor = MaterialTheme.colorScheme.background
    val surfaceColor = MaterialTheme.colorScheme.surface
    val bgGradient = remember(bgColor, surfaceColor) {
        Brush.verticalGradient(
            listOf(
                bgColor,
                surfaceColor.copy(alpha = 0.85f),
                bgColor
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgGradient)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            ScamLensLogoMark(size = 76.dp)
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "ScamLens",
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "LATEST TECHNOLOGY",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 2.4.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "हर अकाउंट के लिए अलग सुरक्षित स्पेस और तुरंत स्कैम सुरक्षा",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(22.dp))

            AnimatedContent(
                targetState = authMode,
                transitionSpec = {
                    fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                        fadeOut(spring(stiffness = Spring.StiffnessMediumLow))
                },
                label = "authModeTransition"
            ) { mode ->
                when (mode) {
                    AuthScreenMode.CHOOSER -> {
                        GlassCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                            Text(
                                text = "ScamLens में साइन इन करें",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "जारी रखने के लिए नीचे दिए 2 में से एक विकल्प चुनें",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.subtleText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(18.dp))

                            AuthErrorBanner(errorMessage = errorMessage)

                            // Option 1: Mobile Number Sign-In
                            Button(
                                onClick = {
                                    errorMessage = null
                                    verificationId = null
                                    inAppChallenge = null
                                    otpInput = ""
                                    authMode = AuthScreenMode.PHONE_OTP
                                },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .bouncyPress()
                                    .testTag("more_sign_in_options_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhoneAndroid,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Mobile Number से Sign In",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Option 2: Email Sign-In
                            OutlinedButton(
                                onClick = {
                                    errorMessage = null
                                    isLoading = true
                                    launchInteractiveGoogleSignIn(
                                        context = context,
                                        credentialManager = resolvedCredentialManager,
                                        scope = scope,
                                        onAuthSuccess = {
                                            isLoading = false
                                            onAuthSuccess()
                                        },
                                        onAuthCancelled = {
                                            isLoading = false
                                        },
                                        onAuthError = { msg ->
                                            isLoading = false
                                            errorMessage = msg
                                        }
                                    )
                                },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .bouncyPress()
                                    .testTag("google_sign_in_button")
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.2.dp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text("Email से Sign In हो रहा है...", fontWeight = FontWeight.Bold)
                                } else {
                                    Icon(
                                        Icons.Rounded.Email,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Email से Sign In",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    AuthScreenMode.PHONE_OTP -> {
                        GlassCard(accentBorderColor = ext.safe.copy(alpha = 0.5f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(ext.safeContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Sms,
                                        contentDescription = null,
                                        tint = ext.safe,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "मोबाइल नंबर से साइन इन",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "बिना Email के केवल मोबाइल नंबर और 6-अंकों के OTP से सुरक्षित साइन इन करें",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ext.subtleText
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            AuthErrorBanner(errorMessage = errorMessage)

                            if (!hasActiveOtpStep) {
                                OutlinedTextField(
                                    value = phoneInput,
                                    onValueChange = {
                                        phoneInput = it
                                        onPreserveMobileDraft(it)
                                        errorMessage = null
                                    },
                                    singleLine = true,
                                    leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null) },
                                    label = { Text("Mobile Number (+91 / 10 अंक)") },
                                    placeholder = { Text("+91 98765 43210", color = ext.subtleText) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("phone_auth_input"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = ext.safe,
                                        unfocusedBorderColor = ext.glassBorder
                                    )
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                Button(
                                    onClick = {
                                        val validation = validateMobileForOtp(phoneInput)
                                        val normalized = when (validation) {
                                            is PhoneValidationResult.Valid -> validation.normalizedE164
                                            is PhoneValidationResult.Rejected -> {
                                                errorMessage = validation.reason
                                                return@Button
                                            }
                                        }
                                        onPreserveMobileDraft(normalized)
                                        errorMessage = null
                                        otpInput = ""
                                        isLoading = true
                                        sendPhoneOtp(
                                            context = context,
                                            rawPhone = normalized,
                                            resendToken = null,
                                            scope = scope,
                                            onCodeSent = { vId, token ->
                                                isLoading = false
                                                inAppChallenge = null
                                                verificationId = vId
                                                resendToken = token
                                                resendCooldownSec = 30
                                            },
                                            onAutoVerified = {
                                                isLoading = false
                                                onAuthSuccess()
                                            },
                                            onInAppOtpFallback = { challenge ->
                                                isLoading = false
                                                verificationId = null
                                                inAppChallenge = challenge
                                                resendCooldownSec = 20
                                            },
                                            onError = { err ->
                                                isLoading = false
                                                errorMessage = err
                                            }
                                        )
                                    },
                                    enabled = !isLoading && phoneInput.isNotBlank(),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .bouncyPress()
                                        .testTag("send_otp_button")
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text("6-Digit OTP तैयार हो रहा है...", fontWeight = FontWeight.Bold)
                                    } else {
                                        Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("6-Digit OTP भेजें (बिना Email)", fontWeight = FontWeight.Bold)
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Email अनिवार्य नहीं है — आप चाहें तो बाद में Accounts / Profile से Email जोड़ सकते हैं",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.subtleText,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                val formattedTarget = inAppChallenge?.phoneNumber
                                    ?: normalizePhoneForOtp(phoneInput)
                                    ?: phoneInput

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = ext.safeContainer,
                                    border = BorderStroke(1.dp, ext.safe.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                        Text(
                                            text = if (inAppChallenge?.isSimulatedLocalVerification == true) {
                                                "LOCAL / SIMULATED VERIFICATION • वास्तविक SIM सत्यापन नहीं"
                                            } else {
                                                "ScamLens by Ritesh Technology • OTP सत्यापन"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (inAppChallenge?.isSimulatedLocalVerification == true) ext.suspicious else ext.safe,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        val challenge = inAppChallenge
                                        if (challenge != null) {
                                            Text(
                                                text = challenge.noticeMessage,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(1.dp, ext.safe.copy(alpha = 0.65f)),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("in_app_otp_banner")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Column {
                                                        Text(
                                                            text = "$formattedTarget के लिए OTP",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = ext.subtleText
                                                        )
                                                        Text(
                                                            text = "नीचे यह 6-अंकों का कोड दर्ज करें",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = ext.safe
                                                        )
                                                    }
                                                    Text(
                                                        text = challenge.code,
                                                        style = MaterialTheme.typography.titleLarge,
                                                        color = ext.safe,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        letterSpacing = 3.sp,
                                                        modifier = Modifier.testTag("in_app_otp_code_value")
                                                    )
                                                }
                                            }
                                        } else {
                                            Text(
                                                text = "6-अंकों का SMS OTP भेजा गया: $formattedTarget",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = ext.safe,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = otpInput,
                                    onValueChange = { next ->
                                        otpInput = next.filter { it.isDigit() }.take(6)
                                        errorMessage = null
                                    },
                                    singleLine = true,
                                    leadingIcon = { Icon(Icons.Rounded.Password, contentDescription = null) },
                                    label = { Text("6-Digit OTP दर्ज करें") },
                                    placeholder = { Text("123456", color = ext.subtleText) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("otp_code_input"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = ext.safe,
                                        unfocusedBorderColor = ext.glassBorder
                                    )
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                Button(
                                    onClick = {
                                        errorMessage = null
                                        val vId = verificationId
                                        val challenge = inAppChallenge
                                        if (vId != null) {
                                            isLoading = true
                                            verifyPhoneOtpCode(
                                                verificationId = vId,
                                                otpCode = otpInput,
                                                scope = scope,
                                                onSuccess = {
                                                    isLoading = false
                                                    onAuthSuccess()
                                                },
                                                onError = { err ->
                                                    isLoading = false
                                                    errorMessage = err
                                                }
                                            )
                                        } else if (challenge != null) {
                                            verifyInAppOtp(challenge, otpInput)
                                                .onSuccess { verifiedNumber ->
                                                    onMobileSessionSignedIn(verifiedNumber)
                                                }
                                                .onFailure { err ->
                                                    errorMessage = err.message ?: "OTP गलत है — कृपया जांचें"
                                                }
                                        }
                                    },
                                    enabled = !isLoading && otpInput.length == 6,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .bouncyPress()
                                        .testTag("verify_otp_button")
                                ) {
                                    if (isLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text("OTP वेरीफ़ाई हो रहा है...", fontWeight = FontWeight.Bold)
                                    } else {
                                        Text("वेरीफ़ाई करें और साइन इन करें", fontWeight = FontWeight.Bold)
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(
                                        onClick = {
                                            verificationId = null
                                            inAppChallenge = null
                                            otpInput = ""
                                            errorMessage = null
                                        },
                                        enabled = !isLoading,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text("नंबर बदलें")
                                    }

                                    TextButton(
                                        onClick = {
                                            errorMessage = null
                                            otpInput = ""
                                            val validation = validateMobileForOtp(phoneInput)
                                            val normalized = when (validation) {
                                                is PhoneValidationResult.Valid -> validation.normalizedE164
                                                is PhoneValidationResult.Rejected -> {
                                                    errorMessage = validation.reason
                                                    return@TextButton
                                                }
                                            }
                                            if (inAppChallenge != null && resendToken == null) {
                                                val refreshed = createInAppOtpChallenge(
                                                    normalizedPhone = normalized,
                                                    reasonNotice = inAppChallenge?.noticeMessage
                                                        ?: "स्थानीय / सिमुलेटेड वेरिफिकेशन: नया 6-अंकों का स्थानीय OTP जारी किया गया है (यह असली SIM कैरियर सत्यापन नहीं है)।"
                                                )
                                                WelcomeMessageNotifier.showInAppOtpNotification(context, normalized, refreshed.code)
                                                inAppChallenge = refreshed
                                                resendCooldownSec = 20
                                            } else {
                                                isLoading = true
                                                sendPhoneOtp(
                                                    context = context,
                                                    rawPhone = normalized,
                                                    resendToken = resendToken,
                                                    scope = scope,
                                                    onCodeSent = { vId, token ->
                                                        isLoading = false
                                                        inAppChallenge = null
                                                        verificationId = vId
                                                        resendToken = token
                                                        resendCooldownSec = 30
                                                    },
                                                    onAutoVerified = {
                                                        isLoading = false
                                                        onAuthSuccess()
                                                    },
                                                    onInAppOtpFallback = { fallback ->
                                                        isLoading = false
                                                        verificationId = null
                                                        inAppChallenge = fallback
                                                        resendCooldownSec = 20
                                                    },
                                                    onError = { err ->
                                                        isLoading = false
                                                        errorMessage = err
                                                    }
                                                )
                                            }
                                        },
                                        enabled = !isLoading && resendCooldownSec == 0,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = if (resendCooldownSec > 0) "Resend (${resendCooldownSec}s)" else "Resend OTP"
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    errorMessage = null
                                    verificationId = null
                                    inAppChallenge = null
                                    otpInput = ""
                                    authMode = AuthScreenMode.CHOOSER
                                },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, ext.glassBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .bouncyPress()
                                    .testTag("back_to_email_login_btn")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("साइन इन विकल्पों पर वापस जाएं")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            RiteshTechnologyBioFooter()
        }
    }
}

/**
 * Onboarding Step after Email/Google Sign-In when mobile number is missing.
 */
@Composable
fun MobileOnboardingScreen(
    verifiedEmail: String,
    defaultDisplayName: String,
    initialMobile: String = "",
    isSubmitting: Boolean,
    errorMessage: String?,
    onSubmitMobile: (mobileNumber: String, displayName: String) -> Unit,
    onSwitchGoogleAccount: () -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalScamLensColors.current
    var mobile by remember(initialMobile) { mutableStateOf(initialMobile) }
    var displayName by remember(defaultDisplayName) { mutableStateOf(defaultDisplayName) }

    val bgGradient = Brush.verticalGradient(
        listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
            MaterialTheme.colorScheme.background
        )
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgGradient)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            ScamLensLogoMark(size = 64.dp)
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "प्रोफ़ाइल पूरी करें",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "सुरक्षा सिंक के लिए अपना मोबाइल नंबर दर्ज करें",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.subtleText,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))

            GlassCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.safeContainer,
                    border = BorderStroke(1.dp, ext.safe.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = ext.safe,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Verified Email Account",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.safe,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = verifiedEmail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = displayName,
                    onValueChange = {
                        displayName = it
                        onClearError()
                    },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    label = { Text("आपका नाम (Display Name)") },
                    placeholder = { Text("अपना पूरा नाम लिखें", color = ext.subtleText) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_name_input"),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = ext.glassBorder
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = mobile,
                    onValueChange = {
                        mobile = it
                        onClearError()
                    },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null) },
                    label = { Text("Mobile Number") },
                    placeholder = { Text("+91 98765 43210", color = ext.subtleText) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_mobile_input"),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = ext.glassBorder
                    )
                )

                AuthErrorBanner(errorMessage = errorMessage, topSpacing = 10)

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = { onSubmitMobile(mobile, displayName) },
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .bouncyPress()
                        .testTag("onboarding_submit_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("सुरक्षित प्रोफ़ाइल बन रही है...", fontWeight = FontWeight.Bold)
                    } else {
                        Text("जारी रखें", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onSwitchGoogleAccount,
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, ext.glassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .bouncyPress()
                        .testTag("switch_google_account_onboarding_btn")
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("दूसरा अकाउंट चुनें")
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            RiteshTechnologyBioFooter()
        }
    }
}

@Composable
private fun AuthErrorBanner(
    errorMessage: String?,
    topSpacing: Int = 0
) {
    val ext = LocalScamLensColors.current
    AnimatedVisibility(
        visible = !errorMessage.isNullOrBlank(),
        enter = fadeIn() + slideInVertically(),
        exit = fadeOut() + slideOutVertically()
    ) {
        errorMessage?.let { err ->
            Column {
                if (topSpacing > 0) Spacer(modifier = Modifier.height(topSpacing.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ext.dangerContainer,
                    border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.danger,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun RiteshTechnologyBioFooter(modifier: Modifier = Modifier) {
    val ext = LocalScamLensColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ritesh_technology_bio_footer"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "by Ritesh Technology",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
        Text(
            text = "AI Threat Intelligence & Family Cyber-Safety",
            style = MaterialTheme.typography.labelSmall,
            color = ext.subtleText
        )
    }
}
