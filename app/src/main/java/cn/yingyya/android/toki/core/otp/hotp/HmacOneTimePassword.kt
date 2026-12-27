package cn.yingyya.android.toki.core.otp.hotp

import cn.yingyya.android.toki.core.otp.HmacAlgorithm
import cn.yingyya.android.toki.core.otp.OTP
import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.experimental.and
import kotlin.math.pow

/**
 * 生成 HOTP 验证码 (RFC 4226)
 */
fun OTP.hotp(config: HmacOneTimePasswordConfig, counter: Long): String {
    val result = config.algorithm.hmac(config.secret, counter)
    val binary = dynamicTruncate(result)
    val code = binary % (10.0.pow(config.digits).toInt())
    return code.toString().padStart(config.digits, '0')
}

/**
 * 用指定 HMAC 算法计算计数器对应的 HMAC 值
 */
private fun HmacAlgorithm.hmac(secret: ByteArray, counter: Long): ByteArray {
    val instance = Mac.getInstance(this.jcaName)
    instance.init(SecretKeySpec(secret, this.jcaName))
    val message = ByteBuffer.allocate(8).putLong(counter).array()
    return instance.doFinal(message)
}

/**
 * HOTP/TOTP 动态截断（RFC 4226 §5.3）
 */
private fun dynamicTruncate(hmac: ByteArray): Int {
    val offset = (hmac.last() and 0x0F).toInt()
    return ((hmac[offset].toInt() and 0x7F) shl 24) or
            ((hmac[offset + 1].toInt() and 0xFF) shl 16) or
            ((hmac[offset + 2].toInt() and 0xFF) shl 8) or
            (hmac[offset + 3].toInt() and 0xFF)
}