/**
 * 验证敏感内存清理注册表的通知、代次递增和注销行为。
 */
package cn.yingyya.android.toki.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SensitiveMemoryRegistryTest {
    @Test
    fun `clear all notifies every registration and advances generation`() {
        val registry = SensitiveMemoryRegistry()
        var firstClearCount = 0
        var secondClearCount = 0
        registry.register {
            firstClearCount += 1
        }
        registry.register {
            secondClearCount += 1
        }
        val generation = registry.currentGeneration()

        registry.clearAll()

        assertEquals(1, firstClearCount)
        assertEquals(1, secondClearCount)
        assertTrue(registry.currentGeneration() > generation)
    }

    @Test
    fun `closed registration no longer receives clear notifications`() {
        val registry = SensitiveMemoryRegistry()
        var clearCount = 0
        val registration = registry.register {
            clearCount += 1
        }

        registration.close()
        registration.close()
        registry.clearAll()

        assertEquals(0, clearCount)
    }
}
