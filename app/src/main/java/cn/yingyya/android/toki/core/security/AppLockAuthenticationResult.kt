package cn.yingyya.android.toki.core.security

import android.security.keystore.KeyPermanentlyInvalidatedException
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import cn.yingyya.android.toki.core.crypto.SecretKeyRecoveryRequiredException
import java.security.UnrecoverableKeyException
import javax.crypto.AEADBadTagException

/**
 * 表示一次应用锁身份验证的结果。
 */
enum class AppLockAuthenticationResult {
    /**
     * 身份验证成功，并且所需的密钥已完成解封或封装。
     */
    Success,

    /**
     * 用户主动取消了系统身份验证。
     */
    Cancelled,

    /**
     * 身份验证因临时错误或其他非永久性问题未完成。
     */
    Failed,

    /**
     * 设备当前没有可用于身份验证的锁屏凭据或生物识别。
     */
    CredentialsUnavailable,

    /**
     * 认证包装密钥已永久失效或密钥数据损坏，必须清除本机数据后才能恢复。
     */
    KeyRecoveryRequired,
}

/**
 * 将设备认证能力查询结果映射为应用锁认证结果。
 *
 * @return 可以发起身份验证时返回 `null`，否则返回适合直接展示的结果。
 */
internal fun appLockAvailabilityResult(
    availability: Int,
): AppLockAuthenticationResult? =
    when (availability) {
        BiometricManager.BIOMETRIC_SUCCESS -> null
        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED,
        BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
            AppLockAuthenticationResult.CredentialsUnavailable

        else -> AppLockAuthenticationResult.Failed
    }

/**
 * 将系统身份验证错误码映射为应用锁认证结果。
 */
internal fun appLockAuthenticationErrorResult(
    errorCode: Int,
): AppLockAuthenticationResult =
    when (errorCode) {
        BiometricPrompt.ERROR_USER_CANCELED,
        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
        BiometricPrompt.ERROR_CANCELED ->
            AppLockAuthenticationResult.Cancelled

        BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL,
        BiometricPrompt.ERROR_NO_BIOMETRICS,
        BiometricPrompt.ERROR_HW_NOT_PRESENT ->
            AppLockAuthenticationResult.CredentialsUnavailable

        else -> AppLockAuthenticationResult.Failed
    }

/**
 * 判断认证过程中抛出的异常是否表示密钥材料已经永久不可恢复。
 */
internal fun Throwable.toAppLockAuthenticationResult(): AppLockAuthenticationResult =
    if (causesKeyRecovery()) {
        AppLockAuthenticationResult.KeyRecoveryRequired
    } else {
        AppLockAuthenticationResult.Failed
    }

/**
 * 沿异常原因链识别 Keystore 永久失效或封装数据损坏。
 */
private fun Throwable.causesKeyRecovery(): Boolean {
    var current: Throwable? = this
    while (current != null) {
        if (
            current is SecretKeyRecoveryRequiredException ||
            current is KeyPermanentlyInvalidatedException ||
            current is UnrecoverableKeyException ||
            current is AEADBadTagException
        ) {
            return true
        }
        current = current.cause
    }
    return false
}
