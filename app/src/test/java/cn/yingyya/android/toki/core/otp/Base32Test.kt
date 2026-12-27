/**
 * 验证 Base32 编解码符合 RFC 测试向量并拒绝非法字符和填充。
 */
package cn.yingyya.android.toki.core.otp

import cn.yingyya.android.toki.core.crypto.Base32
import cn.yingyya.android.toki.core.crypto.Base32.decodeToBase32
import cn.yingyya.android.toki.core.crypto.Base32.encodeToBase32
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class Base32Test {
    @Test
    fun `decode matches RFC 4648 test vectors`() {
        val vectors = listOf(
            "MY======" to "f",
            "MZXQ====" to "fo",
            "MZXW6===" to "foo",
            "MZXW6YQ=" to "foob",
            "MZXW6YTB" to "fooba",
            "MZXW6YTBOI======" to "foobar",
        )

        vectors.forEach { (encoded, decoded) ->
            assertArrayEquals(
                decoded.encodeToByteArray(),
                Base32.decode(encoded),
            )
        }
    }

    @Test
    fun `encode matches unpadded RFC 4648 test vectors`() {
        val vectors = listOf(
            "f" to "MY",
            "fo" to "MZXQ",
            "foo" to "MZXW6",
            "foob" to "MZXW6YQ",
            "fooba" to "MZXW6YTB",
            "foobar" to "MZXW6YTBOI",
        )

        vectors.forEach { (plain, encoded) ->
            assertEquals(encoded, plain.encodeToByteArray().encodeToBase32())
        }
    }

    @Test
    fun `encode and decode round trip for every byte value`() {
        val bytes = ByteArray(256) { it.toByte() }

        val encoded = Base32.encode(bytes)

        assertArrayEquals(bytes, Base32.decode(encoded))
    }

    @Test
    fun `decode accepts lowercase separators and padding`() {
        assertArrayEquals(
            "foobar".encodeToByteArray(),
            "mz xw-6y tb-oi====".decodeToBase32(),
        )
    }

    @Test
    fun `empty byte array encodes to empty string`() {
        assertEquals("", ByteArray(0).encodeToBase32())
    }

    @Test
    fun `decode rejects invalid input`() {
        listOf(
            "",
            "========",
            "A",
            "MR",
            "MZXW6!",
            "MZXW6YTB0",
        ).forEach { encoded ->
            assertThrows(IllegalArgumentException::class.java) {
                Base32.decode(encoded)
            }
        }
    }
}
