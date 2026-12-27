/**
 * 验证应用锁会话的后台计时、超时锁定、禁用与显式解锁行为。
 */
package cn.yingyya.android.toki.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockSessionTest {
    private var nowMillis = 10_000L
    private val session = AppLockSession { nowMillis }

    @Test
    fun `starts locked and unlocks when disabled`() {
        assertTrue(session.locked.value)

        session.disable()

        assertFalse(session.locked.value)
    }

    @Test
    fun `remaining unlocked while away for less than timeout`() {
        session.disable()
        session.onAppBackgrounded(requireUnlock = true)
        nowMillis += 29_999L

        session.onAppForegrounded(requireUnlock = true, timeoutSeconds = 30)

        assertFalse(session.locked.value)
    }

    @Test
    fun `locks when away for exactly timeout`() {
        session.disable()
        session.onAppBackgrounded(requireUnlock = true)
        nowMillis += 30_000L

        session.onAppForegrounded(requireUnlock = true, timeoutSeconds = 30)

        assertTrue(session.locked.value)
    }

    @Test
    fun `zero timeout locks immediately`() {
        session.disable()
        session.onAppBackgrounded(requireUnlock = true)

        session.onAppForegrounded(requireUnlock = true, timeoutSeconds = 0)

        assertTrue(session.locked.value)
    }

    @Test
    fun `disabled unlock ignores background duration`() {
        session.disable()
        session.onAppBackgrounded(requireUnlock = false)
        nowMillis += 86_400_000L

        session.onAppForegrounded(requireUnlock = false, timeoutSeconds = 0)

        assertFalse(session.locked.value)
    }

    @Test
    fun `repeated background events keep original departure time`() {
        session.disable()
        session.onAppBackgrounded(requireUnlock = true)
        nowMillis += 10_000L
        session.onAppBackgrounded(requireUnlock = true)
        nowMillis += 20_000L

        session.onAppForegrounded(requireUnlock = true, timeoutSeconds = 30)

        assertTrue(session.locked.value)
    }

    @Test
    fun `timeout is clamped to supported range`() {
        assertEquals(AppLockTimeout.MIN_SECONDS, AppLockTimeout.coerce(-1))
        assertEquals(AppLockTimeout.MAX_SECONDS, AppLockTimeout.coerce(Int.MAX_VALUE))
    }

    @Test
    fun `foreground without a pending background event keeps session unlocked`() {
        session.disable()

        session.onAppForegrounded(requireUnlock = true, timeoutSeconds = 0)

        assertFalse(session.locked.value)
    }

    @Test
    fun `foreground check clears the pending background timestamp`() {
        session.disable()
        session.onAppBackgrounded(requireUnlock = true)
        nowMillis += 10_000L
        session.onAppForegrounded(requireUnlock = true, timeoutSeconds = 30)
        nowMillis += 30_000L

        session.onAppForegrounded(requireUnlock = true, timeoutSeconds = 30)

        assertFalse(session.locked.value)
    }

    @Test
    fun `a new background event starts a new timer after foreground`() {
        session.disable()
        session.onAppBackgrounded(requireUnlock = true)
        nowMillis += 5_000L
        session.onAppForegrounded(requireUnlock = true, timeoutSeconds = 30)
        session.onAppBackgrounded(requireUnlock = true)
        nowMillis += 30_000L

        session.onAppForegrounded(requireUnlock = true, timeoutSeconds = 30)

        assertTrue(session.locked.value)
    }

    @Test
    fun `clock moving backwards does not count as elapsed background time`() {
        session.disable()
        session.onAppBackgrounded(requireUnlock = true)
        nowMillis -= 10_000L

        session.onAppForegrounded(requireUnlock = true, timeoutSeconds = 30)

        assertFalse(session.locked.value)
    }

    @Test
    fun `disabling lock clears a pending background timer`() {
        session.disable()
        session.onAppBackgrounded(requireUnlock = true)
        session.disable()
        nowMillis += 60_000L

        session.onAppForegrounded(requireUnlock = true, timeoutSeconds = 0)

        assertFalse(session.locked.value)
    }

    @Test
    fun `locked session stays locked until explicitly unlocked`() {
        session.disable()
        session.onAppBackgrounded(requireUnlock = true)
        nowMillis += 30_000L
        session.onAppForegrounded(requireUnlock = true, timeoutSeconds = 30)

        assertTrue(session.locked.value)

        session.unlock()

        assertFalse(session.locked.value)
    }
}
