/**
 * 验证应用锁生命周期切换会及时触发敏感内存清理。
 */
package cn.yingyya.android.toki.core.security

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.yingyya.android.toki.core.crypto.SecretCipher
import cn.yingyya.android.toki.core.time.TimeProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger
import java.util.UUID
import kotlin.time.Instant

@RunWith(AndroidJUnit4::class)
class AppLockManagerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val timeProvider = FakeTimeProvider()
    private val sensitiveMemoryRegistry = SensitiveMemoryRegistry()
    private val clearCount = AtomicInteger()
    private val secretCipher = SecretCipher(
        context,
        "app-lock-test-${UUID.randomUUID()}",
    )
    private val appLockManager = AppLockManager(
        context = context,
        timeProvider = timeProvider,
        sensitiveMemoryRegistry = sensitiveMemoryRegistry,
        secretCipher = secretCipher,
    )

    @Test
    fun `backgrounding and foreground lock clear sensitive memory`() {
        sensitiveMemoryRegistry.register {
            clearCount.incrementAndGet()
        }
        appLockManager.updateSettings(
            requireUnlock = true,
            autoLockTimeoutSeconds = 30,
        )
        appLockManager.unlock()

        appLockManager.onAppBackgrounded()

        assertEquals(1, clearCount.get())

        timeProvider.elapsedRealtimeMillis = 30_000L
        appLockManager.onAppForegrounded()

        assertTrue(appLockManager.locked.value)
        assertEquals(2, clearCount.get())
    }

    @Test
    fun `backgrounding with app lock disabled does not clear memory`() {
        sensitiveMemoryRegistry.register {
            clearCount.incrementAndGet()
        }
        appLockManager.updateSettings(
            requireUnlock = false,
            autoLockTimeoutSeconds = 30,
        )
        appLockManager.unlock()

        appLockManager.onAppBackgrounded()

        assertEquals(0, clearCount.get())
    }

    private class FakeTimeProvider(
        var elapsedRealtimeMillis: Long = 0L,
    ) : TimeProvider {
        override fun currentTimeMillis(): Long = elapsedRealtimeMillis

        override fun elapsedRealtimeMillis(): Long = elapsedRealtimeMillis

        override fun epochSecond(): Long = elapsedRealtimeMillis / 1_000L

        override fun now(): Instant =
            Instant.fromEpochMilliseconds(elapsedRealtimeMillis)
    }
}
