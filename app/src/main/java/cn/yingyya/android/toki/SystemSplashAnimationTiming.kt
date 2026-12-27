package cn.yingyya.android.toki

/**
 * 判断系统 Splash 是否实际创建了图标动画。
 *
 * Android 平台在经“打开方式”选择器启动 Activity 时可能只创建纯色启动窗口。
 * 此时即使主题声明了动画图标，平台提供的开始时间和时长也会是 0。
 */
internal fun hasSystemSplashIconAnimation(
    iconAnimationStartMillis: Long,
    iconAnimationDurationMillis: Long,
): Boolean =
    iconAnimationStartMillis > 0L && iconAnimationDurationMillis > 0L

/**
 * 计算系统 Splash 图标动画距离播放完成还剩余的毫秒数。
 *
 * 系统动画时间以 Unix 纪元时间为基准；开始时间或时长缺失时返回 0，
 * 由调用方改用应用内动画。计时尚未开始或系统时钟轻微回拨时保留完整时长，
 * 已播放完成时返回 0。
 */
internal fun remainingSystemSplashAnimationMillis(
    iconAnimationStartMillis: Long,
    iconAnimationDurationMillis: Long,
    nowEpochMillis: Long,
): Long {
    if (
        !hasSystemSplashIconAnimation(
            iconAnimationStartMillis = iconAnimationStartMillis,
            iconAnimationDurationMillis = iconAnimationDurationMillis,
        )
    ) {
        return 0L
    }

    val elapsedMillis = nowEpochMillis - iconAnimationStartMillis
    return when {
        elapsedMillis <= 0L -> iconAnimationDurationMillis
        elapsedMillis >= iconAnimationDurationMillis -> 0L
        else -> iconAnimationDurationMillis - elapsedMillis
    }
}
