package cn.yingyya.android.toki.core.otp

/**
 * 定义 OTP 支持的 HMAC 摘要算法及名称解析规则。
 */
enum class HmacAlgorithm(val jcaName: String) {
    SHA1("HmacSHA1"),
    SHA256("HmacSHA256"),
    SHA512("HmacSHA512");

    companion object {
        fun fromName(value: String?): HmacAlgorithm =
            entries.firstOrNull {
                it.name.equals(value, ignoreCase = true) ||
                    it.jcaName.equals(value, ignoreCase = true)
            } ?: SHA1
    }
}
