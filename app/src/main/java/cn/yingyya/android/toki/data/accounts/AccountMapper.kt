package cn.yingyya.android.toki.data.accounts

import cn.yingyya.android.toki.core.otp.HmacAlgorithm
import cn.yingyya.android.toki.data.database.AccountEntity
import kotlin.time.Instant

/**
 * 将数据库实体对象转换为领域模型
 */
fun AccountEntity.toDomain(): Account {
    return Account(
        id = AccountId(this.id),
        issuer = this.issuer,
        accountName = this.accountName,
        secretIv = this.secretIv,
        secretCipher = this.secretCipher,
        fingerprint = this.fingerprint,
        algorithm = HmacAlgorithm.fromName(this.algorithm),
        digits = this.digits,
        period = this.period,
        createdAt = Instant.fromEpochMilliseconds(this.createdAt),
        updatedAt = Instant.fromEpochMilliseconds(this.updatedAt),
        sortOrder = this.sortOrder
    )
}

/**
 * 将领域模型转换为数据库实体对象
 */
fun Account.toEntity(): AccountEntity {
    return AccountEntity(
        id = this.id.value,
        issuer = this.issuer,
        accountName = this.accountName,
        secretIv = this.secretIv,
        secretCipher = this.secretCipher,
        fingerprint = this.fingerprint,
        algorithm = this.algorithm.jcaName,
        digits = this.digits,
        period = this.period,
        createdAt = this.createdAt.toEpochMilliseconds(),
        updatedAt = this.updatedAt.toEpochMilliseconds(),
        sortOrder = this.sortOrder
    )
}
