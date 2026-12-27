package cn.yingyya.android.toki.core.backup

import cn.yingyya.android.toki.core.otp.HmacAlgorithm
import cn.yingyya.android.toki.data.accounts.Account
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import javax.inject.Inject

class BackupBinaryEncoder @Inject constructor() {
    /**
     * 布局依次为：版本、签发者、账户名、密钥、算法、位数、周期、创建时间、
     * 更新时间、排序序号和预留扩展字节。每个动态字段都带有长度前缀。
     */
    fun encodeAccount(account: Account, plainSecret: ByteArray): ByteArray {
        if (plainSecret.isEmpty() || plainSecret.size > BackupFormat.MAX_SECRET_BYTES) {
            invalidAccount("Account secret length is outside the supported range")
        }
        if (account.digits !in 6..8) {
            invalidAccount("Account digit count is outside the supported range")
        }
        if (account.period !in 1..3_600) {
            invalidAccount("Account period is outside the supported range")
        }
        val createdAtMillis = account.createdAt.toEpochMilliseconds()
        val updatedAtMillis = account.updatedAt.toEpochMilliseconds()
        if (createdAtMillis !in 0..updatedAtMillis) {
            invalidAccount("Account timestamps are invalid")
        }

        return encode { output ->
            output.writeByte(BackupFormat.PAYLOAD_VERSION.toInt())
            output.writeString(account.issuer, BackupFormat.MAX_ISSUER_BYTES)
            output.writeString(account.accountName, BackupFormat.MAX_ACCOUNT_NAME_BYTES)
            output.writeSizedBytes(plainSecret)
            output.writeByte(algorithmCode(account.algorithm))
            output.writeByte(account.digits)
            output.writeInt(account.period)
            output.writeLong(createdAtMillis)
            output.writeLong(updatedAtMillis)
            output.writeInt(account.sortOrder)
            output.writeInt(0)
        }
    }

    private fun encode(block: (DataOutputStream) -> Unit): ByteArray {
        val bytes = WipeableByteArrayOutputStream()
        try {
            DataOutputStream(bytes).use { output ->
                block(output)
                output.flush()
            }
            return bytes.toByteArray()
        } catch (error: BackupException) {
            throw error
        } catch (error: RuntimeException) {
            throw BackupException(
                BackupErrorCode.INVALID_ACCOUNT_DATA,
                "Unable to encode backup payload",
                error,
            )
        } finally {
            bytes.wipe()
        }
    }

    private fun DataOutputStream.writeString(value: String, maxBytes: Int) {
        val bytes = value.encodeToByteArray()
        if (bytes.size > maxBytes) {
            throw BackupException(
                BackupErrorCode.INVALID_ACCOUNT_DATA,
                "Account string exceeds the maximum encoded length",
            )
        }
        writeSizedBytes(bytes)
    }

    private fun DataOutputStream.writeSizedBytes(bytes: ByteArray) {
        writeInt(bytes.size)
        write(bytes)
    }

    private fun algorithmCode(algorithm: HmacAlgorithm): Int =
        when (algorithm) {
            HmacAlgorithm.SHA1 -> 1
            HmacAlgorithm.SHA256 -> 2
            HmacAlgorithm.SHA512 -> 3
        }

    private fun invalidAccount(message: String): Nothing =
        throw BackupException(BackupErrorCode.INVALID_ACCOUNT_DATA, message)

    private class WipeableByteArrayOutputStream : ByteArrayOutputStream() {
        fun wipe() {
            buf.fill(0)
            reset()
        }
    }

}
