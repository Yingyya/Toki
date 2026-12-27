/**
 * 将旧版直接由 Android Keystore 加密的账号密钥迁移到数据密钥格式。
 */
package cn.yingyya.android.toki.data.accounts

import androidx.room.withTransaction
import cn.yingyya.android.toki.core.coroutines.IODispatcher
import cn.yingyya.android.toki.core.crypto.EncryptedSecret
import cn.yingyya.android.toki.core.crypto.SecretCipher
import cn.yingyya.android.toki.data.database.AccountDao
import cn.yingyya.android.toki.data.database.AccountEntity
import cn.yingyya.android.toki.data.database.TokiDatabase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 在安全上下文中批量迁移账号的旧版加密密钥。
 *
 * 迁移在单个 Room 事务内完成。任意账号解密或重新加密失败都会回滚，避免数据库
 * 同时留下新旧两种不可预期状态。迁移是幂等的，已完成的新格式账号会被跳过。
 *
 * @param dao 用于读取和更新账号记录。
 * @param database 提供迁移事务边界。
 * @param secretCipher 提供新旧格式识别、解密和重新加密能力。
 * @param ioDispatcher 执行数据库与密码学操作的调度器。
 */
@Singleton
class AccountSecretMigrationManager @Inject constructor(
    private val dao: AccountDao,
    private val database: TokiDatabase,
    private val secretCipher: SecretCipher,
    @IODispatcher private val ioDispatcher: CoroutineDispatcher,
) {
    /**
     * 串行化同一进程内的迁移请求，避免并发事务重复处理相同账号。
     */
    private val migrationMutex = Mutex()

    /**
     * 将全部旧版账号密钥迁移到当前数据密钥格式。
     *
     * 应用锁关闭时会按需恢复设备封装数据密钥；应用锁开启但尚未完成用户认证
     * 时不会读取或修改数据库，调用方仍可通过各自的正常错误处理路径报告密钥
     * 尚未解锁。全部记录提交为当前格式后，会删除旧版无需认证的 Keystore 别名，
     * 避免历史密文长期脱离应用锁保护。
     */
    suspend fun migrateLegacySecrets() {
        if (!secretCipher.prepareDataKeyForMigration()) return

        withContext(ioDispatcher) {
            migrationMutex.withLock {
                val entities = dao.getAll()
                if (entities.any(::hasLegacySecret)) {
                    database.withTransaction {
                        entities.forEach { entity ->
                            val encrypted = entity.toEncryptedSecret()
                            val migrated = secretCipher.migrateLegacySecret(
                                accountId = entity.id,
                                encrypted = encrypted,
                            ) ?: return@forEach
                            dao.update(
                                entity.copy(
                                    secretCipher = migrated.cipherText,
                                    secretIv = migrated.iv,
                                ),
                            )
                        }
                    }
                }

                secretCipher.retireLegacyDataKey()
            }
        }
    }

    /**
     * 判断账号记录是否仍使用旧版加密格式。
     */
    private fun hasLegacySecret(entity: AccountEntity): Boolean =
        secretCipher.isLegacyFormat(entity.toEncryptedSecret())

    /**
     * 将数据库实体中的密钥字段组合为密码学格式对象。
     */
    private fun AccountEntity.toEncryptedSecret(): EncryptedSecret =
        EncryptedSecret(
            cipherText = secretCipher,
            iv = secretIv,
        )
}
