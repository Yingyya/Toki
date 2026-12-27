/**
 * 验证备份密钥派生、AES-GCM 加解密与认证元数据的密码学行为。
 */
package cn.yingyya.android.toki.core.backup

import cn.yingyya.android.toki.core.crypto.AesGcmCipher
import javax.crypto.AEADBadTagException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupCryptoTest {
    @Test
    fun `PBKDF2 HMAC SHA256 derives RFC-compatible 256 bit key`() {
        val key = KeyDerivation().deriveKey(
            password = "password".toCharArray(),
            salt = "0123456789abcdef".encodeToByteArray(),
            iterations = 10_000,
        )

        assertArrayEquals(
            "d18753e9c0dc5f9aa20da832d227be16b33644df15f0c0b46ee2ab0eb8fe6805"
                .hexToBytes(),
            key,
        )
        assertEquals(32, key.size)
    }

    @Test
    fun `PBKDF2 rejects invalid salt and iteration limits`() {
        val derivation = KeyDerivation()

        assertThrows(BackupException::class.java) {
            derivation.deriveKey("password".toCharArray(), ByteArray(4), 10_000)
        }
        assertThrows(BackupException::class.java) {
            derivation.deriveKey("password".toCharArray(), ByteArray(16), 1)
        }
    }

    @Test
    fun `AES GCM round trips and emits ciphertext plus 128 bit tag`() {
        val key = key()
        val iv = ByteArray(12) { (it + 1).toByte() }
        val aad = "authenticated metadata".encodeToByteArray()
        val plaintext = "one time secret".encodeToByteArray()

        val ciphertext = AesGcmCipher().encrypt(key, iv, aad, plaintext)
        val restored = AesGcmCipher().decrypt(key, iv, aad, ciphertext)

        assertArrayEquals(plaintext, restored)
        assertEquals(plaintext.size + 16, ciphertext.size)
        assertFalse(ciphertext.contentEquals(plaintext))
    }

    @Test
    fun `AES GCM authenticates key iv ciphertext and aad`() {
        val key = key()
        val iv = ByteArray(12) { it.toByte() }
        val aad = ByteArray(33) { (it + 3).toByte() }
        val ciphertext = AesGcmCipher().encrypt(
            key,
            iv,
            aad,
            "secret".encodeToByteArray(),
        )
        val cipher = AesGcmCipher()

        assertThrows(AEADBadTagException::class.java) {
            cipher.decrypt(key.copyOf().also { it[0] = (it[0] + 1).toByte() }, iv, aad, ciphertext)
        }
        assertThrows(AEADBadTagException::class.java) {
            cipher.decrypt(key, iv.copyOf().also { it[0] = (it[0] + 1).toByte() }, aad, ciphertext)
        }
        assertThrows(AEADBadTagException::class.java) {
            cipher.decrypt(key, iv, aad.copyOf().also { it[0] = (it[0] + 1).toByte() }, ciphertext)
        }
        assertThrows(AEADBadTagException::class.java) {
            cipher.decrypt(
                key,
                iv,
                aad,
                ciphertext.copyOf().also { it[it.lastIndex] = (it.last() + 1).toByte() },
            )
        }
    }

    @Test
    fun `AES GCM ciphertext changes with IV for identical plaintext`() {
        val key = key()
        val aad = "aad".encodeToByteArray()
        val plaintext = "same".encodeToByteArray()
        val cipher = AesGcmCipher()

        val first = cipher.encrypt(key, ByteArray(12) { 1 }, aad, plaintext)
        val second = cipher.encrypt(key, ByteArray(12) { 2 }, aad, plaintext)

        assertFalse(first.contentEquals(second))
    }

    private fun key(): ByteArray =
        ByteArray(32) { (it + 1).toByte() }

    private fun String.hexToBytes(): ByteArray =
        chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}
