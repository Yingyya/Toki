/**
 * 验证备份账号二进制负载的往返编码、版本兼容与非法数据拒绝行为。
 */
package cn.yingyya.android.toki.core.backup

import cn.yingyya.android.toki.core.otp.HmacAlgorithm
import java.nio.ByteBuffer
import java.security.MessageDigest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class BackupBinaryCodecTest {
    private val encoder = BackupBinaryEncoder()
    private val decoder = BackupBinaryDecoder()

    @Test
    fun `account payload round trips every portable field and algorithm`() {
        val secret = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8)
        HmacAlgorithm.entries.forEachIndexed { index, algorithm ->
            val account = testAccount(
                issuer = "发行者-$index",
                name = "alice+$index@example.com",
                secret = secret,
                algorithm = algorithm,
                digits = 8,
                period = 60,
                createdAt = 1_234_567_890_123L,
                updatedAt = 1_234_567_899_999L,
                sortOrder = index,
            )

            val restored = decoder.decodeAccount(encoder.encodeAccount(account, secret))

            assertEquals(account.issuer, restored.issuer)
            assertEquals(account.accountName, restored.accountName)
            assertEquals(algorithm, restored.algorithm)
            assertEquals(8, restored.digits)
            assertEquals(60, restored.period)
            assertEquals(account.createdAt, restored.createdAt)
            assertEquals(account.updatedAt, restored.updatedAt)
            assertEquals(index, restored.sortOrder)
            assertArrayEquals(secret, restored.plainSecret)
            assertEquals(sha256(secret), restored.fingerprint)
        }
    }

    @Test
    fun `account decoder accepts a declared extension block or rejects trailing bytes`() {
        val secret = byteArrayOf(9, 8, 7, 6)
        val encoded = encoder.encodeAccount(testAccount(secret = secret), secret)
        val withExtension = ByteBuffer.allocate(encoded.size + 1)
            .put(encoded, 0, encoded.size - 4)
            .putInt(1)
            .put(0x42)
            .array()

        val restored = decoder.decodeAccount(withExtension)
        assertArrayEquals(secret, restored.plainSecret)

        val trailing = encoded.copyOf(encoded.size + 1)
        assertInvalidAccount { decoder.decodeAccount(trailing) }
    }

    @Test
    fun `account decoder rejects invalid versions lengths algorithms and ranges`() {
        val secret = byteArrayOf(1, 2, 3)
        val valid = encoder.encodeAccount(testAccount(secret = secret), secret)

        assertCode(BackupErrorCode.UNSUPPORTED_VERSION) {
            decoder.decodeAccount(valid.copyOf().also { it[0] = 2 })
        }
        assertInvalidAccount { decoder.decodeAccount(valid.copyOf(3)) }
        assertInvalidAccount {
            decoder.decodeAccount(
                valid.copyOf().also {
                    ByteBuffer.wrap(it).putInt(1, -1)
                }
            )
        }

        val algorithmOffset = algorithmOffset(valid)
        assertInvalidAccount {
            decoder.decodeAccount(valid.copyOf().also { it[algorithmOffset] = 99 })
        }
        assertInvalidAccount {
            decoder.decodeAccount(valid.copyOf().also { it[algorithmOffset + 1] = 5 })
        }
        assertInvalidAccount {
            decoder.decodeAccount(
                valid.copyOf().also {
                    ByteBuffer.wrap(it).putInt(algorithmOffset + 2, 0)
                }
            )
        }
    }

    @Test
    fun `account decoder rejects invalid utf8 and clears secret on later failure`() {
        val invalidUtf8 = byteArrayOf(
            BackupFormat.PAYLOAD_VERSION,
            0, 0, 0, 2, 0xC3.toByte(), 0x28,
        )
        assertInvalidAccount { decoder.decodeAccount(invalidUtf8) }

        val secret = byteArrayOf(1, 2, 3)
        val valid = encoder.encodeAccount(testAccount(secret = secret), secret).toMutableList()
        valid.add(0)
        assertInvalidAccount { decoder.decodeAccount(valid.toByteArray()) }
    }

    private fun algorithmOffset(encoded: ByteArray): Int {
        var cursor = 1
        repeat(2) {
            val length = ByteBuffer.wrap(encoded, cursor, 4).int
            cursor += 4 + length
        }
        val secretLength = ByteBuffer.wrap(encoded, cursor, 4).int
        return cursor + 4 + secretLength
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    private fun assertInvalidAccount(block: () -> Unit) {
        assertCode(BackupErrorCode.INVALID_ACCOUNT_DATA, block)
    }

    private fun assertCode(expected: BackupErrorCode, block: () -> Unit) {
        try {
            block()
            fail("Expected $expected")
        } catch (error: BackupException) {
            assertEquals(expected, error.code)
        }
    }
}
