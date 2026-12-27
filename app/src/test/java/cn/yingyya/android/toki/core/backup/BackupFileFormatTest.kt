/**
 * 验证备份文件头、记录读写与文件大小边界的二进制格式约束。
 */
package cn.yingyya.android.toki.core.backup

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupFileFormatTest {
    @Test
    fun `header round trips all fields in exactly 28 big endian bytes`() {
        val header = BackupHeader(
            iterations = 310_000,
            salt = ByteArray(16) { it.toByte() },
        )

        val encoded = BackupHeaderCodec.encode(header)
        val decoded = BackupHeaderCodec.decode(encoded)

        assertEquals(28, encoded.size)
        assertArrayEquals("TOKI".encodeToByteArray(), encoded.copyOfRange(0, 4))
        assertEquals(1, ByteBuffer.wrap(encoded, 4, 2).short.toInt())
        assertEquals(310_000, ByteBuffer.wrap(encoded, 7, 4).int)
        assertEquals(header.version, decoded.version)
        assertEquals(header.kdfAlgorithm, decoded.kdfAlgorithm)
        assertEquals(header.iterations, decoded.iterations)
        assertEquals(header.cipherAlgorithm, decoded.cipherAlgorithm)
        assertArrayEquals(header.salt, decoded.salt)
        assertTrue(encoded[27] == BackupFormat.CIPHER_AES_256_GCM)
    }

    @Test
    fun `header rejects every invalid identifier and parameter`() {
        val valid = BackupHeader(salt = ByteArray(16))

        assertCode(BackupErrorCode.INVALID_FORMAT) {
            BackupHeaderCodec.decode(ByteArray(3))
        }
        assertCode(BackupErrorCode.INVALID_FORMAT) {
            BackupHeaderCodec.decode(
                BackupHeaderCodec.encode(valid).copyOf().also { it[0] = 0 }
            )
        }
        assertCode(BackupErrorCode.UNSUPPORTED_VERSION) {
            BackupHeaderCodec.decode(BackupHeaderCodec.encode(valid).also {
                ByteBuffer.wrap(it).putShort(4, 2.toShort())
            })
        }
        assertCode(BackupErrorCode.UNSUPPORTED_ALGORITHM) {
            BackupHeaderCodec.decode(
                BackupHeaderCodec.encode(valid).also { it[6] = 2 }
            )
        }
        assertCode(BackupErrorCode.INVALID_KDF_PARAMETERS) {
            BackupHeaderCodec.decode(BackupHeaderCodec.encode(valid).also {
                ByteBuffer.wrap(it).putInt(7, BackupFormat.MIN_KDF_ITERATIONS - 1)
            })
        }
        assertCode(BackupErrorCode.UNSUPPORTED_ALGORITHM) {
            BackupHeaderCodec.decode(
                BackupHeaderCodec.encode(valid).also { it[27] = 2 }
            )
        }
        assertCode(BackupErrorCode.INVALID_KDF_PARAMETERS) {
            BackupHeaderCodec.encode(valid.copy(salt = ByteArray(15)))
        }
        assertCode(BackupErrorCode.INVALID_KDF_PARAMETERS) {
            BackupHeaderCodec.encode(
                valid.copy(iterations = BackupFormat.MAX_KDF_ITERATIONS + 1)
            )
        }
    }

    @Test
    fun `record stream round trips length type iv and ciphertext`() {
        val headerBytes = BackupHeaderCodec.encode(BackupHeader(salt = ByteArray(16)))
        val iv = ByteArray(BackupFormat.IV_LENGTH) { (it + 1).toByte() }
        val ciphertext = ByteArray(BackupFormat.GCM_TAG_LENGTH + 3) { (it + 20).toByte() }
        val output = ByteArrayOutputStream()
        val writer = BackupFileWriter(output)
        writer.writeHeader(headerBytes)
        writer.writeRecord(RecordType.ACCOUNT.code.toByte(), iv, ciphertext)
        writer.flush()

        val reader = BackupFileReader(ByteArrayInputStream(output.toByteArray()))
        val section = reader.readHeader()
        val record = reader.readRecord()
        val eof = reader.readRecord()

        assertArrayEquals(headerBytes, section.rawBytes)
        assertEquals(1 + BackupFormat.IV_LENGTH + ciphertext.size, record?.length)
        assertEquals(RecordType.ACCOUNT.code, record?.typeCode?.toInt()?.and(0xFF))
        assertArrayEquals(iv, record?.iv)
        assertArrayEquals(ciphertext, record?.ciphertext)
        assertNull(eof)
        reader.requireEndOfFile()
    }

    @Test
    fun `record reader rejects truncated and invalid lengths before allocation`() {
        val header = BackupHeaderCodec.encode(BackupHeader(salt = ByteArray(16)))

        assertCode(BackupErrorCode.INVALID_RECORD_LENGTH) {
            readFirstRecord(header + intBytes(2))
        }
        assertCode(BackupErrorCode.RECORD_TOO_LARGE) {
            readFirstRecord(header + intBytes(BackupFormat.MAX_RECORD_LENGTH + 1))
        }
        assertCode(BackupErrorCode.CORRUPTED_DATA) {
            readFirstRecord(
                header + intBytes(BackupFormat.MIN_RECORD_LENGTH) + byteArrayOf(1)
            )
        }
        assertCode(BackupErrorCode.CORRUPTED_DATA) {
            readFirstRecord(header + byteArrayOf(0, 0))
        }
    }

    @Test
    fun `reader rejects bytes after an end marker and too large files`() {
        val header = BackupHeaderCodec.encode(BackupHeader(salt = ByteArray(16)))
        val reader = BackupFileReader(ByteArrayInputStream(header + byteArrayOf(1)))
        reader.readHeader()

        assertCode(BackupErrorCode.CORRUPTED_DATA) {
            reader.requireEndOfFile()
        }

        val tooSmallLimit = BackupFileReader(
            input = ByteArrayInputStream(header),
            maxFileLength = 20,
        )
        assertCode(BackupErrorCode.FILE_TOO_LARGE) {
            tooSmallLimit.readHeader()
        }
    }

    @Test
    fun `writer enforces record and total file limits before writing oversized data`() {
        val headerBytes = BackupHeaderCodec.encode(BackupHeader(salt = ByteArray(16)))
        val recordWriter = BackupFileWriter(ByteArrayOutputStream())
        recordWriter.writeHeader(headerBytes)

        assertCode(BackupErrorCode.RECORD_TOO_LARGE) {
            recordWriter.writeRecord(
                RecordType.ACCOUNT.code.toByte(),
                ByteArray(BackupFormat.IV_LENGTH),
                ByteArray(BackupFormat.MAX_RECORD_LENGTH),
            )
        }

        val smallFileWriter = BackupFileWriter(
            output = ByteArrayOutputStream(),
            maxFileLength = 40,
        )
        smallFileWriter.writeHeader(headerBytes)
        assertCode(BackupErrorCode.FILE_TOO_LARGE) {
            smallFileWriter.writeRecord(
                RecordType.END.code.toByte(),
                ByteArray(BackupFormat.IV_LENGTH),
                ByteArray(BackupFormat.GCM_TAG_LENGTH),
            )
        }
    }

    private fun readFirstRecord(bytes: ByteArray): BackupRawRecord? {
        val reader = BackupFileReader(ByteArrayInputStream(bytes))
        reader.readHeader()
        return reader.readRecord()
    }

    private fun intBytes(value: Int): ByteArray =
        ByteBuffer.allocate(4).putInt(value).array()

    private fun assertCode(expected: BackupErrorCode, block: () -> Unit) {
        val error = assertThrows(BackupException::class.java) { block() }
        assertEquals(expected, error.code)
    }
}
