package cn.yingyya.android.toki.core.backup

import cn.yingyya.android.toki.core.otp.HmacAlgorithm
import kotlin.time.Instant

/**
 * 从加密备份记录中解码并通过校验的账户数据。
 *
 * 本地账户 ID、本机 Keystore 密文和指纹不可跨设备迁移。导入时会生成新的
 * 本地 ID、重新计算 [fingerprint]，并在写入数据库前用当前设备密钥加密
 * [plainSecret]。[plainSecret] 由 [BackupImporter] 持有，并在回调返回后立即清零。
 */
class BackupAccount(
    val issuer: String,
    val accountName: String,
    val fingerprint: String,
    val plainSecret: ByteArray,
    val algorithm: HmacAlgorithm,
    val digits: Int,
    val period: Int,
    val createdAt: Instant,
    val updatedAt: Instant,
    val sortOrder: Int,
)

/**
 * 完整校验后的流式导入结果。
 *
 * @property accountCount 调用方已提交的账户记录数量。
 */
data class BackupImportResult(
    val accountCount: Int,
)
