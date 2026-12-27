package cn.yingyya.android.toki.data.backup

import android.net.Uri
import cn.yingyya.android.toki.core.backup.BackupImportResult
import javax.inject.Inject
import androidx.core.net.toUri

/**
 * 按外部传入的 URI 字符串导入备份文件。
 *
 * 该抽象隔离 Android 的 [Uri] 解析，使导入流程的 ViewModel 可以在 JVM
 * 单元测试中替换为纯 Kotlin 实现。
 */
interface BackupFileImporter {
    /**
     * 验证并导入指定 URI 指向的 `.toki` 备份文件。
     *
     * @param backupUri 外部应用通过 `ACTION_VIEW` 传入的 URI 字符串。
     * @param password 用户输入的备份密码；调用方和实现均不保留此数组。
     * @return 成功导入的账号数量。
     */
    suspend fun import(
        backupUri: String,
        password: CharArray,
    ): BackupImportResult
}

/**
 * 将字符串 URI 解析为 Android [Uri] 后交给备份仓库处理。
 */
class UriBackupFileImporter @Inject constructor(
    private val backupRepository: BackupRepository,
) : BackupFileImporter {
    override suspend fun import(
        backupUri: String,
        password: CharArray,
    ): BackupImportResult =
        backupRepository.import(backupUri.toUri(), password)
}
