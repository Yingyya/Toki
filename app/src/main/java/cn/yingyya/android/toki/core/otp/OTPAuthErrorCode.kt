/**
 * 枚举 otpauth URI 解析与校验过程中可识别的错误类别。
 */
package cn.yingyya.android.toki.core.otp

enum class OTPAuthErrorCode {
    EMPTY,
    URI_TOO_LONG,
    NOT_OTP_AUTH,
    UNSUPPORTED_TYPE,
    UNSUPPORTED_MIGRATION,
    MISSING_LABEL,
    INVALID_LABEL,
    MISSING_SECRET,
    INVALID_SECRET,
    INVALID_DIGITS,
    INVALID_PERIOD,
    INVALID_ALGORITHM,
}
