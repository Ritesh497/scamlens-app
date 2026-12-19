package com.example.ui.screens

import android.app.DatePickerDialog
import android.util.Patterns
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.auth.PhoneValidationResult
import com.example.auth.validateMobileForOtp
import com.example.ui.components.GlassCard
import com.example.ui.components.ScamLensLogoMark
import com.example.ui.components.bouncyPress
import com.example.ui.theme.LocalScamLensColors
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale

enum class OnboardingStep {
    MOBILE_REQUIRED,
    NAME,
    BIRTH_DATE,
    DISCOVERY,
    EMAIL_OPTIONAL
}

data class OnboardingRotationConfig(
    val isMobilePrimaryFlow: Boolean,
    val resumeEmailOnly: Boolean = false,
    val initialName: String = "",
    val initialBirthDate: String = "",
    val initialDiscovery: String = "",
    val initialMobile: String = "",
    val initialEmail: String = ""
)

private val DISCOVERY_PRESETS = listOf(
    "YouTube",
    "AI tools",
    "WhatsApp",
    "Instagram",
    "Friend"
)

private const val DISCOVERY_TYPEWRITER_PROMPT =
    "Hello, आपको कैसे पता चला कि आपको इस app के बारे में जानकारी कहाँ से मिली?"

/**
 * Multi-screen animated onboarding rotation:
 * Each step animates out and the next step rotates in on a separate screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingFlowScreen(
    config: OnboardingRotationConfig,
    isSubmitting: Boolean,
    externalError: String?,
    onCompleteRotation: (
        displayName: String,
        birthDate: String,
        discoverySource: String,
        mobileNumber: String,
        email: String,
        emailSkipped: Boolean
    ) -> Unit,
    onSwitchAccount: () -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalScamLensColors.current
    val context = LocalContext.current

    val steps = remember(config.isMobilePrimaryFlow, config.resumeEmailOnly) {
        when {
            config.resumeEmailOnly -> listOf(OnboardingStep.EMAIL_OPTIONAL)
            config.isMobilePrimaryFlow -> listOf(
                OnboardingStep.NAME,
                OnboardingStep.BIRTH_DATE,
                OnboardingStep.DISCOVERY,
                OnboardingStep.EMAIL_OPTIONAL
            )
            else -> listOf(
                OnboardingStep.MOBILE_REQUIRED,
                OnboardingStep.NAME,
                OnboardingStep.BIRTH_DATE,
                OnboardingStep.DISCOVERY
            )
        }
    }

    var currentIndex by remember(steps) { mutableStateOf(0) }
    var nameInput by remember(config.initialName) { mutableStateOf(config.initialName) }
    var birthDateInput by remember(config.initialBirthDate) { mutableStateOf(config.initialBirthDate) }
    var discoveryPreset by remember(config.initialDiscovery) { mutableStateOf(config.initialDiscovery) }
    var showMoreDiscovery by remember { mutableStateOf(false) }
    var customDiscoveryInput by remember { mutableStateOf("") }
    var mobileInput by remember(config.initialMobile) { mutableStateOf(config.initialMobile) }
    var emailInput by remember(config.initialEmail) { mutableStateOf(config.initialEmail) }
    var localError by remember { mutableStateOf<String?>(null) }

    val activeStep = steps.getOrElse(currentIndex) { steps.last() }
    val displayError = localError ?: externalError
    val progress = (currentIndex + 1).toFloat() / steps.size.coerceAtLeast(1).toFloat()

    val bgGradient = Brush.verticalGradient(
        listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            MaterialTheme.colorScheme.background
        )
    )

    fun advanceOrFinish(finalEmail: String = emailInput, skippedEmail: Boolean = false) {
        localError = null
        onClearError()
        if (currentIndex < steps.lastIndex) {
            currentIndex += 1
        } else {
            val chosenDiscovery = if (showMoreDiscovery && customDiscoveryInput.isNotBlank()) {
                customDiscoveryInput.trim()
            } else {
                discoveryPreset.trim()
            }
            onCompleteRotation(
                nameInput.trim(),
                birthDateInput.trim(),
                chosenDiscovery,
                mobileInput.trim(),
                finalEmail.trim().lowercase(),
                skippedEmail
            )
        }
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
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            ScamLensLogoMark(size = 56.dp)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "ScamLens",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (config.resumeEmailOnly) {
                    "Email अनुस्मारक (आप Skip भी कर सकते हैं)"
                } else {
                    "चरण ${currentIndex + 1} / ${steps.size}"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth(0.7f)
                    .height(5.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = ext.glassBorder
            )
            Spacer(modifier = Modifier.height(22.dp))

            AnimatedContent(
                targetState = activeStep,
                transitionSpec = {
                    (slideInHorizontally(tween(340)) { it / 2 } + fadeIn(tween(300))) togetherWith
                        (slideOutHorizontally(tween(260)) { -it / 2 } + fadeOut(tween(220)))
                },
                label = "onboardingStepRotation"
            ) { step ->
                GlassCard(accentBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                    when (step) {
                        OnboardingStep.MOBILE_REQUIRED -> {
                            Text(
                                text = "आपका Mobile Number क्या है?",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Email से साइन इन के बाद सुरक्षा अलर्ट और धोखाधड़ी सूचना के लिए वास्तविक मोबाइल नंबर अनिवार्य है।",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.subtleText
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            OutlinedTextField(
                                value = mobileInput,
                                onValueChange = {
                                    mobileInput = it
                                    localError = null
                                    onClearError()
                                },
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null) },
                                label = { Text("Mobile Number (+91 / 10 अंक)") },
                                placeholder = { Text("अपना असली 10 अंकों का नंबर", color = ext.subtleText) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = ext.glassBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("rotation_mobile_input")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            InlineOnboardingError(displayError)
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    when (val res = validateMobileForOtp(mobileInput)) {
                                        is PhoneValidationResult.Valid -> {
                                            mobileInput = res.normalizedE164
                                            advanceOrFinish()
                                        }
                                        is PhoneValidationResult.Rejected -> {
                                            localError = res.reason
                                        }
                                    }
                                },
                                enabled = !isSubmitting,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .bouncyPress()
                                    .testTag("rotation_next_btn")
                            ) {
                                Text("आगे बढ़ें", fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }

                        OnboardingStep.NAME -> {
                            Text(
                                text = "आपका नाम क्या है? आप कौन हैं?",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "हम आपको आपके वास्तविक नाम से संबोधित करेंगे।",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.subtleText
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            OutlinedTextField(
                                value = nameInput,
                                onValueChange = {
                                    nameInput = it
                                    localError = null
                                },
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                label = { Text("आपका पूरा नाम") },
                                placeholder = { Text("अपना नाम लिखें", color = ext.subtleText) },
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = ext.glassBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("rotation_name_input")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            InlineOnboardingError(displayError)
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    if (nameInput.trim().length < 2) {
                                        localError = "कृपया कम से कम 2 अक्षरों का अपना वास्तविक नाम लिखें।"
                                    } else {
                                        advanceOrFinish()
                                    }
                                },
                                enabled = !isSubmitting,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .bouncyPress()
                                    .testTag("rotation_next_btn")
                            ) {
                                Text("आगे बढ़ें", fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }

                        OnboardingStep.BIRTH_DATE -> {
                            Text(
                                text = "आपकी जन्म तिथि (Birth Date) क्या है?",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "उम्र के अनुसार परिवार और साइबर सुरक्षा अनुभव बेहतर बनाने के लिए।",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.subtleText
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            OutlinedButton(
                                onClick = {
                                    val cal = Calendar.getInstance()
                                    val dialog = DatePickerDialog(
                                        context,
                                        { _, year, month, dayOfMonth ->
                                            birthDateInput = String.format(
                                                Locale.US,
                                                "%02d/%02d/%04d",
                                                dayOfMonth,
                                                month + 1,
                                                year
                                            )
                                            localError = null
                                        },
                                        cal.get(Calendar.YEAR) - 20,
                                        cal.get(Calendar.MONTH),
                                        cal.get(Calendar.DAY_OF_MONTH)
                                    )
                                    dialog.datePicker.maxDate = System.currentTimeMillis()
                                    dialog.show()
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 54.dp)
                                    .testTag("rotation_birthdate_picker_btn")
                            ) {
                                Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = birthDateInput.ifBlank { "जन्म तिथि चुनें (DD/MM/YYYY)" },
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            InlineOnboardingError(displayError)
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    if (birthDateInput.isBlank()) {
                                        localError = "कृपया अपनी जन्म तिथि चुनें।"
                                    } else {
                                        advanceOrFinish()
                                    }
                                },
                                enabled = !isSubmitting,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .bouncyPress()
                                    .testTag("rotation_next_btn")
                            ) {
                                Text("आगे बढ़ें", fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        }

                        OnboardingStep.DISCOVERY -> {
                            var typedText by remember { mutableStateOf("") }
                            LaunchedEffect(Unit) {
                                typedText = ""
                                for (i in 1..DISCOVERY_TYPEWRITER_PROMPT.length) {
                                    typedText = DISCOVERY_TYPEWRITER_PROMPT.substring(0, i)
                                    delay(26L)
                                }
                            }

                            Text(
                                text = typedText.ifEmpty { "Hello," },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("discovery_typewriter_text")
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DISCOVERY_PRESETS.forEach { preset ->
                                    FilterChip(
                                        selected = !showMoreDiscovery && discoveryPreset == preset,
                                        onClick = {
                                            showMoreDiscovery = false
                                            discoveryPreset = preset
                                            localError = null
                                        },
                                        label = { Text(preset) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                                FilterChip(
                                    selected = showMoreDiscovery,
                                    onClick = {
                                        showMoreDiscovery = true
                                        localError = null
                                    },
                                    label = { Text("More") },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("discovery_more_chip")
                                )
                            }

                            if (showMoreDiscovery) {
                                Spacer(modifier = Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = customDiscoveryInput,
                                    onValueChange = {
                                        customDiscoveryInput = it
                                        localError = null
                                    },
                                    singleLine = true,
                                    label = { Text("कहाँ से पता चला? यहाँ लिखें") },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = ext.glassBorder
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("discovery_more_input")
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            InlineOnboardingError(displayError)
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    val chosen = if (showMoreDiscovery) customDiscoveryInput.trim() else discoveryPreset.trim()
                                    if (chosen.isBlank()) {
                                        localError = "कृपया एक विकल्प चुनें या 'More' में लिखें।"
                                    } else {
                                        advanceOrFinish()
                                    }
                                },
                                enabled = !isSubmitting,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .bouncyPress()
                                    .testTag("rotation_next_btn")
                            ) {
                                if (isSubmitting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("सेव हो रहा है...", fontWeight = FontWeight.Bold)
                                } else {
                                    Text(if (currentIndex == steps.lastIndex) "पूरा करें" else "आगे बढ़ें", fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        OnboardingStep.EMAIL_OPTIONAL -> {
                            Text(
                                text = "आप अपनी email enter कीजिए",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "सुरक्षा रिपोर्ट और खाते के बैकअप के लिए email जोड़ें। चाहें तो अभी Skip कर सकते हैं।",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.subtleText
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            OutlinedTextField(
                                value = emailInput,
                                onValueChange = {
                                    emailInput = it
                                    localError = null
                                },
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                                label = { Text("Email ID") },
                                placeholder = { Text("name@example.com", color = ext.subtleText) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = ext.glassBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("rotation_email_input")
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            InlineOnboardingError(displayError)
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    val clean = emailInput.trim().lowercase()
                                    if (!Patterns.EMAIL_ADDRESS.matcher(clean).matches()) {
                                        localError = "कृपया सही Email ID दर्ज करें या Skip दबाएं।"
                                    } else {
                                        advanceOrFinish(finalEmail = clean, skippedEmail = false)
                                    }
                                },
                                enabled = !isSubmitting,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .bouncyPress()
                                    .testTag("rotation_save_email_btn")
                            ) {
                                if (isSubmitting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Text("Email सेव करें और जारी रखें", fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    advanceOrFinish(finalEmail = "", skippedEmail = true)
                                },
                                enabled = !isSubmitting,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, ext.glassBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .bouncyPress()
                                    .testTag("rotation_skip_email_btn")
                            ) {
                                Text("Skip (अभी छोड़ें)")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            TextButton(
                onClick = onSwitchAccount,
                enabled = !isSubmitting,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("दूसरा अकाउंट चुनें / Sign Out")
            }

            Spacer(modifier = Modifier.height(12.dp))
            RiteshTechnologyBioFooter()
        }
    }
}

@Composable
private fun InlineOnboardingError(message: String?) {
    val ext = LocalScamLensColors.current
    if (!message.isNullOrBlank()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = ext.dangerContainer,
            border = BorderStroke(1.dp, ext.danger.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = ext.danger,
                modifier = Modifier.padding(10.dp)
            )
        }
    }
}
