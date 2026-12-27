package cn.yingyya.android.toki.core.backup

/**
 * `.toki` 文件读取器
 */
object BackupFormat {
    const val FILE_EXTENSION = ".toki"

    /**
     * Toki 备份文件的自定义 MIME 类型，用于导出、文件关联和导入。
     */
    const val MIME_TYPE = "application/vnd.toki.backup"

    /**
     * 通用二进制 MIME 类型，用于兼容无法识别自定义类型的文档提供方和旧备份。
     */
    const val GENERIC_MIME_TYPE = "application/octet-stream"

    const val HEADER_LENGTH = 28
    const val SALT_LENGTH = 16
    const val IV_LENGTH = 12
    const val GCM_TAG_BITS = 128
    const val GCM_TAG_LENGTH = 16

    const val RECORD_LENGTH_FIELD_SIZE = 4
    const val MIN_RECORD_LENGTH = 1 + IV_LENGTH + GCM_TAG_LENGTH
    const val MAX_RECORD_LENGTH = 1 shl 20
    const val MAX_FILE_LENGTH = 64 shl 20
    const val MAX_ACCOUNT_COUNT = 100_000

    const val PAYLOAD_VERSION: Byte = 1

    const val DEFAULT_KDF_ITERATIONS = 310_000
    const val MIN_KDF_ITERATIONS = 10_000
    const val MAX_KDF_ITERATIONS = 2_000_000

    const val KDF_PBKDF2_HMAC_SHA256: Byte = 0x01
    const val CIPHER_AES_256_GCM: Byte = 0x01

    const val MAX_ISSUER_BYTES = 2_048
    const val MAX_ACCOUNT_NAME_BYTES = 2_048
    const val MAX_SECRET_BYTES = 1_024

    const val PASSWORD_VERIFICATION_TEXT = "TOKI_BACKUP_PASSWORD_VERIFICATION_V1"

    val MAGIC: ByteArray
        get() = byteArrayOf(
            'T'.code.toByte(),
            'O'.code.toByte(),
            'K'.code.toByte(),
            'I'.code.toByte(),
        )
}

/**
 * 存储在固定长度 `.toki` 文件头中的全局加密参数。
 *
 * @property version 备份文件格式版本。
 * @property kdfAlgorithm KDF 的数值标识。版本 1 仅支持 PBKDF2-HMAC-SHA256。
 * @property iterations PBKDF2 迭代次数。
 * @property salt 每次导出时生成的随机 Salt。
 * @property cipherAlgorithm 记录加密算法的数值标识。版本 1 仅支持 AES-256-GCM。
 */
@Suppress("ArrayInDataClass")
data class BackupHeader(
    val version: Short = 1,
    val kdfAlgorithm: Byte = BackupFormat.KDF_PBKDF2_HMAC_SHA256,
    val iterations: Int = BackupFormat.DEFAULT_KDF_ITERATIONS,
    val salt: ByteArray,
    val cipherAlgorithm: Byte = BackupFormat.CIPHER_AES_256_GCM,
)

/**
 * 备份格式版本 1 定义的记录类型。
 *
 * 版本 1 导入器会拒绝未知的数值。
 */
enum class RecordType(val code: Int) {
    PASSWORD_CHECK(0x00),
    ACCOUNT(0x01),
    END(0x7F);

    companion object {
        fun fromCode(code: Int): RecordType? = entries.firstOrNull { it.code == code }
    }
}

/**
 * 从记录流中读取的已认证记录。
 *
 * @property length 四字节长度前缀中存储的值，不包含长度字段本身。
 * @property typeCode 原始记录类型字节，也可能包含当前应用版本未知的值。
 * @property iv 每条记录独立的随机初始化向量。
 * @property ciphertext 末尾附带 16 字节认证标签的 AES-GCM 密文。
 */
internal class BackupRawRecord(
    val length: Int,
    val typeCode: Byte,
    val iv: ByteArray,
    val ciphertext: ByteArray,
)
