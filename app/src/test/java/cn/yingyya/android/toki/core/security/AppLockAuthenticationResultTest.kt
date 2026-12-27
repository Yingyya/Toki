package cn.yingyya.android.toki.core.security

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import cn.yingyya.android.toki.core.crypto.SecretKeyRecoveryRequiredException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.security.GeneralSecurityException
import java.security.UnrecoverableKeyException

class AppLockAuthenticationResultTest {
    @Test
    fun `user cancellation is distinguished from authentication failure`() {
        assertEquals(
            AppLockAuthenticationResult.Cancelled,
            appLockAuthenticationErrorResult(BiometricPrompt.ERROR_USER_CANCELED),
        )
        assertEquals(
            AppLockAuthenticationResult.Cancelled,
            appLockAuthenticationErrorResult(BiometricPrompt.ERROR_NEGATIVE_BUTTON),
        )
        assertEquals(
            AppLockAuthenticationResult.Failed,
            appLockAuthenticationErrorResult(BiometricPrompt.ERROR_TIMEOUT),
        )
    }

    @Test
    fun `missing device credentials produce the recoverable settings result`() {
        assertEquals(
            AppLockAuthenticationResult.CredentialsUnavailable,
            appLockAuthenticationErrorResult(
                BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL,
            ),
        )
        assertEquals(
            AppLockAuthenticationResult.CredentialsUnavailable,
            appLockAvailabilityResult(BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED),
        )
        assertEquals(
            AppLockAuthenticationResult.CredentialsUnavailable,
            appLockAvailabilityResult(BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE),
        )
        assertNull(
            appLockAvailabilityResult(BiometricManager.BIOMETRIC_SUCCESS),
        )
    }

    @Test
    fun `temporary device availability errors remain retryable failures`() {
        assertEquals(
            AppLockAuthenticationResult.Failed,
            appLockAvailabilityResult(BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE),
        )
        assertEquals(
            AppLockAuthenticationResult.Failed,
            appLockAvailabilityResult(BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED),
        )
    }

    @Test
    fun `permanent key failures are mapped to key recovery`() {
        assertEquals(
            AppLockAuthenticationResult.KeyRecoveryRequired,
            IllegalStateException(
                "wrapper",
                UnrecoverableKeyException("invalidated"),
            ).toAppLockAuthenticationResult(),
        )
        assertEquals(
            AppLockAuthenticationResult.KeyRecoveryRequired,
            SecretKeyRecoveryRequiredException("corrupt")
                .toAppLockAuthenticationResult(),
        )
        assertEquals(
            AppLockAuthenticationResult.Failed,
            GeneralSecurityException("provider error")
                .toAppLockAuthenticationResult(),
        )
    }
}
