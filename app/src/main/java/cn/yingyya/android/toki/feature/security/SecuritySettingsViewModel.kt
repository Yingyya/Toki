package cn.yingyya.android.toki.feature.security

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cn.yingyya.android.toki.core.crypto.SecretCipher
import cn.yingyya.android.toki.core.security.AppDataResetter
import cn.yingyya.android.toki.core.security.AppLockManager
import cn.yingyya.android.toki.data.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 表示应用锁恢复流程中的本机数据重置状态。
 */
enum class AppDataResetState {
    Idle,
    InProgress,
    Failed,
}

@HiltViewModel
class SecuritySettingsViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    private val appLockManager: AppLockManager,
    secretCipher: SecretCipher,
    private val appDataResetter: AppDataResetter,
) : ViewModel() {
    val settings = settingsRepository.settings
        .onEach { settings ->
            appLockManager.updateSettings(
                requireUnlock = settings.requireUnlock,
                autoLockTimeoutSeconds = settings.autoLockTimeoutSeconds,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = null,
        )

    val locked = appLockManager.locked
    val secretProtectionUnlocked = secretCipher.sessionUnlocked
    val keyRecoveryRequired = secretCipher.requiresKeyReset

    private val _appDataResetState = MutableStateFlow(AppDataResetState.Idle)

    /**
     * 供锁屏界面展示数据重置进度和失败状态。
     */
    val appDataResetState: StateFlow<AppDataResetState> =
        _appDataResetState.asStateFlow()

    fun unlock() {
        appLockManager.unlock()
    }

    /**
     * 在密钥永久失效或设备凭据无法恢复时清除本机数据。
     */
    fun resetAppData() {
        if (_appDataResetState.value == AppDataResetState.InProgress) {
            return
        }
        _appDataResetState.value = AppDataResetState.InProgress
        viewModelScope.launch {
            try {
                appDataResetter.reset()
                _appDataResetState.value = AppDataResetState.Idle
            } catch (error: CancellationException) {
                _appDataResetState.value = AppDataResetState.Failed
                throw error
            } catch (_: Exception) {
                _appDataResetState.value = AppDataResetState.Failed
            }
        }
    }
}
