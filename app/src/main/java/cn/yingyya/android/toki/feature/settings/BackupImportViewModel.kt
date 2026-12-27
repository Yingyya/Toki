package cn.yingyya.android.toki.feature.settings

import androidx.annotation.StringRes
import androidx.lifecycle.viewModelScope
import cn.yingyya.android.toki.R
import cn.yingyya.android.toki.core.backup.BackupException
import cn.yingyya.android.toki.core.ui.BaseEventViewModel
import cn.yingyya.android.toki.data.backup.BackupFileImporter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 从外部应用打开备份文件后产生的一次性事件。
 */
sealed interface BackupImportEvent {
    /**
     * 展示不会中断重试流程的提示消息。
     *
     * @property messageRes 用于展示的用户提示资源。
     */
    data class ShowMessage(@StringRes val messageRes: Int) : BackupImportEvent

    /**
     * 表示备份已经完整验证并成功替换当前账号。
     *
     * @property accountCount 成功恢复的账号数量。
     */
    data class ImportCompleted(val accountCount: Int) : BackupImportEvent
}

/**
 * 外部备份导入页面的界面状态。
 *
 * @property isImporting 是否正在执行不可中断的导入任务。
 */
data class BackupImportUiState(
    val isImporting: Boolean = false,
)

/**
 * 协调从外部 URI 导入 `.toki` 文件的密码验证、进度展示和失败重试。
 *
 * 导入失败后会恢复页面密码表单，让用户可以直接重新输入密码重试；无论导入
 * 成功、失败还是被取消，传入的密码字符数组都会在结束时清零。
 */
@HiltViewModel
class BackupImportViewModel @Inject constructor(
    private val backupFileImporter: BackupFileImporter,
) : BaseEventViewModel<BackupImportEvent>() {
    private val _uiState = MutableStateFlow(BackupImportUiState())

    /**
     * 供外部备份导入页面观察的界面状态。
     */
    val uiState: StateFlow<BackupImportUiState> = _uiState.asStateFlow()

    /**
     * 使用用户输入的密码导入指定备份文件。
     *
     * 导入期间会禁用页面上的密码表单并展示不可误关闭的进度提示。失败时保持
     * 当前页面并恢复表单；成功时发送 [BackupImportEvent.ImportCompleted] 事件。
     *
     * @param backupUri 外部应用传入的备份文件 URI 字符串。
     * @param password 用户输入的密码；方法取得所有权并在任务结束时清零。
     */
    fun importBackup(
        backupUri: String,
        password: CharArray,
    ) {
        if (_uiState.value.isImporting) {
            password.fill('\u0000')
            return
        }

        _uiState.value = BackupImportUiState(isImporting = true)
        viewModelScope.launch {
            var accountCount: Int? = null
            var failureMessageRes: Int? = null
            try {
                accountCount = backupFileImporter.import(backupUri, password).accountCount
            } catch (error: CancellationException) {
                throw error
            } catch (error: BackupException) {
                failureMessageRes = error.toUserMessageRes()
            } catch (_: Exception) {
                failureMessageRes = R.string.backup_import_failed
            } finally {
                password.fill('\u0000')
            }

            val importedAccountCount = accountCount
            if (importedAccountCount != null) {
                _uiState.value = BackupImportUiState()
                sendEvent(
                    BackupImportEvent.ImportCompleted(importedAccountCount),
                )
            } else {
                showFailure(
                    failureMessageRes ?: R.string.backup_import_failed,
                )
            }
        }
    }

    private fun showFailure(@StringRes messageRes: Int) {
        _uiState.value = BackupImportUiState()
        sendEvent(BackupImportEvent.ShowMessage(messageRes))
    }
}
