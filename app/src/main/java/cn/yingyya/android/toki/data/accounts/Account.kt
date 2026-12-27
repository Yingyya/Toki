package cn.yingyya.android.toki.data.accounts

import cn.yingyya.android.toki.core.otp.HmacAlgorithm
import kotlin.time.Instant

/**
 * 表示业务层使用的 TOTP 账号模型及其本机加密密钥字段。
 */
data class Account(
    val id: AccountId,
    val issuer: String,
    val accountName: String,
    val fingerprint: String,
    val secretCipher: ByteArray,
    val secretIv: ByteArray,
    val algorithm: HmacAlgorithm = HmacAlgorithm.SHA1,
    val digits: Int = 6,
    val period: Int = 30,
    val createdAt: Instant,
    val updatedAt: Instant,
    val sortOrder: Int = 0
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as Account

        if (digits != other.digits) return false
        if (period != other.period) return false
        if (sortOrder != other.sortOrder) return false
        if (id != other.id) return false
        if (issuer != other.issuer) return false
        if (accountName != other.accountName) return false
        if (fingerprint != other.fingerprint) return false
        if (!secretCipher.contentEquals(other.secretCipher)) return false
        if (!secretIv.contentEquals(other.secretIv)) return false
        if (algorithm != other.algorithm) return false
        if (createdAt != other.createdAt) return false
        if (updatedAt != other.updatedAt) return false

        return true
    }

    override fun hashCode(): Int {
        var result = digits
        result = 31 * result + period
        result = 31 * result + sortOrder
        result = 31 * result + id.hashCode()
        result = 31 * result + issuer.hashCode()
        result = 31 * result + accountName.hashCode()
        result = 31 * result + fingerprint.hashCode()
        result = 31 * result + secretCipher.contentHashCode()
        result = 31 * result + secretIv.contentHashCode()
        result = 31 * result + algorithm.hashCode()
        result = 31 * result + createdAt.hashCode()
        result = 31 * result + updatedAt.hashCode()
        return result
    }
}
