/**
 * 验证账号仓库与 Room、密钥加密及时间来源协作时的数据一致性。
 */
package cn.yingyya.android.toki.data.accounts

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.yingyya.android.toki.core.crypto.EncryptedSecret
import cn.yingyya.android.toki.core.crypto.SecretCipher
import cn.yingyya.android.toki.core.crypto.Base32
import cn.yingyya.android.toki.core.otp.HmacAlgorithm
import cn.yingyya.android.toki.core.otp.OTP
import cn.yingyya.android.toki.core.time.TimeProvider
import cn.yingyya.android.toki.data.database.AccountEntity
import cn.yingyya.android.toki.data.database.TokiDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.time.Instant

@RunWith(AndroidJUnit4::class)
class DefaultAccountRepositoryTest {
    private lateinit var database: TokiDatabase
    private lateinit var secretCipher: SecretCipher
    private lateinit var timeProvider: FakeTimeProvider
    private lateinit var repository: DefaultAccountRepository
    private lateinit var secretNamespace: String

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, TokiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        secretNamespace = "account-repository-test-${UUID.randomUUID()}"
        secretCipher = SecretCipher(context, secretNamespace)
        timeProvider = FakeTimeProvider(59_000L)
        repository = DefaultAccountRepository(
            dao = database.accountDao(),
            database = database,
            timeProvider = timeProvider,
            secretCipher = secretCipher,
            secretMigrationManager = AccountSecretMigrationManager(
                dao = database.accountDao(),
                database = database,
                secretCipher = secretCipher,
                ioDispatcher = Dispatchers.IO,
            ),
            ioDispatcher = Dispatchers.IO,
            otp = OTP(timeProvider),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `added secrets are encrypted and generate RFC 6238 codes`() = runBlocking {
        val sha256Secret = "12345678901234567890123456789012"
            .encodeToByteArray()
        val sha512Secret =
            "1234567890123456789012345678901234567890123456789012345678901234"
                .encodeToByteArray()

        val sha256Account = repository.addAccount(
            issuer = "Example",
            accountName = "sha256",
            secretBase32 = Base32.encode(sha256Secret),
            algorithm = HmacAlgorithm.SHA256,
            digits = 8,
            period = 30,
        )
        val sha512Account = repository.addAccount(
            issuer = "Example",
            accountName = "sha512",
            secretBase32 = Base32.encode(sha512Secret),
            algorithm = HmacAlgorithm.SHA512,
            digits = 8,
            period = 30,
        )

        assertEquals(0, sha256Account.sortOrder)
        assertEquals(1, sha512Account.sortOrder)
        assertEquals(
            Instant.fromEpochMilliseconds(59_000L),
            sha256Account.createdAt,
        )
        assertArrayEquals(
            sha256Secret,
            secretCipher.decrypt(
                sha256Account.id.value,
                EncryptedSecret(
                    sha256Account.secretCipher,
                    sha256Account.secretIv,
                ),
            ),
        )
        assertFalse(sha256Secret.contentEquals(sha256Account.secretCipher))
        assertEquals("46119246", repository.generateCode(sha256Account))
        assertEquals("90693936", repository.generateCode(sha512Account))

        val stored = database.accountDao().getAll().first()
        assertEquals("HmacSHA256", stored.algorithm)
        assertEquals(HmacAlgorithm.SHA256, stored.toDomain().algorithm)
    }

    @Test
    fun `duplicate secret is rejected without leaving a partial row`() = runBlocking {
        val secret = Base32.encode("12345678901234567890".encodeToByteArray())
        repository.addAccount(
            issuer = "First",
            accountName = "first",
            secretBase32 = secret,
            algorithm = HmacAlgorithm.SHA1,
            digits = 6,
            period = 30,
        )

        val error = runCatching {
            repository.addAccount(
                issuer = "Second",
                accountName = "second",
                secretBase32 = secret,
                algorithm = HmacAlgorithm.SHA1,
                digits = 6,
                period = 30,
            )
        }.exceptionOrNull()

        assertTrue(error is DuplicateAccountException)
        assertEquals(1, repository.getAllAccounts().size)
    }

    @Test
    fun `invalid base32 is rejected without leaving a partial row`() = runBlocking {
        val error = runCatching {
            repository.addAccount(
                issuer = "Example",
                accountName = "alice",
                secretBase32 = "0189",
                algorithm = HmacAlgorithm.SHA1,
                digits = 6,
                period = 30,
            )
        }.exceptionOrNull()

        assertTrue(error is IllegalArgumentException)
        assertTrue(repository.getAllAccounts().isEmpty())
    }

    @Test
    fun `accounts can be reordered updated and deleted`() = runBlocking {
        val first = addAccount("first", "GEZDGNBVGY3TQOJQ")
        val second = addAccount("second", "MFRGGZDFMZTWQ2LK")
        val third = addAccount("third", "ONSWG4TFOQ======")

        repository.reorderAccounts(listOf(third.id, first.id, second.id))

        val reordered = repository.getAllAccounts()
        assertEquals(
            listOf(third.id, first.id, second.id),
            reordered.map(Account::id),
        )
        assertEquals(listOf(0, 1, 2), reordered.map(Account::sortOrder))

        timeProvider.currentTimeMillis = 120_000L
        val updated = second.copy(
            issuer = "Updated issuer",
            accountName = "updated account",
            digits = 8,
            period = 60,
        )

        assertTrue(repository.updateAccount(updated))
        val stored = repository.getAllAccounts()
            .first { it.id == second.id }
        assertEquals("Updated issuer", stored.issuer)
        assertEquals("updated account", stored.accountName)
        assertEquals(8, stored.digits)
        assertEquals(60, stored.period)
        assertEquals(
            Instant.fromEpochMilliseconds(120_000L),
            stored.updatedAt,
        )
        assertFalse(repository.updateAccount(updated.copy(id = AccountId("missing"))))

        assertTrue(repository.deleteAccount(first.id))
        assertFalse(repository.deleteAccount(first.id))
        assertEquals(
            listOf(third.id, second.id),
            repository.getAllAccounts().map(Account::id),
        )
    }

    @Test
    fun `generate code throws when the stored ciphertext cannot be decrypted`() =
        runBlocking {
            val account = addAccount("account", "GEZDGNBVGY3TQOJQ")
            val undecryptable = account.copy(id = AccountId("different-id"))

            val error = runCatching {
                repository.generateCode(undecryptable)
            }.exceptionOrNull()

            assertNotNull(error)
            assertFalse(error is kotlinx.coroutines.CancellationException)
        }

    @Test
    fun `generated account id is a non blank stable identifier`() = runBlocking {
        val account = addAccount("account", "GEZDGNBVGY3TQOJQ")

        assertNotNull(account.id)
        assertTrue(account.id.value.matches(Regex("[0-9a-f]{32}")))
        assertEquals(account.id, repository.getAllAccounts().single().id)
    }

    @Test
    fun `legacy account secrets migrate before generating a code`() = runBlocking {
        secretCipher.setLockEnabled(false)
        val accountId = "legacy-${UUID.randomUUID()}"
        val plainSecret = "12345678901234567890".encodeToByteArray()
        val encrypted = encryptWithLegacyKey(accountId, plainSecret)
        val entity = AccountEntity(
            id = accountId,
            issuer = "Example",
            accountName = "legacy",
            fingerprint = "legacy-fingerprint-$accountId",
            secretCipher = encrypted.cipherText,
            secretIv = encrypted.iv,
            algorithm = HmacAlgorithm.SHA1.jcaName,
            digits = 6,
            period = 30,
            createdAt = 0L,
            updatedAt = 0L,
            sortOrder = 0,
        )
        database.accountDao().insert(entity)

        assertNotNull(repository.generateCode(entity.toDomain()))

        val migrated = database.accountDao().getAll().single()
        assertEquals(13, migrated.secretIv.size)
        assertFalse(migrated.secretCipher.contentEquals(encrypted.cipherText))
        assertArrayEquals(
            plainSecret,
            secretCipher.decrypt(
                migrated.id,
                EncryptedSecret(migrated.secretCipher, migrated.secretIv),
            ),
        )
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        assertFalse(keyStore.containsAlias("${secretNamespace}_legacy_data_v1"))
    }

    private fun encryptWithLegacyKey(
        accountId: String,
        plainSecret: ByteArray,
    ): EncryptedSecret {
        val alias = "${secretNamespace}_legacy_data_v1"
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val key = (keyStore.getKey(alias, null) as? SecretKey) ?: createLegacyKey(alias)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(accountId.toByteArray(Charsets.UTF_8))
        return EncryptedSecret(
            cipherText = cipher.doFinal(plainSecret),
            iv = cipher.iv,
        )
    }

    private fun createLegacyKey(alias: String): SecretKey {
        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore",
        )
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private suspend fun addAccount(
        accountName: String,
        secretBase32: String,
    ): Account =
        repository.addAccount(
            issuer = "Example",
            accountName = accountName,
            secretBase32 = secretBase32,
            algorithm = HmacAlgorithm.SHA1,
            digits = 6,
            period = 30,
        )

    private class FakeTimeProvider(
        var currentTimeMillis: Long,
    ) : TimeProvider {
        override fun currentTimeMillis(): Long = currentTimeMillis

        override fun elapsedRealtimeMillis(): Long = currentTimeMillis

        override fun epochSecond(): Long = currentTimeMillis / 1_000L

        override fun now(): Instant =
            Instant.fromEpochMilliseconds(currentTimeMillis)
    }
}
