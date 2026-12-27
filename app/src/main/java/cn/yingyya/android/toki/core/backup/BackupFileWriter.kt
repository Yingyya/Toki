package cn.yingyya.android.toki.core.backup

import java.io.OutputStream
import java.nio.ByteBuffer

/**
 * 将文件头和逐条独立加密的记录写入输出流。
 *
 * 此类不会关闭输出流，流的所有权仍属于调用方。
 */
internal class BackupFileWriter(
    private val output: OutputStream,
    private val maxFileLength: Int = BackupFormat.MAX_FILE_LENGTH,
) {
    private var writtenBytes = 0
    private var headerWritten = false

    /**
     * 将已完成校验的文件头字节写入且仅写入一次
     */
    fun writeHeader(headerBytes: ByteArray) {
        check(!headerWritten) { "Backup header has already been written" }
        require(headerBytes.size == BackupFormat.HEADER_LENGTH) { "Invalid backup header length" }
        ensureFileCapacity(headerBytes.size)
        output.write(headerBytes)
        writtenBytes += headerBytes.size
        headerWritten = true
    }

    /**
     * 写入一条记录的长度前缀、类型、IV 和带认证标签的密文。
     *
     * 按格式要求，长度前缀不包含其自身的四个字节。
     */
    fun writeRecord(typeCode: Byte, iv: ByteArray, ciphertext: ByteArray) {
        check(headerWritten) { "Backup header must be written before records" }
        require(iv.size == BackupFormat.IV_LENGTH) { "Invalid backup record IV length" }
        require(ciphertext.size >= BackupFormat.GCM_TAG_LENGTH) {
            "Backup record ciphertext is missing its authentication tag"
        }

        val recordLength = 1L + iv.size + ciphertext.size
        if (recordLength > BackupFormat.MAX_RECORD_LENGTH) {
            throw BackupException(
                BackupErrorCode.RECORD_TOO_LARGE,
                "Backup record exceeds the maximum supported size",
            )
        }

        val encodedLength = ByteBuffer.allocate(BackupFormat.RECORD_LENGTH_FIELD_SIZE)
            .putInt(recordLength.toInt())
            .array()
        ensureFileCapacity(encodedLength.size + recordLength.toInt())

        output.write(encodedLength)
        output.write(typeCode.toInt())
        output.write(iv)
        output.write(ciphertext)
        writtenBytes += encodedLength.size + recordLength.toInt()
    }

    fun flush() {
        output.flush()
    }

    private fun ensureFileCapacity(additionalBytes: Int) {
        if (writtenBytes.toLong() + additionalBytes > maxFileLength) {
            throw BackupException(
                BackupErrorCode.FILE_TOO_LARGE,
                "Backup file exceeds the maximum supported size",
            )
        }
    }
}
