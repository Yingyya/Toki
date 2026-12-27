package cn.yingyya.android.toki.core.backup

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * 已校验的文件头及其作为记录 AAD 保护的精确字节。
 */
@Suppress("ArrayInDataClass")
internal data class BackupHeaderSection(
    val header: BackupHeader,
    val rawBytes: ByteArray,
)

/**
 * 每次读取一条 `.toki` 记录，并检查流的大小边界。
 *
 * 此类不会关闭输入流，流的所有权仍属于调用方。
 */
internal class BackupFileReader(
    private val input: InputStream,
    private val maxFileLength: Int = BackupFormat.MAX_FILE_LENGTH,
) {
    private var consumedBytes = 0

    /**
     * 读取精确的 28 字节文件头并校验所有全局字段
     */
    fun readHeader(): BackupHeaderSection {
        val rawBytes = readExact(BackupFormat.HEADER_LENGTH)
            ?: throw BackupException(
                BackupErrorCode.INVALID_FORMAT,
                "Backup header is truncated",
            )
        return BackupHeaderSection(
            header = BackupHeaderCodec.decode(rawBytes),
            rawBytes = rawBytes,
        )
    }

    /**
     * 读取一条记录；仅当 EOF 恰好出现在记录边界时返回 `null`。
     * 调用方据此判断是否缺少 END。
     */
    fun readRecord(): BackupRawRecord? {
        val firstLengthByte = readByte()
        if (firstLengthByte == -1) return null

        val remainingLengthBytes = readExact(BackupFormat.RECORD_LENGTH_FIELD_SIZE - 1)
            ?: truncatedRecord()
        val lengthBytes = byteArrayOf(firstLengthByte.toByte(), *remainingLengthBytes)
        val recordLength = ByteBuffer.wrap(lengthBytes)
            .order(ByteOrder.BIG_ENDIAN)
            .int

        if (recordLength < BackupFormat.MIN_RECORD_LENGTH) {
            throw BackupException(
                BackupErrorCode.INVALID_RECORD_LENGTH,
                "Backup record length is below the minimum",
            )
        }
        if (recordLength > BackupFormat.MAX_RECORD_LENGTH) {
            throw BackupException(
                BackupErrorCode.RECORD_TOO_LARGE,
                "Backup record exceeds the maximum supported size",
            )
        }
        ensureFileLimit(recordLength.toLong())

        val typeCode = readExact(1)?.single() ?: truncatedRecord()
        val body = readExact(recordLength - 1) ?: truncatedRecord()
        return BackupRawRecord(
            length = recordLength,
            typeCode = typeCode,
            iv = body.copyOfRange(0, BackupFormat.IV_LENGTH),
            ciphertext = body.copyOfRange(BackupFormat.IV_LENGTH, body.size),
        )
    }

    /**
     * 拒绝出现在已认证 END 记录之后的任何字节
     */
    fun requireEndOfFile() {
        if (input.read() != -1) {
            throw BackupException(
                BackupErrorCode.CORRUPTED_DATA,
                "Backup contains data after its END record",
            )
        }
    }

    private fun readByte(): Int {
        ensureFileLimit(1)
        return input.read().also {
            if (it != -1) consumedBytes++
        }
    }

    private fun readExact(size: Int): ByteArray? {
        if (size == 0) return ByteArray(0)
        ensureFileLimit(size.toLong())

        val result = ByteArray(size)
        var offset = 0
        while (offset < size) {
            val count = input.read(result, offset, size - offset)
            if (count == -1) return null
            if (count == 0) continue
            offset += count
        }
        consumedBytes += size
        return result
    }

    private fun ensureFileLimit(additionalBytes: Long) {
        if (consumedBytes.toLong() + additionalBytes > maxFileLength) {
            throw BackupException(
                BackupErrorCode.FILE_TOO_LARGE,
                "Backup file exceeds the maximum supported size",
            )
        }
    }

    private fun truncatedRecord(): Nothing {
        throw BackupException(
            BackupErrorCode.CORRUPTED_DATA,
            "Backup record is truncated",
        )
    }
}
