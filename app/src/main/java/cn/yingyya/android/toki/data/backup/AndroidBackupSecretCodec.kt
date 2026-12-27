package cn.yingyya.android.toki.data.backup

import cn.yingyya.android.toki.core.backup.BackupSecretCodec
import cn.yingyya.android.toki.core.crypto.EncryptedSecret
import cn.yingyya.android.toki.core.crypto.SecretCipher
import cn.yingyya.android.toki.data.accounts.Account
import javax.inject.Inject

/**
 * 将本机 Android Keystore 加解密适配为备份系统的密钥转换接口。
 */
class AndroidBackupSecretCodec @Inject constructor(
    private val secretCipher: SecretCipher,
) : BackupSecretCodec {
    override fun revealSecret(account: Account): ByteArray =
        secretCipher.decrypt(
            accountId = account.id.value,
            encrypted = EncryptedSecret(
                cipherText = account.secretCipher,
                iv = account.secretIv,
            ),
        )

    override fun protectSecret(
        accountId: String,
        plainSecret: ByteArray,
    ): EncryptedSecret = secretCipher.encrypt(accountId, plainSecret)
}
