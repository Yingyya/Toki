/**
 * 验证应用锁使用前台焦点生命周期处理分屏和配置变更场景。
 */
package cn.yingyya.android.toki.core.security

import androidx.lifecycle.Lifecycle
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLockLifecycleObserverTest {
    @Test
    fun `pause without configuration change records leaving foreground`() {
        var foregroundedCount = 0
        var pausedCount = 0
        val observer = AppLockLifecycleObserver(
            onForegrounded = { foregroundedCount += 1 },
            onPaused = { pausedCount += 1 },
            isChangingConfigurations = { false },
        )

        observer.handle(Lifecycle.Event.ON_PAUSE)
        observer.handle(Lifecycle.Event.ON_RESUME)

        assertEquals(1, pausedCount)
        assertEquals(1, foregroundedCount)
    }

    @Test
    fun `configuration change pause does not record leaving foreground`() {
        var pausedCount = 0
        val observer = AppLockLifecycleObserver(
            onForegrounded = {},
            onPaused = { pausedCount += 1 },
            isChangingConfigurations = { true },
        )

        observer.handle(Lifecycle.Event.ON_PAUSE)

        assertEquals(0, pausedCount)
    }

    @Test
    fun `start and stop events do not control app lock timing`() {
        var foregroundedCount = 0
        var pausedCount = 0
        val observer = AppLockLifecycleObserver(
            onForegrounded = { foregroundedCount += 1 },
            onPaused = { pausedCount += 1 },
            isChangingConfigurations = { false },
        )

        observer.handle(Lifecycle.Event.ON_START)
        observer.handle(Lifecycle.Event.ON_STOP)

        assertEquals(0, foregroundedCount)
        assertEquals(0, pausedCount)
    }
}
