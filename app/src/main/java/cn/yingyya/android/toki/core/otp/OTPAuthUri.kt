/**
 * 表示解析后的 otpauth URI 参数模型。
 */
package cn.yingyya.android.toki.core.otp

data class OTPAuthUri(
    val issuer: String,
    val accountName: String,
    val secret: String,
    val algorithm: HmacAlgorithm,
    val digits: Int,
    val period: Int,
)
