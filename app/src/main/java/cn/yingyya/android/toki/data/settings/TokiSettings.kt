package cn.yingyya.android.toki.data.settings

import cn.yingyya.android.toki.core.security.AppLockTimeout

data class TokiSettings(
    val hideCodes: Boolean = false,
    val allowScreenshots: Boolean = true,
    val requireUnlock: Boolean = false,
    val autoLockTimeoutSeconds: Int = AppLockTimeout.DEFAULT_SECONDS
)
