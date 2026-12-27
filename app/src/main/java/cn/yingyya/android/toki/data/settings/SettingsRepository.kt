package cn.yingyya.android.toki.data.settings

import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<TokiSettings>

    suspend fun setHideCodes(value: Boolean)

    suspend fun setAllowScreenshots(value: Boolean)

    suspend fun setRequireUnlock(value: Boolean)

    suspend fun setAutoLockTimeoutSeconds(value: Int)
}
