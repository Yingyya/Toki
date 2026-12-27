package cn.yingyya.android.toki.core.backup

import java.nio.ByteBuffer

/**
 * 按照导出和导入共同使用的精确字节布局构建认证元数据。
 */
internal fun buildRecordAad(
    headerBytes: ByteArray,
    recordLength: Int,
    typeCode: Byte,
): ByteArray =
    ByteBuffer.allocate(headerBytes.size + BackupFormat.RECORD_LENGTH_FIELD_SIZE + 1)
        .put(headerBytes)
        .putInt(recordLength)
        .put(typeCode)
        .array()

/**
 * 返回不含四字节长度前缀的加密记录长度。
 */
internal fun encryptedRecordLength(plaintextLength: Int): Int {
    val length = 1L + BackupFormat.IV_LENGTH + plaintextLength + BackupFormat.GCM_TAG_LENGTH
    if (length > BackupFormat.MAX_RECORD_LENGTH) {
        throw BackupException(
            BackupErrorCode.RECORD_TOO_LARGE,
            "Backup record exceeds the maximum supported size",
        )
    }
    return length.toInt()
}
