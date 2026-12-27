package cn.yingyya.android.toki.core.backup

import java.security.GeneralSecurityException
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject

/**
 * 使用 PBKDF2-HMAC-SHA256 派生 256 位备份密钥。
 *
 * 调用方拥有返回的密钥，并必须在处理完全部记录后将其清零。
 */
class KeyDerivation @Inject constructor() {
    /**
     * @param password 用户输入的密码。调用方仍负责清理此数组。
     * @param salt 备份文件头中的 16 字节随机 Salt。
     * @param iterations 格式允许范围内的 PBKDF2 迭代次数。
     * @return 新分配的 32 字节 AES 密钥。
     */
    fun deriveKey(
        password: CharArray,
        salt: ByteArray,
        iterations: Int,
    ): ByteArray {
        if (salt.size != BackupFormat.SALT_LENGTH ||
            iterations !in BackupFormat.MIN_KDF_ITERATIONS..BackupFormat.MAX_KDF_ITERATIONS
        ) {
            throw BackupException(
                BackupErrorCode.INVALID_KDF_PARAMETERS,
                "Invalid PBKDF2 parameters",
            )
        }

        val specification = PBEKeySpec(password, salt, iterations, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(specification)
                .encoded
        } catch (error: GeneralSecurityException) {
            throw BackupException(
                BackupErrorCode.INVALID_KDF_PARAMETERS,
                "Unable to derive the backup key",
                error,
            )
        } catch (error: IllegalArgumentException) {
            throw BackupException(
                BackupErrorCode.INVALID_KDF_PARAMETERS,
                "Invalid PBKDF2 parameters",
                error,
            )
        } finally {
            specification.clearPassword()
        }
    }
}
