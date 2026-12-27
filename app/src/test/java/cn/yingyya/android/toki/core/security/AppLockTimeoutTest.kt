/**
 * 验证自动锁定延迟的默认值与数值范围修正规则。
 */
package cn.yingyya.android.toki.core.security

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLockTimeoutTest {
    @Test
    fun `default timeout is thirty seconds`() {
        assertEquals(30, AppLockTimeout.DEFAULT_SECONDS)
    }

    @Test
    fun `coerce keeps values inside supported range`() {
        assertEquals(0, AppLockTimeout.coerce(-1))
        assertEquals(0, AppLockTimeout.coerce(0))
        assertEquals(30, AppLockTimeout.coerce(30))
        assertEquals(86_400, AppLockTimeout.coerce(86_400))
        assertEquals(86_400, AppLockTimeout.coerce(86_401))
        assertEquals(86_400, AppLockTimeout.coerce(Int.MAX_VALUE))
    }
}
