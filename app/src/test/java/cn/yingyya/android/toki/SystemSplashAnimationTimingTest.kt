/**
 * 验证系统 Splash 图标动画是否可用的判定及剩余时长计算。
 */
package cn.yingyya.android.toki

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 覆盖系统动画缺失、播放中、尚未开始和已完成等时间边界。
 */
class SystemSplashAnimationTimingTest {
    @Test
    fun `missing start or duration means system icon animation is unavailable`() {
        assertFalse(hasSystemSplashIconAnimation(0L, 800L))
        assertFalse(hasSystemSplashIconAnimation(1_000L, 0L))
        assertFalse(hasSystemSplashIconAnimation(0L, 0L))
        assertTrue(hasSystemSplashIconAnimation(1_000L, 800L))
    }

    @Test
    fun `remaining time follows the system icon animation timeline`() {
        assertEquals(
            500L,
            remainingSystemSplashAnimationMillis(
                iconAnimationStartMillis = 1_000L,
                iconAnimationDurationMillis = 800L,
                nowEpochMillis = 1_300L,
            ),
        )
        assertEquals(
            800L,
            remainingSystemSplashAnimationMillis(
                iconAnimationStartMillis = 1_000L,
                iconAnimationDurationMillis = 800L,
                nowEpochMillis = 900L,
            ),
        )
        assertEquals(
            0L,
            remainingSystemSplashAnimationMillis(
                iconAnimationStartMillis = 1_000L,
                iconAnimationDurationMillis = 800L,
                nowEpochMillis = 1_800L,
            ),
        )
    }

    @Test
    fun `missing system animation metadata has no remaining time`() {
        assertEquals(
            0L,
            remainingSystemSplashAnimationMillis(
                iconAnimationStartMillis = 0L,
                iconAnimationDurationMillis = 0L,
                nowEpochMillis = 10_000L,
            ),
        )
    }
}
