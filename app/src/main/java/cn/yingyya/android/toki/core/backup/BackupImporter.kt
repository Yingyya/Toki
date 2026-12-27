package cn.yingyya.android.toki.core.backup

import cn.yingyya.android.toki.core.crypto.AesGcmCipher
import java.io.InputStream
import java.security.GeneralSecurityException
import java.security.MessageDigest
import javax.crypto.AEADBadTagException
import javax.inject.Inject

/**
 * 认证并解码 `.toki` 流，不会将账户记录收集到列表中。
 *
 * 可以通过 `onPasswordVerified` 得知可以清理事务暂存数据的时机，
 * 并通过 `onAccount` 插入或暂存每条已校验账户。Android 仓库会让两个回调
 * 运行在同一个 Room 事务中，因此之后任意步骤失败都会回滚全部写入。
 */
class BackupImporter @Inject constructor(
    private val decoder: BackupBinaryDecoder,
    private val keyDerivation: KeyDerivation,
    private val cipher: AesGcmCipher,
) {
    /**
     * 在认证完整记录序列的过程中导入数据流。
     *
     * @param input 归调用方所有的源输入流。
     * @param password 用户密码。此方法会消费并清零该数组。
     * @param onAccount 每条已认证并解码的账户都会调用一次；回调返回后，
     * [BackupAccount.plainSecret] 会被清零。
     * @param onPasswordVerified 在 PASSWORD_CHECK 验证成功之后、任何账户回调
     * 之前调用一次。
     * @return 收到合法 END 记录并到达 EOF 后返回账户数量。
     */
    suspend fun import(
        input: InputStream,
        password: CharArray,
        onAccount: suspend (BackupAccount) -> Unit,
        onPasswordVerified: suspend () -> Unit = {},
    ): BackupImportResult {
        var key: ByteArray? = null
        try {
            val reader = BackupFileReader(input)
            val headerSection = reader.readHeader()
            val derivedKey = keyDerivation.deriveKey(
                password = password,
                salt = headerSection.header.salt,
                iterations = headerSection.header.iterations,
            )
            key = derivedKey

            val passwordRecord = reader.readRecord()
                ?: throw BackupException(
                    BackupErrorCode.CORRUPTED_DATA,
                    "Backup does not start with a password check record",
                )
            if (passwordRecord.typeCode.toInt() and 0xFF != RecordType.PASSWORD_CHECK.code) {
                throw BackupException(
                    BackupErrorCode.CORRUPTED_DATA,
                    "Backup does not start with a password check record",
                )
            }

            val expectedVerification =
                BackupFormat.PASSWORD_VERIFICATION_TEXT.encodeToByteArray()
            val verificationPlaintext = decryptRecord(
                headerBytes = headerSection.rawBytes,
                record = passwordRecord,
                key = derivedKey,
                authenticationFailureCode = BackupErrorCode.INVALID_PASSWORD,
            )
            val passwordIsValid = try {
                MessageDigest.isEqual(verificationPlaintext, expectedVerification)
            } finally {
                verificationPlaintext.fill(0)
                expectedVerification.fill(0)
            }
            if (!passwordIsValid) {
                throw BackupException(
                    BackupErrorCode.CORRUPTED_DATA,
                    "Backup password verification value is invalid",
                )
            }

            onPasswordVerified()

            val fingerprints = HashSet<String>()
            var accountCount = 0
            var foundEnd = false

            while (!foundEnd) {
                val record = reader.readRecord()
                    ?: throw BackupException(
                        BackupErrorCode.MISSING_END,
                        "Backup ended without an END record",
                    )
                val plaintext = decryptRecord(
                    headerBytes = headerSection.rawBytes,
                    record = record,
                    key = derivedKey,
                    authenticationFailureCode = BackupErrorCode.CORRUPTED_DATA,
                )

                try {
                    when (RecordType.fromCode(record.typeCode.toInt() and 0xFF)) {
                        RecordType.ACCOUNT -> {
                            accountCount++
                            if (accountCount > BackupFormat.MAX_ACCOUNT_COUNT) {
                                throw BackupException(
                                    BackupErrorCode.FILE_TOO_LARGE,
                                    "Backup contains too many account records",
                                )
                            }
                            val account = decoder.decodeAccount(plaintext)
                            if (!fingerprints.add(account.fingerprint)) {
                                account.plainSecret.fill(0)
                                throw BackupException(
                                    BackupErrorCode.DUPLICATE_ACCOUNT,
                                    "Backup contains duplicate account secrets",
                                )
                            }
                            try {
                                onAccount(account)
                            } finally {
                                account.plainSecret.fill(0)
                            }
                        }

                        RecordType.END -> {
                            if (plaintext.isNotEmpty()) {
                                throw BackupException(
                                    BackupErrorCode.CORRUPTED_DATA,
                                    "END record payload must be empty",
                                )
                            }
                            reader.requireEndOfFile()
                            foundEnd = true
                        }

                        RecordType.PASSWORD_CHECK -> throw BackupException(
                            BackupErrorCode.CORRUPTED_DATA,
                            "Backup contains duplicate PASSWORD_CHECK records",
                        )

                        null -> throw BackupException(
                            BackupErrorCode.UNSUPPORTED_RECORD_TYPE,
                            "Backup contains an unknown record type",
                        )
                    }
                } finally {
                    plaintext.fill(0)
                }
            }

            return BackupImportResult(accountCount = accountCount)
        } finally {
            key?.fill(0)
            password.fill('\u0000')
        }
    }

    private fun decryptRecord(
        headerBytes: ByteArray,
        record: BackupRawRecord,
        key: ByteArray,
        authenticationFailureCode: BackupErrorCode,
    ): ByteArray {
        val aad = buildRecordAad(
            headerBytes = headerBytes,
            recordLength = record.length,
            typeCode = record.typeCode,
        )
        try {
            return cipher.decrypt(
                key = key,
                iv = record.iv,
                aad = aad,
                ciphertext = record.ciphertext,
            )
        } catch (error: AEADBadTagException) {
            throw BackupException(
                authenticationFailureCode,
                "Backup record authentication failed",
                error,
            )
        } catch (error: GeneralSecurityException) {
            throw BackupException(
                BackupErrorCode.CORRUPTED_DATA,
                "Unable to decrypt a backup record",
                error,
            )
        } finally {
            aad.fill(0)
        }
    }
}
