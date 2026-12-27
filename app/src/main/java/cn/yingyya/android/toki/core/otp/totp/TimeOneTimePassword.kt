package cn.yingyya.android.toki.core.otp.totp

import cn.yingyya.android.toki.core.otp.OTP
import cn.yingyya.android.toki.core.otp.hotp.HmacOneTimePasswordConfig
import cn.yingyya.android.toki.core.otp.hotp.hotp

/**
 * 提供基于时间步长计算 TOTP
 */
fun OTP.totp(config: TimeOneTimePasswordConfig, computeMilli: Long? = null): String {
    val duration = config.step.inWholeMilliseconds
    val currentMilli = computeMilli ?: timeProvider.currentTimeMillis()
    val startTimeMilli = config.start.toEpochMilliseconds()
    val counter = (currentMilli - startTimeMilli) / duration

    return hotp(
        HmacOneTimePasswordConfig(
            secret = config.secret,
            algorithm = config.algorithm,
            digits = config.digits
        ),
        counter = counter
    )
}
