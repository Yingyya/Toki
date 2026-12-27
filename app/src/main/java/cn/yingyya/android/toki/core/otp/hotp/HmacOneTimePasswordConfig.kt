package cn.yingyya.android.toki.core.otp.hotp

import cn.yingyya.android.toki.core.otp.HmacAlgorithm

open class HmacOneTimePasswordConfig(
    open val secret: ByteArray,
    open val algorithm: HmacAlgorithm,
    open val digits: Int = 6
)
