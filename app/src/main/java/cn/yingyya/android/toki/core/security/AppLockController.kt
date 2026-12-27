package cn.yingyya.android.toki.core.security

/**
 * 设置界面使用的应用锁控制能力。
 *
 * 将界面状态管理与系统生物识别实现解耦，使设备能力变化后可以重新查询，
 * 也便于在单元测试中验证刷新与配置更新行为。
 */
interface AppLockController {
    /**
     * 检查设备当前是否支持使用应用锁。
     *
     * @return 设备至少支持一种允许的身份验证方式时返回 `true`，否则返回 `false`。
     */
    fun isSupported(): Boolean

    /**
     * 通过系统身份验证验证用户身份。
     *
     * @param enableLock 是否将本次认证用于开启应用锁对应的密钥保护。
     * @param onResult 返回本次身份验证的详细结果。
     */
    fun unlockIfNeeded(
        enableLock: Boolean = false,
        onResult: (AppLockAuthenticationResult) -> Unit = {},
    )

    /**
     * 解除内存中的锁定状态。
     */
    fun unlock()

    /**
     * 更新应用锁配置。
     *
     * @param requireUnlock 是否启用应用锁。
     * @param autoLockTimeoutSeconds 离开应用后经过多少秒再次锁定。
     */
    fun updateSettings(
        requireUnlock: Boolean,
        autoLockTimeoutSeconds: Int,
    )
}
