package cn.yingyya.android.toki.core.backup

import cn.yingyya.android.toki.core.crypto.AesGcmCipher
import cn.yingyya.android.toki.data.accounts.Account
import kotlinx.coroutines.flow.Flow
import java.io.OutputStream
import javax.inject.Inject

/**
 * 将 [Flow] 中的账户逐条流式写入独立加密的 `.toki` 文件。
 *
 * 账户不会被收集到列表中。每次导出都会派生新密钥、生成新 Salt，
 * 并为每条记录生成独立的随机 IV，以提供加密和认证。
 */
class BackupExporter @Inject constructor(
    private val encoder: BackupBinaryEncoder,
    private val keyDerivation: KeyDerivation,
    private val cipher: AesGcmCipher,
    private val random: BackupRandom,
    private val secretCodec: BackupSecretCodec,
) {
    /**
     * 每消费一次 [Flow] 发射的账户，就导出一条账户记录。
     *
     * 密码以及所有派生密钥或明文密钥材料都会在 `finally` 块中清零。
     * 输出流只会被刷新，不会被关闭。
     *
     * @param accounts 内存占用有界的账户数据源。
     * @param password 用户密码。此方法会消费并清零该数组。
     * @param output 归调用方所有的目标输出流。
     * @param iterations 写入文件头的 PBKDF2 迭代次数。生产调用应保留默认值。
     */
    suspend fun export(
        accounts: Flow<Account>,
        password: CharArray,
        output: OutputStream,
        iterations: Int = BackupFormat.DEFAULT_KDF_ITERATIONS,
    ) {
        var key: ByteArray? = null
        try {
            val salt = random.nextBytes(BackupFormat.SALT_LENGTH)
            val header = BackupHeader(iterations = iterations, salt = salt)
            val headerBytes = BackupHeaderCodec.encode(header)
            val derivedKey = keyDerivation.deriveKey(password, salt, iterations)
            key = derivedKey

            val writer = BackupFileWriter(output)
            writer.writeHeader(headerBytes)
            val usedIvs = HashSet<String>()
            writeEncryptedRecord(
                writer = writer,
                headerBytes = headerBytes,
                type = RecordType.PASSWORD_CHECK,
                key = derivedKey,
                plaintext = BackupFormat.PASSWORD_VERIFICATION_TEXT.encodeToByteArray(),
                usedIvs = usedIvs,
            )

            var accountCount = 0
            accounts.collect { account ->
                accountCount++
                if (accountCount > BackupFormat.MAX_ACCOUNT_COUNT) {
                    throw BackupException(
                        BackupErrorCode.FILE_TOO_LARGE,
                        "Backup contains too many account records",
                    )
                }
                val plainSecret = revealSecret(account)
                val payload = try {
                    encoder.encodeAccount(account, plainSecret)
                } finally {
                    plainSecret.fill(0)
                }
                writeEncryptedRecord(
                    writer = writer,
                    headerBytes = headerBytes,
                    type = RecordType.ACCOUNT,
                    key = derivedKey,
                    plaintext = payload,
                    usedIvs = usedIvs,
                )
            }

            writeEncryptedRecord(
                writer = writer,
                headerBytes = headerBytes,
                type = RecordType.END,
                key = derivedKey,
                plaintext = ByteArray(0),
                usedIvs = usedIvs,
            )
            writer.flush()
        } finally {
            key?.fill(0)
            password.fill('\u0000')
        }
    }

    private fun revealSecret(account: Account): ByteArray =
        try {
            secretCodec.revealSecret(account)
        } catch (error: Exception) {
            throw BackupException(
                BackupErrorCode.SECRET_UNREADABLE,
                "Unable to decrypt an account for export",
                error,
            )
        }

    private fun writeEncryptedRecord(
        writer: BackupFileWriter,
        headerBytes: ByteArray,
        type: RecordType,
        key: ByteArray,
        plaintext: ByteArray,
        usedIvs: MutableSet<String>,
    ) {
        var aad: ByteArray? = null
        var ciphertext: ByteArray? = null
        try {
            val recordAad = buildRecordAad(
                headerBytes = headerBytes,
                recordLength = encryptedRecordLength(plaintext.size),
                typeCode = type.code.toByte(),
            )
            aad = recordAad
            val iv = generateUniqueIv(usedIvs)
            ciphertext = cipher.encrypt(
                key = key,
                iv = iv,
                aad = recordAad,
                plaintext = plaintext,
            )
            writer.writeRecord(type.code.toByte(), iv, ciphertext)
        } finally {
            plaintext.fill(0)
            aad?.fill(0)
            ciphertext?.fill(0)
        }
    }

    /**
     * 随机 IV 发生碰撞的概率极低，但仍会重试，以确保同一次导出
     * 不会在相同派生密钥下重复使用 IV。
     */
    private fun generateUniqueIv(usedIvs: MutableSet<String>): ByteArray {
        repeat(MAX_IV_GENERATION_ATTEMPTS) {
            val iv = random.nextBytes(BackupFormat.IV_LENGTH)
            if (iv.size != BackupFormat.IV_LENGTH) {
                throw IllegalStateException("Random source returned an invalid IV length")
            }
            if (usedIvs.add(iv.toString(Charsets.ISO_8859_1))) {
                return iv
            }
        }
        throw IllegalStateException("Unable to generate a non-repeating backup IV")
    }

    private companion object {
        const val MAX_IV_GENERATION_ATTEMPTS = 128
    }
}
