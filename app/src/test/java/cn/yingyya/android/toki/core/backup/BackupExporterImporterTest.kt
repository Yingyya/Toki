/**
 * 验证流式导出导入、密码与完整性校验以及异常数据回滚前提。
 */
package cn.yingyya.android.toki.core.backup

import cn.yingyya.android.toki.core.crypto.AesGcmCipher
import cn.yingyya.android.toki.core.otp.HmacAlgorithm
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupExporterImporterTest {
    @Test
    fun `empty account backup authenticates and imports no records`() = runBlocking {
        val bytes = exportToBytes(accounts = emptyList())
        var accountCallbacks = 0

        val result = importFromBytes(bytes) {
            accountCallbacks++
        }

        assertEquals(0, result.accountCount)
        assertEquals(0, accountCallbacks)
    }

    @Test
    fun `multiple accounts round trip in a stream and clear secrets`() = runBlocking {
        val secretOne = "0123456789ABCDEFGHIJKLMNOPQRSTUV".encodeToByteArray()
        val secretTwo = "zyxwvutsrqponmlkjihgfedcba654321".encodeToByteArray()
        val accounts = listOf(
            testAccount(
                issuer = "发行者",
                name = "alice@example.com",
                secret = secretOne,
                algorithm = HmacAlgorithm.SHA256,
                digits = 8,
                period = 45,
                sortOrder = 4,
            ),
            testAccount(
                issuer = "Other",
                name = "bob@example.com",
                secret = secretTwo,
                algorithm = HmacAlgorithm.SHA512,
                digits = 6,
                period = 60,
                createdAt = 3_000L,
                updatedAt = 4_000L,
                sortOrder = 8,
            ),
        )
        val password = TEST_PASSWORD_TEXT.toCharArray()

        val bytes = exportToBytes(
            accounts = accounts,
            password = password,
        )
        assertTrue(password.all { it == '\u0000' })
        assertFalse(bytes.containsSubsequence(secretOne))
        assertFalse(bytes.containsSubsequence(secretTwo))
        assertFalse(bytes.containsSubsequence("alice@example.com".encodeToByteArray()))

        val restored = mutableListOf<BackupAccount>()
        val importedSecrets = mutableListOf<ByteArray>()
        val result = importFromBytes(bytes) { account ->
            restored += account
            importedSecrets += account.plainSecret.copyOf()
        }

        assertEquals(2, result.accountCount)
        assertEquals(listOf("发行者", "Other"), restored.map { it.issuer })
        assertEquals(listOf(4, 8), restored.map { it.sortOrder })
        assertEquals(HmacAlgorithm.SHA256, restored[0].algorithm)
        assertEquals(HmacAlgorithm.SHA512, restored[1].algorithm)
        assertArrayEquals(secretOne, importedSecrets[0])
        assertArrayEquals(secretTwo, importedSecrets[1])
        assertTrue(restored.all { account -> account.plainSecret.all { it == 0.toByte() } })
    }

    @Test
    fun `wrong password fails before any account callback and clears password`() = runBlocking {
        val bytes = exportToBytes(listOf(testAccount()))
        val wrongPassword = "not the password".toCharArray()
        var callbackCount = 0

        val error = runCatching {
            importFromBytes(bytes, password = wrongPassword) {
                callbackCount++
            }
        }.exceptionOrNull()

        assertBackupCode(BackupErrorCode.INVALID_PASSWORD, error)
        assertEquals(0, callbackCount)
        assertTrue(wrongPassword.all { it == '\u0000' })
    }

    @Test
    fun `tampered header fields select the documented format errors`() = runBlocking {
        val bytes = exportToBytes(emptyList())

        assertImportCode(
            BackupErrorCode.INVALID_FORMAT,
            bytes.copyOf().also { it[0] = 0 },
        )
        assertImportCode(
            BackupErrorCode.UNSUPPORTED_VERSION,
            bytes.copyOf().also { ByteBuffer.wrap(it).putShort(4, 2.toShort()) },
        )
        assertImportCode(
            BackupErrorCode.UNSUPPORTED_ALGORITHM,
            bytes.copyOf().also { it[6] = 2 },
        )
        assertImportCode(
            BackupErrorCode.INVALID_KDF_PARAMETERS,
            bytes.copyOf().also { ByteBuffer.wrap(it).putInt(7, 1) },
        )
        assertImportCode(
            BackupErrorCode.INVALID_PASSWORD,
            bytes.copyOf().also { it[11] = (it[11] + 1).toByte() },
        )
    }

    @Test
    fun `tampered authenticated records and end marker are rejected`() = runBlocking {
        val bytes = exportToBytes(listOf(testAccount()))
        val records = recordOffsets(bytes)
        val accountRecord = records.single {
            recordType(bytes, it) == RecordType.ACCOUNT.code
        }
        val tamperedAccount = bytes.copyOf().also {
            it[accountRecord.last] = (it[accountRecord.last] + 1).toByte()
        }
        assertImportCode(BackupErrorCode.CORRUPTED_DATA, tamperedAccount)

        val passwordRecord = records.first()
        val tamperedPassword = bytes.copyOf().also {
            it[passwordRecord.last] = (it[passwordRecord.last] + 1).toByte()
        }
        assertImportCode(BackupErrorCode.INVALID_PASSWORD, tamperedPassword)

        val endRecord = records.last()
        val tamperedEnd = bytes.copyOf().also {
            it[endRecord.last] = (it[endRecord.last] + 1).toByte()
        }
        assertImportCode(BackupErrorCode.CORRUPTED_DATA, tamperedEnd)
    }

    @Test
    fun `invalid record lengths fail before reading a body`() = runBlocking {
        val bytes = exportToBytes(emptyList())

        assertImportCode(
            BackupErrorCode.INVALID_RECORD_LENGTH,
            bytes.copyOf().also { ByteBuffer.wrap(it).putInt(BackupFormat.HEADER_LENGTH, 4) },
        )
        assertImportCode(
            BackupErrorCode.RECORD_TOO_LARGE,
            bytes.copyOf().also {
                ByteBuffer.wrap(it).putInt(
                    BackupFormat.HEADER_LENGTH,
                    BackupFormat.MAX_RECORD_LENGTH + 1,
                )
            },
        )
    }

    @Test
    fun `missing end and trailing bytes are rejected distinctly`() = runBlocking {
        val bytes = exportToBytes(listOf(testAccount()))
        val endRecord = recordOffsets(bytes).last()

        assertImportCode(
            BackupErrorCode.MISSING_END,
            bytes.copyOf(endRecord.first),
        )
        assertImportCode(
            BackupErrorCode.CORRUPTED_DATA,
            bytes + byteArrayOf(0),
        )
    }

    @Test
    fun `an authenticated unknown record type is rejected after password verification`() =
        runBlocking {
            val bytes = fileWithUnknownRecord()

            assertImportCode(BackupErrorCode.UNSUPPORTED_RECORD_TYPE, bytes)
        }

    @Test
    fun `duplicate account fingerprints are rejected`() = runBlocking {
        val secret = "same secret bytes".encodeToByteArray()
        val bytes = exportToBytes(
            listOf(
                testAccount(name = "first", secret = secret),
                testAccount(name = "second", secret = secret),
            )
        )
        var callbackCount = 0

        val error = runCatching {
            importFromBytes(bytes) {
                callbackCount++
            }
        }.exceptionOrNull()

        assertBackupCode(BackupErrorCode.DUPLICATE_ACCOUNT, error)
        assertEquals(1, callbackCount)
    }

    @Test
    fun `each export gets a fresh salt and every record gets a distinct IV`() = runBlocking {
        val random = SequentialBackupRandom()
        val exporter = testExporter(random = random)
        val first = exportToBytes(
            accounts = listOf(testAccount(name = "one"), testAccount(name = "two")),
            exporter = exporter,
        )
        val second = exportToBytes(
            accounts = emptyList(),
            exporter = exporter,
        )

        assertFalse(first.copyOfRange(11, 27).contentEquals(second.copyOfRange(11, 27)))
        val ivs = recordOffsets(first)
            .map { recordIv(first, it) }
            .map { it.toList() }
        assertEquals(ivs.size, ivs.toSet().size)
        assertTrue(ivs.all { it.size == BackupFormat.IV_LENGTH })
    }

    @Test
    fun `exporter retries a repeated random IV within the same file`() = runBlocking {
        val random = RepeatingIvRandom()
        val bytes = exportToBytes(
            accounts = emptyList(),
            exporter = testExporter(random = random),
        )

        val ivs = recordOffsets(bytes).map { recordIv(bytes, it).toList() }
        assertEquals(2, ivs.size)
        assertEquals(2, ivs.toSet().size)
        assertTrue(random.ivCalls >= 3)
    }

    @Test
    fun `exporter emits one account at a time from a lazy flow`() = runBlocking {
        var emitted = 0
        val account = testAccount()
        val output = ByteArrayOutputStream()
        val exporter = testExporter()
        val flow = kotlinx.coroutines.flow.flow {
            emitted++
            emit(account)
        }

        exporter.export(
            accounts = flow,
            password = TEST_PASSWORD_TEXT.toCharArray(),
            output = output,
            iterations = TEST_ITERATIONS,
        )

        assertEquals(1, emitted)
        assertEquals(3, recordOffsets(output.toByteArray()).size)
    }

    private suspend fun assertImportCode(
        expected: BackupErrorCode,
        bytes: ByteArray,
    ) {
        val error = runCatching { importFromBytes(bytes) }.exceptionOrNull()
        assertBackupCode(expected, error)
    }

    private fun assertBackupCode(expected: BackupErrorCode, error: Throwable?) {
        assertTrue("Expected BackupException but got $error", error is BackupException)
        assertEquals(expected, (error as BackupException).code)
    }

    private fun fileWithUnknownRecord(): ByteArray {
        val salt = ByteArray(BackupFormat.SALT_LENGTH) { (it + 10).toByte() }
        val headerBytes = BackupHeaderCodec.encode(
            BackupHeader(iterations = TEST_ITERATIONS, salt = salt)
        )
        val output = ByteArrayOutputStream()
        val writer = BackupFileWriter(output)
        writer.writeHeader(headerBytes)

        fun key(): ByteArray = KeyDerivation().deriveKey(
            TEST_PASSWORD_TEXT.toCharArray(),
            salt,
            TEST_ITERATIONS,
        )

        fun writeWithFreshKey(typeCode: Int, plaintext: ByteArray) {
            val recordKey = key()
            val iv = ByteArray(BackupFormat.IV_LENGTH) { (it + typeCode + 1).toByte() }
            val aad = buildRecordAad(
                headerBytes,
                encryptedRecordLength(plaintext.size),
                typeCode.toByte(),
            )
            val ciphertext = AesGcmCipher().encrypt(recordKey, iv, aad, plaintext)
            writer.writeRecord(typeCode.toByte(), iv, ciphertext)
            plaintext.fill(0)
            recordKey.fill(0)
        }

        writeWithFreshKey(
            RecordType.PASSWORD_CHECK.code,
            BackupFormat.PASSWORD_VERIFICATION_TEXT.encodeToByteArray(),
        )
        writeWithFreshKey(0x66, byteArrayOf(1, 2, 3))
        writeWithFreshKey(RecordType.END.code, ByteArray(0))
        writer.flush()
        return output.toByteArray()
    }

    private fun ByteArray.containsSubsequence(needle: ByteArray): Boolean {
        if (needle.isEmpty()) return true
        for (start in 0..size - needle.size) {
            if (copyOfRange(start, start + needle.size).contentEquals(needle)) {
                return true
            }
        }
        return false
    }

    private class RepeatingIvRandom : BackupRandom {
        var ivCalls = 0
            private set

        override fun nextBytes(size: Int): ByteArray {
            if (size != BackupFormat.IV_LENGTH) {
                return ByteArray(size) { 0x31 }
            }
            val call = ivCalls++
            return ByteArray(size) {
                if (call < 2) 0x44 else (call + 1).toByte()
            }
        }
    }
}
