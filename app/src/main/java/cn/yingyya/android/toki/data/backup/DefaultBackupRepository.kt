package cn.yingyya.android.toki.data.backup

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.net.Uri
import androidx.room.withTransaction
import cn.yingyya.android.toki.core.backup.BackupErrorCode
import cn.yingyya.android.toki.core.backup.BackupException
import cn.yingyya.android.toki.core.backup.BackupExporter
import cn.yingyya.android.toki.core.backup.BackupImportResult
import cn.yingyya.android.toki.core.backup.BackupImporter
import cn.yingyya.android.toki.core.backup.BackupSecretCodec
import cn.yingyya.android.toki.core.coroutines.IODispatcher
import cn.yingyya.android.toki.data.accounts.Account
import cn.yingyya.android.toki.data.accounts.AccountId
import cn.yingyya.android.toki.data.accounts.AccountSecretMigrationManager
import cn.yingyya.android.toki.data.accounts.toDomain
import cn.yingyya.android.toki.data.database.AccountDao
import cn.yingyya.android.toki.data.database.AccountEntity
import cn.yingyya.android.toki.data.database.TokiDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject

/**
 * 协调流式备份编解码器、Room、SAF 与本机 Android Keystore 加密逻辑。
 *
 * 导出时按小批次读取账户行，再逐条发送给导出器。导入时只会在 Room 事务内
 * 写入：密码认证通过后删除旧记录，在确认 END 之前插入全部新记录。任意步骤
 * 出错都会回滚事务。
 */
class DefaultBackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: TokiDatabase,
    private val accountDao: AccountDao,
    private val exporter: BackupExporter,
    private val importer: BackupImporter,
    private val secretCodec: BackupSecretCodec,
    private val secretMigrationManager: AccountSecretMigrationManager,
    @IODispatcher private val ioDispatcher: CoroutineDispatcher,
) : BackupRepository {
    override suspend fun export(uri: Uri, password: CharArray) {
        try {
            withContext(ioDispatcher) {
                val stagingFile = File.createTempFile(
                    "toki-backup-",
                    ".tmp",
                    context.cacheDir,
                )
                try {
                    stagingFile.outputStream().use { output ->
                        export(output, password)
                    }
                    copyToDestination(uri, stagingFile)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    throw mapFileAccessError(error)
                } finally {
                    stagingFile.delete()
                }
            }
        } finally {
            password.fill('\u0000')
        }
    }

    override suspend fun import(
        uri: Uri,
        password: CharArray,
    ): BackupImportResult {
        try {
            return withContext(ioDispatcher) {
                val input = openInput(uri)
                try {
                    input.use { import(it, password) }
                } catch (error: BackupException) {
                    throw error
                } catch (error: IOException) {
                    throw BackupException(
                        BackupErrorCode.FILE_ACCESS,
                        "Unable to read the selected backup file",
                        error,
                    )
                } catch (error: SecurityException) {
                    throw BackupException(
                        BackupErrorCode.FILE_ACCESS,
                        "Access to the selected backup file was denied",
                        error,
                    )
                }
            }
        } finally {
            password.fill('\u0000')
        }
    }

    override suspend fun export(output: OutputStream, password: CharArray) {
        try {
            withContext(ioDispatcher) {
                secretMigrationManager.migrateLegacySecrets()
                val accounts = paginatedAccounts()
                exporter.export(
                    accounts = accounts,
                    password = password,
                    output = output,
                )
            }
        } finally {
            password.fill('\u0000')
        }
    }

    override suspend fun import(
        input: InputStream,
        password: CharArray,
    ): BackupImportResult {
        try {
            return withContext(ioDispatcher) {
                lateinit var result: BackupImportResult
                database.withTransaction {
                    val imported = importer.import(
                        input = input,
                        password = password,
                        onPasswordVerified = {
                            accountDao.deleteAll()
                        },
                        onAccount = { account ->
                            val accountId = AccountId.random().value
                            val encrypted = secretCodec.protectSecret(
                                accountId = accountId,
                                plainSecret = account.plainSecret,
                            )
                            val entity = AccountEntity(
                                id = accountId,
                                issuer = account.issuer,
                                accountName = account.accountName,
                                fingerprint = account.fingerprint,
                                secretCipher = encrypted.cipherText,
                                secretIv = encrypted.iv,
                                algorithm = account.algorithm.jcaName,
                                digits = account.digits,
                                period = account.period,
                                createdAt = account.createdAt.toEpochMilliseconds(),
                                updatedAt = account.updatedAt.toEpochMilliseconds(),
                                sortOrder = account.sortOrder,
                            )
                            try {
                                accountDao.insert(entity)
                            } catch (error: SQLiteConstraintException) {
                                throw BackupException(
                                    BackupErrorCode.DUPLICATE_ACCOUNT,
                                    "Restored account conflicts with another record",
                                    error,
                                )
                            }
                        },
                    )

                    result = imported
                }
                result
            }
        } finally {
            password.fill('\u0000')
        }
    }

    /**
     * 按有界大小的分页逐条发射账户，避免使用常规界面观察接口返回的完整列表，
     * 从而保持流式处理语义。
     */
    private fun paginatedAccounts(): Flow<Account> = flow {
        var offset = 0
        while (true) {
            val page = accountDao.getPage(limit = EXPORT_PAGE_SIZE, offset = offset)
            if (page.isEmpty()) break
            page.forEach { entity ->
                emit(entity.toDomain())
            }
            offset += page.size
        }
    }

    private fun openOutput(uri: Uri): OutputStream =
        try {
            context.contentResolver.openOutputStream(uri, "wt")
                ?: throw BackupException(
                    BackupErrorCode.FILE_ACCESS,
                    "Unable to open the selected backup destination",
                )
        } catch (error: BackupException) {
            throw error
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw mapFileAccessError(error)
        }

    /**
     * 将已经完整生成的备份复制到用户选择的目标文档。
     *
     * 备份内容先在私有缓存中生成，避免导出前期的读取或解密失败时提前截断
     * 用户选中的已有文件；写入失败也不会删除目标文档。
     */
    private fun copyToDestination(uri: Uri, source: File) {
        val output = openOutput(uri)
        output.use { output ->
            source.inputStream().use { input ->
                input.copyTo(output)
            }
            output.flush()
        }
    }

    private fun openInput(uri: Uri): InputStream =
        try {
            context.contentResolver.openInputStream(uri)
                ?: throw BackupException(
                    BackupErrorCode.FILE_ACCESS,
                    "Unable to open the selected backup file",
                )
        } catch (error: BackupException) {
            throw error
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            throw mapFileAccessError(error)
        }

    private fun mapFileAccessError(error: Exception): BackupException =
        when (error) {
            is BackupException -> error
            else -> BackupException(
                BackupErrorCode.FILE_ACCESS,
                "Unable to read or write the selected backup file",
                error,
            )
        }

    private companion object {
        const val EXPORT_PAGE_SIZE = 32
    }
}
