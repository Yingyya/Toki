/**
 * 验证扫码门闩的失败冷却、弹窗暂停和成功关闭行为。
 */
package cn.yingyya.android.toki.feature.add

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QRCodeScanGateTest {
    private var nowMillis = 0L
    private val gate = QRCodeScanGate(
        nowMillis = { nowMillis },
        cooldownMillis = TEST_COOLDOWN_MILLIS,
    )

    @Test
    fun `failed scan waits for the cooldown before retrying`() {
        assertTrue(gate.tryStart())
        assertFalse(gate.tryStart())

        gate.finish(succeeded = false)

        assertFalse(gate.tryStart())
        nowMillis += TEST_COOLDOWN_MILLIS - 1L
        assertFalse(gate.tryStart())
        nowMillis += 1L
        assertTrue(gate.tryStart())
    }

    @Test
    fun `successful scan stays closed while navigation finishes`() {
        assertTrue(gate.tryStart())
        gate.finish(succeeded = true)

        nowMillis += TEST_COOLDOWN_MILLIS
        assertFalse(gate.tryStart())
    }

    @Test
    fun `duplicate scan resumes after the prompt with a cooldown`() {
        assertTrue(gate.tryStart())
        gate.pause()

        assertFalse(gate.tryStart())

        gate.resume()

        assertFalse(gate.tryStart())
        nowMillis += TEST_COOLDOWN_MILLIS
        assertTrue(gate.tryStart())
    }

    @Test
    fun `a newly created gate is immediately ready to scan`() {
        assertTrue(gate.tryStart())
    }

    @Test
    fun `a negative monotonic clock does not block scanning`() {
        val gateWithNegativeClock = QRCodeScanGate(
            nowMillis = { -1_000L },
            cooldownMillis = TEST_COOLDOWN_MILLIS,
        )

        assertTrue(gateWithNegativeClock.tryStart())
    }

    private companion object {
        const val TEST_COOLDOWN_MILLIS = 1_500L
    }
}
