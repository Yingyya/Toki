package cn.yingyya.android.toki.core.otp.totp

import cn.yingyya.android.toki.core.otp.HmacAlgorithm
import cn.yingyya.android.toki.core.otp.hotp.HmacOneTimePasswordConfig

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class TimeOneTimePasswordConfig(
    secret: ByteArray,
    val start: Instant = Instant.fromEpochSeconds(0),
    val step: Duration = 30.seconds,
    digits: Int = 6,
    algorithm: HmacAlgorithm = HmacAlgorithm.SHA1
) : HmacOneTimePasswordConfig(secret, algorithm, digits)