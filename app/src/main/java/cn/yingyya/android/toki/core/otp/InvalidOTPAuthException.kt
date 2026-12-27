package cn.yingyya.android.toki.core.otp

/**
 * 表示 otpauth URI 解析失败，并携带可映射到界面的错误类型。
 */
class InvalidOTPAuthException(val code: OTPAuthErrorCode) : RuntimeException()