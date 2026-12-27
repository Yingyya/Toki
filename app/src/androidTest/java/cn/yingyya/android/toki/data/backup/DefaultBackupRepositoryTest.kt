/**
 * 验证备份仓库的事务回滚、账号替换和本机密钥重新加密流程。
 */
package cn.yingyya.android.toki.data.backup

import android.content.Context
import android.content.ContentValues
import android.provider.MediaStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.yingyya.android.toki.core.crypto.AesGcmCipher
import cn.yingyya.android.toki.core.backup.BackupBinaryEncoder
import cn.yingyya.android.toki.core.backup.BackupErrorCode
import cn.yingyya.android.toki.core.backup.BackupException
import cn.yingyya.android.toki.core.backup.BackupExporter
import cn.yingyya.android.toki.core.backup.BackupFormat
import cn.yingyya.android.toki.core.backup.BackupImporter
import cn.yingyya.android.toki.core.backup.BackupRandom
import cn.yingyya.android.toki.core.backup.BackupSecretCodec
import cn.yingyya.android.toki.core.backup.KeyDerivation
import cn.yingyya.android.toki.core.crypto.EncryptedSecret
import cn.yingyya.android.toki.core.crypto.SecretCipher
import cn.yingyya.android.toki.core.otp.HmacAlgorithm
import cn.yingyya.android.toki.data.accounts.Account
import cn.yingyya.android.toki.data.accounts.AccountId
import cn.yingyya.android.toki.data.accounts.AccountSecretMigrationManager
import cn.yingyya.android.toki.data.database.AccountEntity
import cn.yingyya.android.toki.data.database.TokiDatabase
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID
import kotlin.time.Instant

@RunWith(AndroidJUnit4::class)
class DefaultBackupRepositoryTest {
    private lateinit var context: Context
    private lateinit var database: TokiDatabase
    private lateinit var secretCodec: PlainBackupSecretCodec
    private lateinit var defaultSecretCipher: SecretCipher
    private lateinit var repository: DefaultBackupRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, TokiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        secretCodec = PlainBackupSecretCodec()
        defaultSecretCipher = SecretCipher(
            context,
            "backup-repository-test-${UUID.randomUUID()}",
        )
        repository = repositoryWith(secretCodec)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `missing end rolls back all account changes`() = runBlocking {
        val existing = entity("existing", byteArrayOf(9, 8, 7))
        database.accountDao().insert(existing)
        val bytes = exportBackup(
            accounts = listOf(
                account("first", "111111".encodeToByteArray()),
                account("second", "222222".encodeToByteArray()),
            ),
            codec = secretCodec,
        )
        val withoutEnd = bytes.copyOf(lastRecordStart(bytes))

        val error = runCatching {
            repository.import(
                ByteArrayInputStream(withoutEnd),
                TEST_PASSWORD.toCharArray(),
            )
        }.exceptionOrNull()

        assertTrue(error is BackupException)
        assertEquals(BackupErrorCode.MISSING_END, (error as BackupException).code)
        assertEquals(listOf(existing), database.accountDao().getAll())
    }

    @Test
    fun `successful import atomically replaces account rows`() = runBlocking {
        database.accountDao().insert(entity("old", byteArrayOf(1)))
        val secretOne = "first restored secret".encodeToByteArray()
        val secretTwo = "second restored secret".encodeToByteArray()
        val bytes = exportBackup(
            accounts = listOf(
                account("first", secretOne, HmacAlgorithm.SHA256, digits = 8, period = 45),
                account("second", secretTwo, HmacAlgorithm.SHA512, sortOrder = 3),
            ),
            codec = secretCodec,
        )

        val result = repository.import(
            ByteArrayInputStream(bytes),
            TEST_PASSWORD.toCharArray(),
        )
        val stored = database.accountDao().getAll()

        assertEquals(2, result.accountCount)
        assertEquals(2, stored.size)
        assertTrue(stored.none { it.id == "old" })
        assertTrue(stored.none { it.id.startsWith("source-") })
        assertEquals(
            setOf(sha256(secretOne), sha256(secretTwo)),
            stored.map(AccountEntity::fingerprint).toSet(),
        )
        assertTrue(stored.any { it.secretCipher.contentEquals(secretOne) })
        assertTrue(stored.any { it.secretCipher.contentEquals(secretTwo) })
        assertTrue(stored.all { it.secretIv.size == BackupFormat.IV_LENGTH })
        assertEquals(secretCodec.protectedIds.toSet(), stored.map(AccountEntity::id).toSet())
    }

    @Test
    fun `android keystore secrets are decrypted and reencrypted for restored accounts`() =
        runBlocking {
            val secretCipher = SecretCipher(
                context,
                "backup-keystore-test-${UUID.randomUUID()}",
            )
            val keystoreCodec = AndroidBackupSecretCodec(secretCipher)
            val plainSecret = "keystore integration secret".encodeToByteArray()
            val encrypted = secretCipher.encrypt("source-keystore-id", plainSecret)
            val source = account(
                name = "keystore",
                secret = plainSecret,
            ).copy(
                id = AccountId("source-keystore-id"),
                secretCipher = encrypted.cipherText,
                secretIv = encrypted.iv,
            )
            val bytes = exportBackup(
                accounts = listOf(source),
                codec = keystoreCodec,
            )
            val keystoreRepository = repositoryWith(
                codec = keystoreCodec,
                migrationCipher = secretCipher,
            )

            val result = keystoreRepository.import(
                ByteArrayInputStream(bytes),
                TEST_PASSWORD.toCharArray(),
            )

            val restored = database.accountDao().getAll().single()
            val restoredSecret = secretCipher.decrypt(
                restored.id,
                EncryptedSecret(restored.secretCipher, restored.secretIv),
            )
            assertEquals(1, result.accountCount)
            assertTrue(restored.id != source.id.value)
            assertArrayEquals(plainSecret, restoredSecret)
            assertFalse(restored.secretCipher.contentEquals(encrypted.cipherText))
        }

    @Test
    fun `export writes the complete backup to the selected document`() = runBlocking {
        insertProtectedAccount("existing", "secret")
        val destination = createDestination()
        val staleContent = ByteArray(4_096) { 0x5A }
        try {
            context.contentResolver.openOutputStream(destination, "wt")
                ?.use { it.write(staleContent) }

            repository.export(destination, TEST_PASSWORD.toCharArray())

            val exported = context.contentResolver.openInputStream(destination)
                ?.use { it.readBytes() }
                ?: error("无法读取导出的测试文件")
            assertTrue(exported.size < staleContent.size)
            val restoredDatabase = Room.inMemoryDatabaseBuilder(
                context,
                TokiDatabase::class.java,
            ).allowMainThreadQueries().build()
            try {
                val restored = repositoryWith(
                    codec = secretCodec,
                    targetDatabase = restoredDatabase,
                )
                    .import(ByteArrayInputStream(exported), TEST_PASSWORD.toCharArray())

                assertEquals(1, restored.accountCount)
                assertEquals(
                    listOf("existing"),
                    restoredDatabase.accountDao().getAll().map(AccountEntity::accountName),
                )
            } finally {
                restoredDatabase.close()
            }
        } finally {
            context.contentResolver.delete(destination, null, null)
        }
    }

    @Test
    fun `failed export preserves an existing destination document`() = runBlocking {
        insertProtectedAccount("existing", "secret")
        val destination = createDestination()
        val original = "existing backup content".encodeToByteArray()
        try {
            context.contentResolver.openOutputStream(destination, "w")
                ?.use { it.write(original) }
            database.accountDao().insert(entity("legacy", "legacy secret".encodeToByteArray()))

            val error = runCatching {
                repository.export(destination, TEST_PASSWORD.toCharArray())
            }.exceptionOrNull()

            assertTrue(error is BackupException)
            val preserved = context.contentResolver.openInputStream(destination)
                ?.use { it.readBytes() }
            assertArrayEquals(original, preserved)
        } finally {
            context.contentResolver.delete(destination, null, null)
        }
    }

    private suspend fun insertProtectedAccount(id: String, secret: String) {
        val encrypted = defaultSecretCipher.encrypt(
            accountId = id,
            plainSecret = secret.encodeToByteArray(),
        )
        database.accountDao().insert(
            entity(id, encrypted.cipherText).copy(secretIv = encrypted.iv),
        )
    }

    private fun repositoryWith(
        codec: BackupSecretCodec,
        migrationCipher: SecretCipher = defaultSecretCipher,
        targetDatabase: TokiDatabase = database,
    ): DefaultBackupRepository =
        DefaultBackupRepository(
            context = context,
            database = targetDatabase,
            accountDao = targetDatabase.accountDao(),
            exporter = BackupExporter(
                encoder = BackupBinaryEncoder(),
                keyDerivation = KeyDerivation(),
                cipher = AesGcmCipher(),
                random = TestRandom(),
                secretCodec = codec,
            ),
            importer = BackupImporter(
                decoder = cn.yingyya.android.toki.core.backup.BackupBinaryDecoder(),
                keyDerivation = KeyDerivation(),
                cipher = AesGcmCipher(),
            ),
            secretCodec = codec,
            secretMigrationManager = AccountSecretMigrationManager(
                dao = targetDatabase.accountDao(),
                database = targetDatabase,
                secretCipher = migrationCipher,
                ioDispatcher = Dispatchers.IO,
            ),
            ioDispatcher = Dispatchers.IO,
        )

    private fun createDestination(): android.net.Uri {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, "toki-backup-test-${UUID.randomUUID()}.toki")
            put(MediaStore.Downloads.MIME_TYPE, BackupFormat.MIME_TYPE)
            put(MediaStore.Downloads.RELATIVE_PATH, "Download/TokiTest")
        }
        return checkNotNull(
            context.contentResolver.insert(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                values,
            )
        ) {
            "无法创建导出的测试文件"
        }
    }

    private suspend fun exportBackup(
        accounts: List<Account>,
        codec: BackupSecretCodec,
    ): ByteArray {
        val output = ByteArrayOutputStream()
        BackupExporter(
            encoder = BackupBinaryEncoder(),
            keyDerivation = KeyDerivation(),
            cipher = AesGcmCipher(),
            random = TestRandom(),
            secretCodec = codec,
        ).export(
            accounts = flow {
                accounts.forEach { emit(it) }
            },
            password = TEST_PASSWORD.toCharArray(),
            output = output,
            iterations = BackupFormat.MIN_KDF_ITERATIONS,
        )
        return output.toByteArray()
    }

    private fun account(
        name: String,
        secret: ByteArray,
        algorithm: HmacAlgorithm = HmacAlgorithm.SHA1,
        digits: Int = 6,
        period: Int = 30,
        sortOrder: Int = 0,
    ): Account =
        Account(
            id = AccountId("source-$name"),
            issuer = "Issuer",
            accountName = name,
            fingerprint = "source fingerprint",
            secretCipher = secret,
            secretIv = ByteArray(BackupFormat.IV_LENGTH),
            algorithm = algorithm,
            digits = digits,
            period = period,
            createdAt = Instant.fromEpochMilliseconds(1_000L),
            updatedAt = Instant.fromEpochMilliseconds(2_000L),
            sortOrder = sortOrder,
        )

    private fun entity(id: String, secret: ByteArray): AccountEntity =
        AccountEntity(
            id = id,
            issuer = "Old",
            accountName = id,
            fingerprint = sha256(secret),
            secretCipher = secret,
            secretIv = ByteArray(BackupFormat.IV_LENGTH),
            algorithm = HmacAlgorithm.SHA1.jcaName,
            digits = 6,
            period = 30,
            createdAt = 1_000L,
            updatedAt = 2_000L,
            sortOrder = 0,
        )

    private fun lastRecordStart(bytes: ByteArray): Int {
        var cursor = BackupFormat.HEADER_LENGTH
        var recordStart = cursor
        while (cursor < bytes.size) {
            recordStart = cursor
            val length = ByteBuffer.wrap(bytes, cursor, Int.SIZE_BYTES).int
            cursor += Int.SIZE_BYTES + length
        }
        return recordStart
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    private class PlainBackupSecretCodec : BackupSecretCodec {
        val protectedIds = mutableListOf<String>()

        override fun revealSecret(account: Account): ByteArray =
            account.secretCipher.copyOf()

        override fun protectSecret(
            accountId: String,
            plainSecret: ByteArray,
        ): EncryptedSecret {
            protectedIds += accountId
            return EncryptedSecret(
                cipherText = plainSecret.copyOf(),
                iv = ByteArray(BackupFormat.IV_LENGTH) { 0x5A },
            )
        }
    }

    private class TestRandom : BackupRandom {
        private var next = 1

        override fun nextBytes(size: Int): ByteArray =
            ByteArray(size) { next++.toByte() }
    }

    private companion object {
        const val TEST_PASSWORD = "integration password"
    }
}
