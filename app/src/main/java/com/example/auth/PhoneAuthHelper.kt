package com.example.auth

import android.content.Context
import android.util.Log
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
import java.util.concurrent.TimeUnit

private const val PHONE_AUTH_TAG = "ScamLensPhoneAuth"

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

fun sendPhoneOtp(
    context: Context,
    rawPhone: String,
    resendToken: PhoneAuthProvider.ForceResendingToken? = null,
    scope: CoroutineScope,
    onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken) -> Unit,
    onAutoVerified: () -> Unit,
    onError: (String) -> Unit
) {
    val activity = context.findActivity() ?: run {
        onError("OTP वेरिफिकेशन के लिए सक्रिय स्क्रीन उपलब्ध नहीं है")
        return
    }
    val e164Phone = normalizePhoneForOtp(rawPhone) ?: run {
        onError("कृपया 10 अंकों का सही मोबाइल नंबर या +91 के साथ नंबर दर्ज करें")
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
                    Log.e(PHONE_AUTH_TAG, "Auto phone credential sign-in failed", e)
                    onError(mapPhoneAuthError(e))
                }
            }
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.w(
                PHONE_AUTH_TAG,
                "Phone verification unavailable (${(e as? FirebaseAuthException)?.errorCode ?: "UNKNOWN"}): ${e.message}"
            )
            onError(mapPhoneAuthError(e))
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
        Log.w(PHONE_AUTH_TAG, "Unable to start phone OTP flow: ${e.message}")
        onError(mapPhoneAuthError(e))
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
            Log.w(PHONE_AUTH_TAG, "OTP verification failed: ${e.message}")
            onError(mapPhoneAuthError(e))
        }
    }
}

private fun mapPhoneAuthError(e: Exception): String {
    val code = (e as? FirebaseAuthException)?.errorCode.orEmpty()
    val msg = e.localizedMessage.orEmpty()
    val lowerMsg = msg.lowercase()
    return when {
        code == "ERROR_INVALID_PHONE_NUMBER" ->
            "मोबाइल नंबर का फ़ॉर्मेट सही नहीं है — कृपया +91 और 10 अंक जांचें।"
        code == "ERROR_INVALID_VERIFICATION_CODE" ->
            "दर्ज किया गया OTP गलत है — कृपया फिर से जांचें।"
        code == "ERROR_SESSION_EXPIRED" ->
            "OTP की समय-सीमा समाप्त हो गई है — कृपया Resend OTP दबाएं।"
        code == "ERROR_TOO_MANY_REQUESTS" || "quota" in lowerMsg ->
            "इस नंबर पर बहुत बार प्रयास हुए हैं — कृपया कुछ देर बाद कोशिश करें या Email से साइन इन करें।"
        code == "ERROR_OPERATION_NOT_ALLOWED" ||
            "not allowed" in lowerMsg ||
            "17006" in lowerMsg ||
            "provider is disabled" in lowerMsg ->
            "Firebase Console में Phone OTP साइन-इन अभी चालू नहीं है। कृपया नीचे 'अभी Email से साइन इन करें' दबाएं (आपका मोबाइल नंबर सेव रहेगा) या Firebase Console में Phone Auth ऑन करें।"
        "recaptcha" in lowerMsg || "canceled" in lowerMsg || "app verification" in lowerMsg ->
            "OTP सुरक्षा जांच (reCAPTCHA) पूरी नहीं हो सकी। कृपया नीचे 'अभी Email से साइन इन करें' से तुरंत लॉगिन करें।"
        else -> msg.ifBlank { "OTP सत्यापन पूरा नहीं हो सका — कृपया Email से साइन इन करें।" }
    }
}
