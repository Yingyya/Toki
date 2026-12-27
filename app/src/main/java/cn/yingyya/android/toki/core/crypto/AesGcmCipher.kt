package cn.yingyya.android.toki.core.crypto

import cn.yingyya.android.toki.core.backup.BackupFormat
import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject

/**
 * 对 `AES/GCM/NoPadding` 的轻量无状态封装。
 *
 * 每次操作都由调用方传入独立 IV。此类不会从数据派生 IV，也不会复用默认 IV。
 */
class AesGcmCipher @Inject constructor() {
    /**
     * 加密一条记录负载并附加 128 位认证标签。
     *
     * @param key 256 位 AES 密钥。
     * @param iv 此密钥下唯一的 12 字节 IV。
     * @param aad 文件头、记录长度和记录类型的字节。
     * @param plaintext 待保护的负载字节。
     */
    fun encrypt(
        key: ByteArray,
        iv: ByteArray,
        aad: ByteArray,
        plaintext: ByteArray,
    ): ByteArray {
        validateParameters(key, iv)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(key, "AES"),
            GCMParameterSpec(BackupFormat.GCM_TAG_BITS, iv),
        )
        cipher.updateAAD(aad)
        return cipher.doFinal(plaintext)
    }

    /**
     * 认证并解密一条记录负载。
     *
     * 密文、标签、IV 或 AAD 被修改时会抛出 `AEADBadTagException`，
     * 不会返回未经认证的字节。
     */
    fun decrypt(
        key: ByteArray,
        iv: ByteArray,
        aad: ByteArray,
        ciphertext: ByteArray,
    ): ByteArray {
        validateParameters(key, iv)
        if (ciphertext.size < BackupFormat.GCM_TAG_LENGTH) {
            throw GeneralSecurityException("Ciphertext does not contain a full GCM tag")
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(key, "AES"),
            GCMParameterSpec(BackupFormat.GCM_TAG_BITS, iv),
        )
        cipher.updateAAD(aad)
        return cipher.doFinal(ciphertext)
    }

    private fun validateParameters(key: ByteArray, iv: ByteArray) {
        require(key.size == 32) { "AES-256 requires a 32-byte key" }
        require(iv.size == BackupFormat.IV_LENGTH) {
            "AES-GCM requires a ${BackupFormat.IV_LENGTH}-byte IV"
        }
    }

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
