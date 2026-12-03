package com.example.data

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

enum class RsgBiometricStatus {
    AVAILABLE,
    NONE_ENROLLED,
    UNAVAILABLE
}

object RsgBiometricManager {
    private const val PREFS_NAME = "rsg_biometric_prefs"
    private const val ALLOWED_BIOMETRICS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK

    fun isFingerprintEnabledForMember(context: Context, memberId: String?): Boolean {
        if (memberId.isNullOrBlank()) return false
        return try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.getBoolean("fp_enabled_${memberId.trim()}", false)
        } catch (_: Exception) {
            false
        }
    }

    fun setFingerprintEnabledForMember(context: Context, memberId: String?, enabled: Boolean) {
        if (memberId.isNullOrBlank()) return
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putBoolean("fp_enabled_${memberId.trim()}", enabled).apply()
        } catch (_: Exception) {
        }
    }

    fun checkBiometricAvailability(context: Context): RsgBiometricStatus {
        return try {
            val manager = BiometricManager.from(context)
            when (manager.canAuthenticate(ALLOWED_BIOMETRICS)) {
                BiometricManager.BIOMETRIC_SUCCESS -> RsgBiometricStatus.AVAILABLE
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> RsgBiometricStatus.NONE_ENROLLED
                else -> RsgBiometricStatus.UNAVAILABLE
            }
        } catch (_: Exception) {
            RsgBiometricStatus.UNAVAILABLE
        }
    }

    fun findFragmentActivity(context: Context): FragmentActivity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is FragmentActivity) return current
            current = current.baseContext
        }
        return current as? FragmentActivity
    }

    fun openDeviceBiometricEnrollSettings(context: Context) {
        try {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                    putExtra(Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED, ALLOWED_BIOMETRICS)
                }
            } else {
                Intent(Settings.ACTION_SECURITY_SETTINGS)
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                val fallback = Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
            } catch (_: Exception) {
            }
        }
    }

    fun showFingerprintPrompt(
        context: Context,
        title: String,
        subtitle: String,
        negativeButtonText: String = "পাসওয়ার্ড ব্যবহার করুন",
        onSucceeded: () -> Unit,
        onErrorOrCancelled: (String?) -> Unit
    ) {
        val activity = findFragmentActivity(context)
        if (activity == null) {
            onErrorOrCancelled("ফিঙ্গারপ্রিন্ট ডায়ালগ চালু করা যায়নি। পাসওয়ার্ড ব্যবহার করুন।")
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSucceeded()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    val isUserFallbackOrCancel = errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                            errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                            errorCode == BiometricPrompt.ERROR_CANCELED
                    if (isUserFallbackOrCancel) {
                        onErrorOrCancelled(null)
                    } else {
                        onErrorOrCancelled(errString.toString())
                    }
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    // Android BiometricPrompt stays open for retries and shows "Not recognized" inline.
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText(negativeButtonText)
            .setAllowedAuthenticators(ALLOWED_BIOMETRICS)
            .setConfirmationRequired(false)
            .build()

        try {
            prompt.authenticate(promptInfo)
        } catch (e: Exception) {
            onErrorOrCancelled("ফিঙ্গারপ্রিন্ট চালু করতে সমস্যা হয়েছে। অনুগ্রহ করে পাসওয়ার্ড দিন।")
        }
    }
}
