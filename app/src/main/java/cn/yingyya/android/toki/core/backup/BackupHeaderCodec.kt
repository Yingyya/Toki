package cn.yingyya.android.toki.core.backup

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * 编码并校验固定为 28 字节的备份文件头。
 */
object BackupHeaderCodec {
    /**
     * 使用大端序编码版本 1 文件头。
     *
     * @throws BackupException 文件头任一字段不符合版本 1 格式时抛出。
     */
    fun encode(header: BackupHeader): ByteArray {
        if (header.version != 1.toShort()) {
            throw BackupException(
                BackupErrorCode.UNSUPPORTED_VERSION,
                "Unsupported backup version: ${header.version}",
            )
        }
        if (header.kdfAlgorithm != BackupFormat.KDF_PBKDF2_HMAC_SHA256 ||
            header.cipherAlgorithm != BackupFormat.CIPHER_AES_256_GCM
        ) {
            throw BackupException(
                BackupErrorCode.UNSUPPORTED_ALGORITHM,
                "Unsupported backup algorithm identifier",
            )
        }
        if (header.iterations !in BackupFormat.MIN_KDF_ITERATIONS..BackupFormat.MAX_KDF_ITERATIONS) {
            throw BackupException(
                BackupErrorCode.INVALID_KDF_PARAMETERS,
                "PBKDF2 iteration count is outside the supported range",
            )
        }
        if (header.salt.size != BackupFormat.SALT_LENGTH) {
            throw BackupException(
                BackupErrorCode.INVALID_KDF_PARAMETERS,
                "Backup salt must be ${BackupFormat.SALT_LENGTH} bytes",
            )
        }

        return ByteBuffer.allocate(BackupFormat.HEADER_LENGTH)
            .order(ByteOrder.BIG_ENDIAN)
            .put(BackupFormat.MAGIC)
            .putShort(header.version)
            .put(header.kdfAlgorithm)
            .putInt(header.iterations)
            .put(header.salt)
            .put(header.cipherAlgorithm)
            .array()
    }

    /**
     * 解码并校验完整的 28 字节文件头。
     *
     * @throws BackupException 使用稳定错误码描述无效字段。
     */
    fun decode(bytes: ByteArray): BackupHeader {
        if (bytes.size != BackupFormat.HEADER_LENGTH) {
            throw BackupException(
                BackupErrorCode.INVALID_FORMAT,
                "Backup header must be ${BackupFormat.HEADER_LENGTH} bytes",
            )
        }

        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
        val magic = ByteArray(BackupFormat.MAGIC.size)
        buffer.get(magic)
        if (!magic.contentEquals(BackupFormat.MAGIC)) {
            throw BackupException(
                BackupErrorCode.INVALID_FORMAT,
                "Backup magic number is invalid",
            )
        }

        val version = buffer.short
        if (version != 1.toShort()) {
            throw BackupException(
                BackupErrorCode.UNSUPPORTED_VERSION,
                "Unsupported backup version: $version",
            )
        }

        val kdfAlgorithm = buffer.get()
        if (kdfAlgorithm != BackupFormat.KDF_PBKDF2_HMAC_SHA256) {
            throw BackupException(
                BackupErrorCode.UNSUPPORTED_ALGORITHM,
                "Unsupported backup KDF identifier",
            )
        }

        val iterations = buffer.int
        if (iterations !in BackupFormat.MIN_KDF_ITERATIONS..BackupFormat.MAX_KDF_ITERATIONS) {
            throw BackupException(
                BackupErrorCode.INVALID_KDF_PARAMETERS,
                "PBKDF2 iteration count is outside the supported range",
            )
        }

        val salt = ByteArray(BackupFormat.SALT_LENGTH)
        buffer.get(salt)

        val cipherAlgorithm = buffer.get()
        if (cipherAlgorithm != BackupFormat.CIPHER_AES_256_GCM) {
            throw BackupException(
                BackupErrorCode.UNSUPPORTED_ALGORITHM,
                "Unsupported backup cipher identifier",
            )
        }

        return BackupHeader(
            version = version,
            kdfAlgorithm = kdfAlgorithm,
            iterations = iterations,
            salt = salt,
            cipherAlgorithm = cipherAlgorithm,
        )
    }
}
