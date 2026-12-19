package com.example.auth

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.notifications.WelcomeMessageNotifier
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

private const val PHONE_AUTH_TAG = "ScamLensPhoneAuth"
private const val OTP_TTL_MILLIS = 5 * 60 * 1000L

data class InAppOtpChallenge(
    val phoneNumber: String,
    val code: String,
    val expiresAtMillis: Long,
    val noticeMessage: String,
    val isSimulatedLocalVerification: Boolean = true,
    val issuedByBrand: String = "ScamLens by Ritesh Technology"
)

sealed class PhoneValidationResult {
    data class Valid(val normalizedE164: String) : PhoneValidationResult()
    data class Rejected(val reason: String, val isSuspiciousDummy: Boolean) : PhoneValidationResult()
}

private val KNOWN_DUMMY_NUMBERS = setOf(
    "1234567890",
    "0123456789",
    "9876543210",
    "8765432109",
    "7654321098",
    "6543210987",
    "6789012345",
    "7890123456",
    "9988776655",
    "8877665544",
    "7766554433",
    "6655443322",
    "9090909090",
    "8080808080",
    "7070707070",
    "6060606060",
    "9898989898",
    "9191919191"
)

fun normalizePhoneForOtp(rawInput: String): String? {
    val trimmed = rawInput.trim()
    val digits = trimmed.filter { it.isDigit() }
    return when {
        trimmed.startsWith("+") && digits.length in 10..15 -> "+$digits"
        digits.length == 10 -> "+91$digits"
        digits.length in 11..15 -> "+$digits"
        else -> null
    }
}

/**
 * Strict anti-dummy telecom validation guard executed before any OTP is issued
 * or before an Email user saves a mandatory alert mobile number.
 */
fun validateMobileForOtp(rawInput: String): PhoneValidationResult {
    val trimmed = rawInput.trim()
    val digits = trimmed.filter { it.isDigit() }
    if (digits.length < 10 || digits.length > 15) {
        return PhoneValidationResult.Rejected(
            reason = "कृपया सही 10 अंकों का मोबाइल नंबर (या +91 के साथ) दर्ज करें।",
            isSuspiciousDummy = false
        )
    }

    val normalized = normalizePhoneForOtp(trimmed)
        ?: return PhoneValidationResult.Rejected(
            reason = "मोबाइल नंबर फ़ॉर्मेट मान्य नहीं है — कृपया सही नंबर लिखें।",
            isSuspiciousDummy = false
        )

    val isIndianNumber = normalized.startsWith("+91")
    val tail10 = if (isIndianNumber && digits.length >= 10) digits.takeLast(10) else digits.takeLast(10)

    if (isIndianNumber) {
        val localDigits = normalized.removePrefix("+91")
        if (localDigits.length != 10) {
            return PhoneValidationResult.Rejected(
                reason = "भारतीय मोबाइल नंबर ठीक 10 अंकों का होना चाहिए (+91 के बाद)।",
                isSuspiciousDummy = false
            )
        }
        if (localDigits.first() !in listOf('6', '7', '8', '9')) {
            return PhoneValidationResult.Rejected(
                reason = "अमान्य टेलीकॉम पैटर्न: भारतीय मोबाइल नंबर 6, 7, 8 या 9 से शुरू होना चाहिए। डमी नंबर पर OTP नहीं भेजा जाता।",
                isSuspiciousDummy = true
            )
        }
    }

    // Reject explicit dummy/test numbers
    if (tail10 in KNOWN_DUMMY_NUMBERS) {
        return PhoneValidationResult.Rejected(
            reason = "संदिग्ध/डमी नंबर पहचाना गया ($tail10)। सुरक्षा के लिए इस नंबर पर OTP जारी नहीं किया जा सकता — कृपया अपना वास्तविक मोबाइल नंबर दर्ज करें।",
            isSuspiciousDummy = true
        )
    }

    // Reject all identical digits (e.g., 9999999999, 0000000000)
    if (tail10.toSet().size <= 1) {
        return PhoneValidationResult.Rejected(
            reason = "एक ही अंक दोहराया गया डमी नंबर अमान्य है। कृपया वास्तविक मोबाइल नंबर दर्ज करें।",
            isSuspiciousDummy = true
        )
    }

    // Reject 6 or more identical consecutive digits (e.g., 9888888812)
    if (Regex("(\\d)\\1{5,}").containsMatchIn(tail10)) {
        return PhoneValidationResult.Rejected(
            reason = "लगातार दोहराए गए अंकों वाला संदिग्ध पैटर्न अमान्य है। कृपया सही मोबाइल नंबर दर्ज करें।",
            isSuspiciousDummy = true
        )
    }

    // Reject 2-digit repeating loops (e.g., 9898989898, 9292929292)
    if (tail10.length == 10 && tail10.chunked(2).toSet().size == 1) {
        return PhoneValidationResult.Rejected(
            reason = "दोहराया गया पैटर्न डमी नंबर लगता है। कृपया अपना असली मोबाइल नंबर दर्ज करें।",
            isSuspiciousDummy = true
        )
    }

    // Reject strictly sequential ascending/descending numbers (or >= 7 sequential run)
    if (hasSequentialRun(tail10, minRunLength = 7)) {
        return PhoneValidationResult.Rejected(
            reason = "लगातार क्रमिक (sequential) अंकों वाला डमी नंबर अमान्य है। कृपया अपना वास्तविक मोबाइल नंबर दर्ज करें।",
            isSuspiciousDummy = true
        )
    }

    // Reject paired repeating digits (e.g. 9988776655 style or too few unique digits)
    if (tail10.toSet().size <= 2) {
        return PhoneValidationResult.Rejected(
            reason = "अत्यधिक सीमित अंकों वाला नंबर डमी प्रतीत होता है। कृपया वास्तविक मोबाइल नंबर दर्ज करें।",
            isSuspiciousDummy = true
        )
    }

    return PhoneValidationResult.Valid(normalized)
}

private fun hasSequentialRun(digits: String, minRunLength: Int): Boolean {
    if (digits.length < minRunLength) return false
    var ascRun = 1
    var descRun = 1
    for (i in 1 until digits.length) {
        val prev = digits[i - 1].digitToInt()
        val curr = digits[i].digitToInt()
        ascRun = if (curr == (prev + 1) % 10) ascRun + 1 else 1
        descRun = if (curr == (prev + 9) % 10) descRun + 1 else 1
        if (ascRun >= minRunLength || descRun >= minRunLength) return true
    }
    return false
}

fun userIdForVerifiedPhone(normalizedPhone: String): String {
    val canonical = normalizePhoneForOtp(normalizedPhone) ?: normalizedPhone.filter { it.isDigit() }
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(canonical.toByteArray(StandardCharsets.UTF_8))
    val hex = digest.joinToString("") { "%02x".format(it) }.take(16)
    return "mob_$hex"
}

fun createInAppOtpChallenge(
    normalizedPhone: String,
    reasonNotice: String,
    nowMillis: Long = System.currentTimeMillis()
): InAppOtpChallenge {
    val random = SecureRandom()
    val code = (100000 + random.nextInt(900000)).toString()
    return InAppOtpChallenge(
        phoneNumber = normalizedPhone,
        code = code,
        expiresAtMillis = nowMillis + OTP_TTL_MILLIS,
        noticeMessage = reasonNotice,
        isSimulatedLocalVerification = true,
        issuedByBrand = "ScamLens by Ritesh Technology"
    )
}

fun verifyInAppOtp(
    challenge: InAppOtpChallenge,
    enteredCode: String,
    nowMillis: Long = System.currentTimeMillis()
): Result<String> {
    val cleanCode = enteredCode.trim().filter { it.isDigit() }
    if (cleanCode.length != 6) {
        return Result.failure(IllegalArgumentException("कृपया 6 अंकों का सही OTP दर्ज करें"))
    }
    if (nowMillis > challenge.expiresAtMillis) {
        return Result.failure(IllegalStateException("OTP की समय-सीमा समाप्त हो गई है — कृपया Resend OTP दबाएं"))
    }
    if (cleanCode != challenge.code) {
        return Result.failure(IllegalArgumentException("दर्ज किया गया 6-अंकों का OTP गलत है — कृपया फिर से जांचें"))
    }
    return Result.success(challenge.phoneNumber)
}

fun sendPhoneOtp(
    context: Context,
    rawPhone: String,
    resendToken: PhoneAuthProvider.ForceResendingToken? = null,
    scope: CoroutineScope,
    onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken) -> Unit,
    onAutoVerified: () -> Unit,
    onInAppOtpFallback: (InAppOtpChallenge) -> Unit,
    onError: (String) -> Unit
) {
    val validation = validateMobileForOtp(rawPhone)
    val e164Phone = when (validation) {
        is PhoneValidationResult.Valid -> validation.normalizedE164
        is PhoneValidationResult.Rejected -> {
            onError(validation.reason)
            return
        }
    }

    val liveFirebasePhoneAuthEnabled = BuildConfig.ENABLE_FIREBASE_PHONE_AUTH
        .trim()
        .equals("true", ignoreCase = true)

    if (!liveFirebasePhoneAuthEnabled) {
        val fallback = createInAppOtpChallenge(
            normalizedPhone = e164Phone,
            reasonNotice = "स्थानीय / सिमुलेटेड वेरिफिकेशन (Local Preview Mode): अभी लाइव SIM/SMS गेटवे सक्रिय नहीं है। यह असली कैरियर SIM सत्यापन नहीं है — ScamLens by Ritesh Technology ने परीक्षण हेतु नीचे 6-अंकों का स्थानीय OTP तैयार किया है।"
        )
        WelcomeMessageNotifier.showInAppOtpNotification(context, e164Phone, fallback.code)
        onInAppOtpFallback(fallback)
        return
    }

    val activity = context.findActivity() ?: run {
        val fallback = createInAppOtpChallenge(
            normalizedPhone = e164Phone,
            reasonNotice = "स्थानीय / सिमुलेटेड वेरिफिकेशन: लाइव SMS सत्र उपलब्ध नहीं है (यह असली SIM कैरियर वेरिफिकेशन नहीं है)। ScamLens by Ritesh Technology का 6-अंकों का स्थानीय OTP तैयार है।"
        )
        WelcomeMessageNotifier.showInAppOtpNotification(context, e164Phone, fallback.code)
        onInAppOtpFallback(fallback)
        return
    }

    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            scope.launch {
                try {
                    Firebase.auth.signInWithCredential(credential).await()
                    onAutoVerified()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(PHONE_AUTH_TAG, "Auto phone credential sign-in unavailable; using simulated local OTP fallback")
                    val fallback = createInAppOtpChallenge(
                        normalizedPhone = e164Phone,
                        reasonNotice = mapFallbackReason(e)
                    )
                    WelcomeMessageNotifier.showInAppOtpNotification(context, e164Phone, fallback.code)
                    onInAppOtpFallback(fallback)
                }
            }
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.w(PHONE_AUTH_TAG, "Live SMS verification unavailable; switching to simulated local OTP fallback")
            val fallback = createInAppOtpChallenge(
                normalizedPhone = e164Phone,
                reasonNotice = mapFallbackReason(e)
            )
            WelcomeMessageNotifier.showInAppOtpNotification(context, e164Phone, fallback.code)
            onInAppOtpFallback(fallback)
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            onCodeSent(verificationId, token)
        }
    }

    try {
        val builder = PhoneAuthOptions.newBuilder(Firebase.auth)
            .setPhoneNumber(e164Phone)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)

        if (resendToken != null) {
            builder.setForceResendingToken(resendToken)
        }

        PhoneAuthProvider.verifyPhoneNumber(builder.build())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(PHONE_AUTH_TAG, "Unable to start live phone OTP; activating simulated local OTP fallback")
        val fallback = createInAppOtpChallenge(
            normalizedPhone = e164Phone,
            reasonNotice = mapFallbackReason(e)
        )
        WelcomeMessageNotifier.showInAppOtpNotification(context, e164Phone, fallback.code)
        onInAppOtpFallback(fallback)
    }
}

fun verifyPhoneOtpCode(
    verificationId: String,
    otpCode: String,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val cleanOtp = otpCode.trim().filter { it.isDigit() }
    if (cleanOtp.length < 6) {
        onError("कृपया 6 अंकों का सही OTP दर्ज करें")
        return
    }

    scope.launch {
        try {
            val credential = PhoneAuthProvider.getCredential(verificationId, cleanOtp)
            Firebase.auth.signInWithCredential(credential).await()
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(PHONE_AUTH_TAG, "OTP verification failed")
            onError(mapVerifyError(e))
        }
    }
}

private fun mapFallbackReason(e: Exception): String {
    val code = (e as? FirebaseAuthException)?.errorCode.orEmpty()
    val lowerMsg = e.localizedMessage.orEmpty().lowercase()
    return when {
        code == "ERROR_OPERATION_NOT_ALLOWED" ||
            "not allowed" in lowerMsg ||
            "17006" in lowerMsg ||
            "provider is disabled" in lowerMsg ->
            "स्थानीय / सिमुलेटेड वेरिफिकेशन: लाइव SMS सेवा अभी सक्रिय नहीं है (यह असली SIM सत्यापन नहीं है)। ScamLens by Ritesh Technology ने 6-अंकों का स्थानीय OTP तैयार किया है।"
        "recaptcha" in lowerMsg || "canceled" in lowerMsg || "app verification" in lowerMsg ->
            "स्थानीय / सिमुलेटेड वेरिफिकेशन: SMS सुरक्षा जांच पूरी नहीं हो सकी (असली SIM वेरिफिकेशन नहीं)। ScamLens by Ritesh Technology का स्थानीय 6-अंकों का OTP सक्रिय है।"
        code == "ERROR_TOO_MANY_REQUESTS" || "quota" in lowerMsg ->
            "स्थानीय / सिमुलेटेड वेरिफिकेशन: लाइव SMS कोटा व्यस्त है। नीचे दिया गया ScamLens by Ritesh Technology का 6-अंकों का स्थानीय OTP उपयोग करें।"
        else ->
            "स्थानीय / सिमुलेटेड वेरिफिकेशन: लाइव SMS नेटवर्क उपलब्ध नहीं है (असली SIM कैरियर वेरिफिकेशन नहीं)। ScamLens by Ritesh Technology का स्थानीय OTP सक्रिय है।"
    }
}

private fun mapVerifyError(e: Exception): String {
    val code = (e as? FirebaseAuthException)?.errorCode.orEmpty()
    return when (code) {
        "ERROR_INVALID_VERIFICATION_CODE" -> "दर्ज किया गया OTP गलत है — कृपया फिर से जांचें।"
        "ERROR_SESSION_EXPIRED" -> "OTP की समय-सीमा समाप्त हो गई है — कृपया Resend OTP दबाएं।"
        else -> "OTP सत्यापन पूरा नहीं हो सका — कृपया दोबारा जांचें।"
    }
}
