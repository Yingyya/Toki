package cn.yingyya.android.toki.core.security

/**
 * 定义应用锁离开后自动锁定延迟的默认值、范围与修正规则。
 */
object AppLockTimeout {
    const val DEFAULT_SECONDS = 30
    const val MIN_SECONDS = 0
    const val MAX_SECONDS = 86_400

    fun coerce(seconds: Int): Int = seconds.coerceIn(MIN_SECONDS, MAX_SECONDS)
}
