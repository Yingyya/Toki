package cn.yingyya.android.toki.core.backup

import cn.yingyya.android.toki.core.crypto.EncryptedSecret
import cn.yingyya.android.toki.data.accounts.Account

/**
 * 连接备份 Payload 与本机 Android Keystore 加密逻辑。
 *
 * Keystore 密文与设备和本地账户 ID 绑定。因此备份文件不会包含数据库中的
 * Keystore 密文；导出加密流程中只会临时使用新分配的明文密钥字节数组。
 */
interface BackupSecretCodec {
    /**
     * 使用本机密钥解密账户。
     *
     * @return 新分配的可变数组。备份导出器会接管所有权，并在编码后将其清零。
     */
    fun revealSecret(account: Account): ByteArray

    /**
     * 使用当前设备密钥重新加密恢复的密钥。
     *
     * @param accountId 新生成的本地账户标识，用作 AAD。
     * @param plainSecret 导入器提供的明文密钥。
     */
    fun protectSecret(accountId: String, plainSecret: ByteArray): EncryptedSecret
}
