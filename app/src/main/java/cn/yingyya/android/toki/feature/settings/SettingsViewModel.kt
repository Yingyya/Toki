package cn.yingyya.android.toki.feature.settings

import android.net.Uri
import androidx.lifecycle.viewModelScope
import cn.yingyya.android.toki.R
import cn.yingyya.android.toki.core.backup.BackupException
import cn.yingyya.android.toki.core.security.AppLockAuthenticationResult
import cn.yingyya.android.toki.core.security.AppLockController
import cn.yingyya.android.toki.core.security.AppLockTimeout
import cn.yingyya.android.toki.core.ui.BaseEventViewModel
import cn.yingyya.android.toki.data.backup.BackupRepository
import cn.yingyya.android.toki.data.settings.SettingsRepository
import cn.yingyya.android.toki.data.settings.TokiSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val appLockController: AppLockController,
    private val backupRepository: BackupRepository,
) : BaseEventViewModel<SettingsEvent>() {
    /**
     * 保存当前正在执行的备份操作；`null` 表示当前空闲
     */
    private val _backupOperation = MutableStateFlow<BackupOperation?>(null)

    /**
     * 供设置界面观察的备份操作状态
     */
    val backupOperation = _backupOperation.asStateFlow()

    /**
     * 等待用户在系统文件选择器中确认导出目标时暂存的备份密码。
     *
     * 密码在选定目标后交给导出流程，或在取消、页面销毁时覆盖清零。
     */
    private var pendingExportPassword: CharArray? = null

    /**
     * 设备当前是否支持启用应用锁。
     *
     * 此状态在每次调用 [refreshAppLockSupport] 时重新查询，以反映设备锁屏和
     * 生物识别配置的变化。
     */
    private val _canEnableAppLock = MutableStateFlow(appLockController.isSupported())

    /**
     * 供设置界面观察的应用锁可用性状态。
     */
    val canEnableAppLock: StateFlow<Boolean> = _canEnableAppLock.asStateFlow()

    /**
     * 重新查询设备是否支持应用锁并更新 [canEnableAppLock]。
     *
     * 设置界面在返回前台时调用此方法，以感知用户在系统设置中新增或移除锁屏、
     * 指纹和人脸等认证方式。
     */
    fun refreshAppLockSupport() {
        _canEnableAppLock.value = appLockController.isSupported()
    }

    /**
     * 通过系统认证验证身份，并在成功时一次完成应用锁授予的认证密钥封装。
     *
     * @param onResult 系统认证与密钥封装均成功时以 `true` 回调，否则为 `false`。
     */
    fun verifyAppLock(onResult: (Boolean) -> Unit) {
        appLockController.unlockIfNeeded(enableLock = true) { result ->
            val success = result == AppLockAuthenticationResult.Success
            if (success) {
                appLockController.unlock()
            }
            onResult(success)
        }
    }

    val settings = settingsRepository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TokiSettings()
    )

    fun setHideCodes(value: Boolean) {
        viewModelScope.launch {
            settingsRepository.setHideCodes(value)
        }
    }

    fun setAllowScreenshots(value: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAllowScreenshots(value)
        }
    }

    fun setRequireUnlock(value: Boolean) {
        if (value && !_canEnableAppLock.value) {
            return
        }
        appLockController.updateSettings(value, settings.value.autoLockTimeoutSeconds)
        viewModelScope.launch {
            settingsRepository.setRequireUnlock(value)
        }
    }

    fun setAutoLockTimeoutSeconds(value: Int) {
        val timeoutSeconds = AppLockTimeout.coerce(value)
        appLockController.updateSettings(
            requireUnlock = settings.value.requireUnlock,
            autoLockTimeoutSeconds = timeoutSeconds,
        )
        viewModelScope.launch {
            settingsRepository.setAutoLockTimeoutSeconds(timeoutSeconds)
        }
    }

    fun exportBackup(uri: Uri, password: CharArray) {
        runBackupOperation(BackupOperation.Export, password) {
            backupRepository.export(uri, password)
            sendEvent(SettingsEvent.ShowMessage(R.string.backup_exported_toast))
        }
    }

    /**
     * 暂存已通过校验的导出密码，随后由系统文件选择器创建目标文件。
     *
     * 只有选择目标成功后才开始写入，避免在密码确认前创建空文件。
     *
     * @return 成功暂存并可以启动文件选择器时返回 `true`。
     */
    fun prepareBackupExport(password: CharArray): Boolean {
        if (_backupOperation.value != null || pendingExportPassword != null) {
            password.fill('\u0000')
            sendEvent(SettingsEvent.ShowMessage(R.string.backup_in_progress_toast))
            return false
        }
        pendingExportPassword = password
        return true
    }

    /**
     * 使用之前暂存的密码导出到系统文件选择器返回的目标。
     */
    internal fun exportPendingBackup(uri: Uri) {
        val password = takePendingExportPassword()
        if (password == null) {
            sendEvent(SettingsEvent.ShowMessage(R.string.backup_operation_failed))
            return
        }
        exportBackup(uri, password)
    }

    /**
     * 取出待导出密码并清空暂存引用，供系统文件选择器返回后启动导出。
     */
    internal fun takePendingExportPassword(): CharArray? {
        val password = pendingExportPassword
        pendingExportPassword = null
        return password
    }

    /**
     * 用户取消目标文件选择或系统未返回 URI 时丢弃暂存密码。
     */
    fun cancelPendingBackupExport() {
        pendingExportPassword?.fill('\u0000')
        pendingExportPassword = null
    }

    fun importBackup(uri: Uri, password: CharArray) {
        runBackupOperation(BackupOperation.Import, password) {
            val result = backupRepository.import(uri, password)
            sendEvent(
                SettingsEvent.ShowMessage(
                    messageRes = R.string.backup_restored_accounts,
                    formatArgs = listOf(result.accountCount),
                )
            )
        }
    }

    private fun runBackupOperation(
        operationType: BackupOperation,
        password: CharArray,
        operation: suspend () -> Unit,
    ) {
        if (_backupOperation.value != null) {
            password.fill('\u0000')
            sendEvent(SettingsEvent.ShowMessage(R.string.backup_in_progress_toast))
            return
        }

        _backupOperation.value = operationType
        viewModelScope.launch {
            try {
                operation()
            } catch (error: CancellationException) {
                throw error
            } catch (error: BackupException) {
                password.fill('\u0000')
                sendEvent(SettingsEvent.ShowMessage(error.toUserMessageRes()))
            } catch (_: Exception) {
                password.fill('\u0000')
                sendEvent(SettingsEvent.ShowMessage(R.string.backup_operation_failed))
            } finally {
                password.fill('\u0000')
                _backupOperation.value = null
            }
        }
    }

    override fun onCleared() {
        cancelPendingBackupExport()
        super.onCleared()
    }
}
