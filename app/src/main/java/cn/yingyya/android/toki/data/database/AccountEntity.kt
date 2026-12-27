package cn.yingyya.android.toki.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val issuer: String,
    val accountName: String,
    val fingerprint: String,
    val secretCipher: ByteArray,
    val secretIv: ByteArray,
    val algorithm: String,
    val digits: Int,
    val period: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val sortOrder: Int
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as AccountEntity

        if (digits != other.digits) return false
        if (period != other.period) return false
        if (createdAt != other.createdAt) return false
        if (updatedAt != other.updatedAt) return false
        if (sortOrder != other.sortOrder) return false
        if (id != other.id) return false
        if (issuer != other.issuer) return false
        if (accountName != other.accountName) return false
        if (fingerprint != other.fingerprint) return false
        if (!secretCipher.contentEquals(other.secretCipher)) return false
        if (!secretIv.contentEquals(other.secretIv)) return false
        if (algorithm != other.algorithm) return false

        return true
    }

    override fun hashCode(): Int {
        var result = digits
        result = 31 * result + period
        result = 31 * result + createdAt.hashCode()
        result = 31 * result + updatedAt.hashCode()
        result = 31 * result + sortOrder
        result = 31 * result + id.hashCode()
        result = 31 * result + issuer.hashCode()
        result = 31 * result + accountName.hashCode()
        result = 31 * result + fingerprint.hashCode()
        result = 31 * result + secretCipher.contentHashCode()
        result = 31 * result + secretIv.contentHashCode()
        result = 31 * result + algorithm.hashCode()
        return result
    }
}

