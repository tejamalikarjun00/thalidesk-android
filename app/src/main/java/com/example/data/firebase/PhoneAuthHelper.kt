package com.example.data.firebase

import android.app.Activity
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

private const val PHONE_AUTH_TAG = "PhoneAuthHelper"

sealed interface SmsOtpSendEvent {
    data class CodeSent(
        val verificationId: String,
        val resendToken: PhoneAuthProvider.ForceResendingToken,
    ) : SmsOtpSendEvent

    data class AutoVerified(val credential: PhoneAuthCredential) : SmsOtpSendEvent
    data class Failed(val message: String) : SmsOtpSendEvent
}

object PhoneAuthHelper {

    fun formatIndianE164(mobile10Digits: String): String {
        val digits = mobile10Digits.filter { it.isDigit() }.takeLast(10)
        return "+91$digits"
    }

    fun sendSmsOtp(
        activity: Activity,
        mobile10Digits: String,
        resendToken: PhoneAuthProvider.ForceResendingToken? = null,
        auth: FirebaseAuth = Firebase.auth,
        onEvent: (SmsOtpSendEvent) -> Unit,
    ) {
        val phoneNumber = formatIndianE164(mobile10Digits)
        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                Log.d(PHONE_AUTH_TAG, "Phone verification auto-completed.")
                onEvent(SmsOtpSendEvent.AutoVerified(credential))
            }

            override fun onVerificationFailed(e: FirebaseException) {
                Log.w(PHONE_AUTH_TAG, "Phone verification failed: ${e.message}")
                onEvent(SmsOtpSendEvent.Failed(mapPhoneAuthError(e)))
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken,
            ) {
                Log.d(PHONE_AUTH_TAG, "Real SMS OTP sent successfully.")
                onEvent(SmsOtpSendEvent.CodeSent(verificationId, token))
            }
        }

        val builder = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(phoneNumber)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)

        if (resendToken != null) {
            builder.setForceResendingToken(resendToken)
        }

        PhoneAuthProvider.verifyPhoneNumber(builder.build())
    }

    fun credentialFromCode(verificationId: String, smsCode: String): PhoneAuthCredential =
        PhoneAuthProvider.getCredential(verificationId, smsCode.trim())

    /**
     * Attaches or re-verifies the SMS-authenticated phone credential on the currently signed-in
     * Google account so the owner's Firebase UID and restaurant workspace remain unchanged.
     */
    suspend fun verifyAndAttachPhone(
        credential: PhoneAuthCredential,
        targetPhoneE164: String,
        auth: FirebaseAuth = Firebase.auth,
    ): Result<String> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Please sign in with Google first."))
        return try {
            val currentPhone = user.phoneNumber.orEmpty()
            when {
                currentPhone == targetPhoneE164 -> {
                    user.reauthenticate(credential).await()
                }
                currentPhone.isBlank() -> {
                    try {
                        user.linkWithCredential(credential).await()
                    } catch (e: FirebaseAuthException) {
                        if (e.errorCode == "ERROR_PROVIDER_ALREADY_LINKED") {
                            user.updatePhoneNumber(credential).await()
                        } else {
                            throw e
                        }
                    }
                }
                else -> {
                    user.updatePhoneNumber(credential).await()
                }
            }
            user.reload().await()
            val verifiedPhone = auth.currentUser?.phoneNumber.orEmpty().ifBlank { targetPhoneE164 }
            Result.success(verifiedPhone)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(PHONE_AUTH_TAG, "verifyAndAttachPhone failed: ${e.message}")
            Result.failure(IllegalStateException(mapPhoneAuthError(e), e))
        }
    }

    private fun mapPhoneAuthError(e: Exception): String {
        if (e is FirebaseTooManyRequestsException) {
            return "Too many SMS OTP requests. Please wait a few minutes before trying again."
        }
        if (e is FirebaseAuthUserCollisionException) {
            return "This mobile number is already linked to a different Google account."
        }
        if (e is FirebaseAuthInvalidCredentialsException) {
            return "Invalid mobile number or incorrect 6-digit OTP code."
        }
        if (e is FirebaseAuthException) {
            return when (e.errorCode) {
                "ERROR_OPERATION_NOT_ALLOWED" -> {
                    val raw = e.message.orEmpty()
                    when {
                        raw.contains("region", ignoreCase = true) ->
                            "SMS is blocked for India (+91) in Firebase. Go to Authentication → Settings → SMS region policy and Allow India."
                        raw.contains("BILLING", ignoreCase = true) ->
                            "Live SMS requires Firebase Blaze billing or a saved test phone number under Authentication → Sign-in method → Phone → Phone numbers for testing."
                        else ->
                            "Phone SMS blocked by Firebase: ${raw.ifBlank { "Check Phone sign-in & SMS region policy (Allow India +91) in Firebase Console." }}"
                    }
                }
                "ERROR_INVALID_PHONE_NUMBER" ->
                    "Enter a valid 10-digit Indian mobile number."
                "ERROR_INVALID_VERIFICATION_CODE" ->
                    "Incorrect 6-digit SMS OTP code. Please check your messages and retry."
                "ERROR_SESSION_EXPIRED" ->
                    "This OTP code has expired. Tap Resend OTP to get a fresh SMS."
                "ERROR_CAPTCHA_CHECK_FAILED", "ERROR_MISSING_CLIENT_IDENTIFIER" ->
                    "Device verification failed. Make sure SHA-1 & SHA-256 keys are added in Firebase Console."
                "ERROR_QUOTA_EXCEEDED" ->
                    "SMS quota exceeded for today. Upgrade Firebase plan or add test phone numbers in Firebase Console."
                else -> e.localizedMessage ?: "Unable to verify mobile number via SMS."
            }
        }
        return e.localizedMessage ?: "Unable to send SMS OTP. Check your connection and try again."
    }
}
