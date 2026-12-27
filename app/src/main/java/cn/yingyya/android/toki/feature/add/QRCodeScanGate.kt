package cn.yingyya.android.toki.feature.add

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * 控制二维码扫描请求的互斥、失败冷却与弹窗恢复。
 *
 * 相机分析线程会连续收到帧，而一次二维码结果需要经过解析和数据库写入。此门闩
 * 确保同一时刻只处理一个结果，并在失败或重复账号弹窗关闭后短暂保持关闭，避免
 * 相机持续识别同一二维码时反复解析和弹出提示。
 */
internal class QRCodeScanGate(
    private val nowMillis: () -> Long = { System.nanoTime() / NANOS_PER_MILLISECOND },
    private val cooldownMillis: Long = DEFAULT_COOLDOWN_MILLIS,
) {
    private val scanning = AtomicBoolean(false)
    private val paused = AtomicBoolean(false)
    private val retryAfterMillis = AtomicLong(NO_COOLDOWN)

    /**
     * 尝试开始一次新的扫码结果处理。
     *
     * @return 当前没有待处理结果且不处于冷却期时返回 `true`，否则返回 `false`。
     */
    fun tryStart(): Boolean =
        !paused.get() &&
            !isCoolingDown() &&
            scanning.compareAndSet(false, true)

    /**
     * 结束当前扫码结果处理。
     *
     * 成功添加后保持关闭，等待页面导航；普通失败则进入冷却后重新开放扫描。
     *
     * @param succeeded 是否已成功添加账号。
     */
    fun finish(succeeded: Boolean) {
        if (succeeded) return
        retryAfterMillis.set(nowMillis() + cooldownMillis)
        scanning.set(false)
    }

    /**
     * 在重复账号提示展示期间暂停扫描。
     */
    fun pause() {
        paused.set(true)
    }

    /**
     * 在提示弹窗关闭后恢复扫描，并等待一个冷却周期再处理新的二维码。
     */
    fun resume() {
        retryAfterMillis.set(nowMillis() + cooldownMillis)
        scanning.set(false)
        paused.set(false)
    }

    private fun isCoolingDown(): Boolean {
        val retryAt = retryAfterMillis.get()
        return retryAt != NO_COOLDOWN && nowMillis() < retryAt
    }

    private companion object {
        const val NANOS_PER_MILLISECOND = 1_000_000L
        const val DEFAULT_COOLDOWN_MILLIS = 1_500L
        const val NO_COOLDOWN = Long.MIN_VALUE
    }
}
