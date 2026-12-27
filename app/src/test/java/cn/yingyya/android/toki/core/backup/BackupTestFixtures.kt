/**
 * 提供备份测试共用的账号样本、导入导出辅助函数和随机数替身。
 */
package cn.yingyya.android.toki.core.backup

import cn.yingyya.android.toki.core.crypto.AesGcmCipher
import cn.yingyya.android.toki.core.crypto.EncryptedSecret
import cn.yingyya.android.toki.core.otp.HmacAlgorithm
import cn.yingyya.android.toki.data.accounts.Account
import cn.yingyya.android.toki.data.accounts.AccountId
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.time.Instant

internal const val TEST_ITERATIONS = BackupFormat.MIN_KDF_ITERATIONS
internal const val TEST_PASSWORD_TEXT = "correct horse battery staple"

internal fun testAccount(
    name: String = "alice@example.com",
    issuer: String = "Example",
    secret: ByteArray = "12345678901234567890".encodeToByteArray(),
    algorithm: HmacAlgorithm = HmacAlgorithm.SHA1,
    digits: Int = 6,
    period: Int = 30,
    createdAt: Long = 1_000L,
    updatedAt: Long = 2_000L,
    sortOrder: Int = 0,
): Account =
    Account(
        id = AccountId("local-$name"),
        issuer = issuer,
        accountName = name,
        fingerprint = "source-fingerprint-is-not-backed-up",
        secretCipher = secret,
        secretIv = ByteArray(BackupFormat.IV_LENGTH),
        algorithm = algorithm,
        digits = digits,
        period = period,
        createdAt = Instant.fromEpochMilliseconds(createdAt),
        updatedAt = Instant.fromEpochMilliseconds(updatedAt),
        sortOrder = sortOrder,
    )

internal class FakeBackupSecretCodec : BackupSecretCodec {
    var protectedAccountCount: Int = 0
        private set

    override fun revealSecret(account: Account): ByteArray =
        account.secretCipher.copyOf()

    override fun protectSecret(
        accountId: String,
        plainSecret: ByteArray,
    ): EncryptedSecret {
        protectedAccountCount++
        return EncryptedSecret(
            cipherText = plainSecret.copyOf(),
            iv = ByteArray(BackupFormat.IV_LENGTH) {
                accountId.hashCode().toByte()
            },
        )
    }
}

internal class SequentialBackupRandom : BackupRandom {
    private var nextValue = 1

    override fun nextBytes(size: Int): ByteArray =
        ByteArray(size) {
            nextValue++.toByte()
        }
}

internal fun testExporter(
    codec: BackupSecretCodec = FakeBackupSecretCodec(),
    random: BackupRandom = SequentialBackupRandom(),
): BackupExporter =
    BackupExporter(
        encoder = BackupBinaryEncoder(),
        keyDerivation = KeyDerivation(),
        cipher = AesGcmCipher(),
        random = random,
        secretCodec = codec,
    )

internal fun testImporter(): BackupImporter =
    BackupImporter(
        decoder = BackupBinaryDecoder(),
        keyDerivation = KeyDerivation(),
        cipher = AesGcmCipher(),
    )

internal suspend fun exportToBytes(
    accounts: List<Account>,
    password: CharArray = TEST_PASSWORD_TEXT.toCharArray(),
    exporter: BackupExporter = testExporter(),
): ByteArray {
    val output = ByteArrayOutputStream()
    exporter.export(
        accounts = kotlinx.coroutines.flow.flow {
            accounts.forEach { emit(it) }
        },
        password = password,
        output = output,
        iterations = TEST_ITERATIONS,
    )
    return output.toByteArray()
}

internal suspend fun importFromBytes(
    bytes: ByteArray,
    password: CharArray = TEST_PASSWORD_TEXT.toCharArray(),
    importer: BackupImporter = testImporter(),
    onAccount: suspend (BackupAccount) -> Unit = {},
): BackupImportResult =
    importer.import(
        input = ByteArrayInputStream(bytes),
        password = password,
        onAccount = onAccount,
    )

internal fun recordOffsets(bytes: ByteArray): List<IntRange> {
    val records = mutableListOf<IntRange>()
    var cursor = BackupFormat.HEADER_LENGTH
    while (cursor < bytes.size) {
        val length = bytes.copyOfRange(cursor, cursor + 4)
            .fold(0) { value, byte -> (value shl 8) or (byte.toInt() and 0xFF) }
        val endExclusive = cursor + 4 + length
        records += cursor..<endExclusive
        cursor = endExclusive
    }
    return records
}

internal fun recordType(bytes: ByteArray, record: IntRange): Int =
    bytes[record.first + 4].toInt() and 0xFF

internal fun recordIv(bytes: ByteArray, record: IntRange): ByteArray =
    bytes.copyOfRange(record.first + 5, record.first + 5 + BackupFormat.IV_LENGTH)
