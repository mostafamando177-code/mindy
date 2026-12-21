package com.mindy.app.ui.lock

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.annotation.RequiresApi
import java.util.concurrent.Executor

/**
 * البصمة بأدوات أندرويد نفسها (بدون أي مكتبة إضافية): بنسأل الجهاز الأول
 * هل فيه مستشعر وشاشة قفل آمنة، وبعدها بنفتح بالبصمة لو المستخدم فعّلها.
 */
object BiometricUnlock {

    /**
     * متاح يعني: الجهاز فيه مستشعر، وفيه بصمة/وش **متسجل** فعلاً، والقفل الآمن شغّال.
     * مجرد وجود قفل شاشة مش كفاية، ومجرد وجود مستشعر من غير تسجيل مش كفاية برضه.
     */
    fun isAvailable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return false
        if (keyguard.isDeviceSecure != true) return false
        return when {
            // أندرويد 11+ : النسخة اللي بتاخد نوع المصادقة
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                val manager = context.getSystemService(android.hardware.biometrics.BiometricManager::class.java)
                manager != null &&
                    manager.canAuthenticate(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                    android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS
            }
            // أندرويد 10: النسخة القديمة بدون وسيط (اللي بتاخد authenticator متاحة من 30 بس)
            Build.VERSION.SDK_INT == Build.VERSION_CODES.Q -> {
                val manager = context.getSystemService(android.hardware.biometrics.BiometricManager::class.java)
                @Suppress("DEPRECATION")
                manager != null && manager.canAuthenticate() == android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS
            }
            // أندرويد 9: مستشعر البصمة لازم يكون موجود وفيه بصمة متسجلة
            else -> {
                @Suppress("DEPRECATION")
                val fingerprint = context.getSystemService(android.hardware.fingerprint.FingerprintManager::class.java)
                @Suppress("DEPRECATION")
                fingerprint != null && fingerprint.isHardwareDetected && fingerprint.hasEnrolledFingerprints()
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    fun authenticate(
        activity: Activity,
        title: String,
        cancelLabel: String,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        val executor = Executor { it.run() }
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle(title)
            .setNegativeButton(cancelLabel, executor) { _, _ -> }
            .build()
        prompt.authenticate(
            CancellationSignal(),
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    onFailure(errString?.toString() ?: "")
                }

                override fun onAuthenticationFailed() {
                    // محاولة فاشلة واحدة مش خطأ نهائي: النظام بيسيب المستخدم يعيد المحاولة.
                }
            }
        )
    }
}
