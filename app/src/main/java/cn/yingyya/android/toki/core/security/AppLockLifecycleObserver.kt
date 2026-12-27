/**
 * 将 Activity 前台焦点变化映射为应用锁计时事件。
 */
package cn.yingyya.android.toki.core.security

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner

/**
 * 观察 Activity 是否重新获得或失去前台焦点。
 *
 * 使用 [Lifecycle.Event.ON_RESUME] 执行前台检查，使用
 * [Lifecycle.Event.ON_PAUSE] 记录离开前台的时间。分屏、小窗等部分可见场景下
 * Activity 可能只收到暂停和恢复回调，不会完全停止，因此不能只依赖 `ON_STOP`
 * 判断应用是否已经不在前台。`ON_START` 也不能代替 `ON_RESUME`，因为处于
 * Started 状态的 Activity 可能仍然可见，但前台焦点属于另一窗口。
 *
 * @param onForegrounded Activity 重新获得前台焦点时执行的动作。
 * @param onPaused Activity 失去前台焦点时执行的动作。
 * @param isChangingConfigurations 当前 Activity 是否正在因配置变更而重建。
 */
internal class AppLockLifecycleObserver(
    private val onForegrounded: () -> Unit,
    private val onPaused: () -> Unit,
    private val isChangingConfigurations: () -> Boolean,
) : LifecycleEventObserver {
    /**
     * 将 Activity 生命周期事件分派给前台或暂停回调。
     */
    override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
        handle(event)
    }

    /**
     * 处理单个生命周期事件。
     *
     * 配置变更会短暂触发生命周期暂停，但重建后仍应保持原来的解锁状态，
     * 因此此时不会记录离开前台的时间。
     *
     * @param event Activity 收到的生命周期事件。
     */
    internal fun handle(event: Lifecycle.Event) {
        when (event) {
            Lifecycle.Event.ON_RESUME -> onForegrounded()

            Lifecycle.Event.ON_PAUSE -> {
                if (!isChangingConfigurations()) {
                    onPaused()
                }
            }

            else -> Unit
        }
    }
}
