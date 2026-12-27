package cn.yingyya.android.toki.data.accounts

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import cn.yingyya.android.toki.core.coroutines.IODispatcher
import cn.yingyya.android.toki.core.crypto.Base32.decodeToBase32
import cn.yingyya.android.toki.core.crypto.EncryptedSecret
import cn.yingyya.android.toki.core.crypto.SecretCipher
import cn.yingyya.android.toki.core.otp.HmacAlgorithm
import cn.yingyya.android.toki.core.otp.OTP
import cn.yingyya.android.toki.core.otp.totp.TimeOneTimePasswordConfig
import cn.yingyya.android.toki.core.otp.totp.totp
import cn.yingyya.android.toki.core.time.TimeProvider
import cn.yingyya.android.toki.data.database.AccountDao
import cn.yingyya.android.toki.data.database.AccountEntity
import cn.yingyya.android.toki.data.database.TokiDatabase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

@Singleton
class DefaultAccountRepository @Inject constructor(
    private val dao: AccountDao,
    private val database: TokiDatabase,
    private val timeProvider: TimeProvider,
    private val secretCipher: SecretCipher,
    private val secretMigrationManager: AccountSecretMigrationManager,
    @IODispatcher
    private val ioDispatcher: CoroutineDispatcher,
    private val otp: OTP
) :
    AccountRepository {
    override fun observeAccounts(): Flow<List<Account>> {
        return dao.observeAll().map { entities ->
            entities.map(AccountEntity::toDomain)
        }
    }

    override fun getAllAccounts(): List<Account> {
        return dao.getAll().map(AccountEntity::toDomain)
    }

    override suspend fun addAccount(
        issuer: String,
        accountName: String,
        secretBase32: String,
        algorithm: HmacAlgorithm,
        digits: Int,
        period: Int
    ): Account = withContext(ioDispatcher) {
        database.withTransaction {
            val bytes = secretBase32.decodeToBase32()
            try {
                // 指纹校验
                val fingerprint = sha256Hex(bytes)

                if (dao.findByFingerprint(fingerprint) != null) {
                    throw DuplicateAccountException()
                }
                val id = UUID.randomUUID().toString().replace("-", "")

                // secret 加密
                val encrypted = secretCipher.encrypt(id, bytes)

                val now = timeProvider.now()
                val entity = AccountEntity(
                    id = id,
                    issuer = issuer,
                    accountName = accountName,
                    fingerprint = fingerprint,
                    secretCipher = encrypted.cipherText,
                    secretIv = encrypted.iv,
                    algorithm = algorithm.jcaName,
                    digits = digits,
                    period = period,
                    createdAt = now.toEpochMilliseconds(),
                    updatedAt = now.toEpochMilliseconds(),
                    sortOrder = dao.maxSortOrder() + 1
                )
                val catching = runCatching { dao.insert(entity) }
                if (catching.isFailure && catching.exceptionOrNull() is SQLiteConstraintException) {
                    throw DuplicateAccountException()
                } else if (catching.isFailure) {
                    catching.exceptionOrNull()?.let {
                        throw it
                    }
                }

                entity.toDomain()
            } finally {
                bytes.fill(0)
            }
        }
    }

    override suspend fun generateCode(account: Account): String =
        withContext(ioDispatcher) {
            secretMigrationManager.migrateLegacySecrets()
            val currentAccount = dao.getById(account.id.value)?.toDomain() ?: account
            val secret = secretCipher.decrypt(
                currentAccount.id.value,
                EncryptedSecret(currentAccount.secretCipher, currentAccount.secretIv)
            )
            try {
                otp.totp(
                    TimeOneTimePasswordConfig(
                        secret = secret,
                        digits = currentAccount.digits,
                        algorithm = currentAccount.algorithm,
                        step = currentAccount.period.seconds
                    )
                )
            } finally {
                secret.fill(0)
            }
        }

    override suspend fun deleteAccount(id: AccountId): Boolean {
        return withContext(ioDispatcher) {
            dao.deleteById(id.value) > 0
        }
    }

    override suspend fun reorderAccounts(orderedIds: List<AccountId>) {
        database.withTransaction {
            orderedIds.forEachIndexed { index, id ->
                dao.updateSortOrder(id.toEntityId(), index)
            }
        }
    }

    override suspend fun updateAccount(account: Account): Boolean {
        val entity = account.copy(updatedAt = timeProvider.now()).toEntity()

        return dao.update(entity) > 0
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString(separator = "") { byte ->
                (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
            }

}
