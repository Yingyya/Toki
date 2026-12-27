package cn.yingyya.android.toki.core.security

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 管理应用锁在当前进程中的内存会话状态。
 *
 * 会话创建时默认为锁定状态。应用失去前台焦点时记录首次离开时间，重新获得
 * 前台焦点后根据离开时长和配置的锁定延迟决定是否重新锁定。分屏或小窗等只
 * 暂停而不停止的场景也使用相同计时规则。此类只负责会话状态和计时，不持久化
 * 设置，也不发起系统身份验证。
 *
 * @param elapsedRealtimeMillis 返回单调递增时钟毫秒值的函数，用于计算应用失去前台焦点后的时长，不受系统墙上时间调整影响。
 */
internal class AppLockSession(
    private val elapsedRealtimeMillis: () -> Long,
) {
    /**
     * 可变的内部锁定状态；所有会话操作都在当前协程上下文中更新此值
     */
    private val _locked = MutableStateFlow(true)

    /**
     * 对外暴露的只读锁定状态，初始为已锁定
     */
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    /**
     * 本次失去前台焦点的首次记录时间；`null` 表示当前没有待计算的离开时段。
     *
     * 重复收到失去焦点的回调时不会覆盖该值，直到重新获得前台焦点或停用应用锁。
     */
    private var backgroundedAtMillis: Long? = null

    /**
     * 停用应用锁并解除当前会话锁定。
     *
     * 此方法同时清除尚未结束的离开计时，避免以后重新启用应用锁时沿用旧时间。
     */
    fun disable() {
        backgroundedAtMillis = null
        _locked.value = false
    }

    /**
     * 解除当前会话的锁定状态。
     *
     * 此方法只更新内存中的锁定状态，不修改待处理的离开计时；调用方应在完成
     * 身份验证后调用。
     */
    fun unlock() {
        _locked.value = false
    }

    /**
     * 记录应用失去前台焦点的时间。
     *
     * 未启用应用锁时会清除可能残留的计时。启用应用锁时只记录首次失去前台焦点
     * 的时间，后续重复回调不会重置计时起点。
     *
     * @param requireUnlock 当前是否启用了应用锁。
     */
    fun onAppBackgrounded(requireUnlock: Boolean) {
        if (!requireUnlock) {
            backgroundedAtMillis = null
            return
        }
        if (backgroundedAtMillis == null) {
            backgroundedAtMillis = elapsedRealtimeMillis()
        }
    }

    /**
     * 在应用重新获得前台焦点时检查离开时长，并按需要重新锁定会话。
     *
     * 无论是否需要锁定，都会先清除本次计时。未启用应用锁或没有对应的离开
     * 记录时不会改变当前锁定状态。启用应用锁时，如果经过的时长达到配置的锁定
     * 延迟，则将会话设为锁定；配置为 0 秒时立即锁定。已经锁定的会话不会因此
     * 被解锁，仍需调用 [unlock] 才能解除锁定。
     *
     * @param requireUnlock 当前是否启用了应用锁。
     * @param timeoutSeconds 离开应用后允许保持解锁的秒数，超出支持范围时会被
     * [AppLockTimeout.coerce] 修正。
     */
    fun onAppForegrounded(requireUnlock: Boolean, timeoutSeconds: Int) {
        val backgroundedAt = backgroundedAtMillis
        backgroundedAtMillis = null
        if (!requireUnlock || backgroundedAt == null) return

        val elapsedMillis = (elapsedRealtimeMillis() - backgroundedAt).coerceAtLeast(0L)
        val timeoutMillis = AppLockTimeout.coerce(timeoutSeconds).toLong() * MILLIS_PER_SECOND
        if (elapsedMillis >= timeoutMillis) {
            _locked.value = true
        }
    }

    private companion object {
        /**
         * 将秒转换为毫秒时使用的换算常量。
         */
        const val MILLIS_PER_SECOND = 1_000L
    }
}
