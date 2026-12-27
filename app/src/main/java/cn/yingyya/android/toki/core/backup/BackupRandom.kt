package cn.yingyya.android.toki.core.backup

import java.security.SecureRandom
import javax.inject.Inject

/**
 * 为 Salt 和记录 IV 提供密码学安全的随机字节
 */
fun interface BackupRandom {
    /**
     * 返回一个长度恰好为 [size] 的新分配随机字节数组
     */
    fun nextBytes(size: Int): ByteArray
}

/**
 * 基于 [SecureRandom] 的 Android/JVM 实现。
 */
class SecureBackupRandom @Inject constructor() : BackupRandom {
    private val secureRandom = SecureRandom()

    override fun nextBytes(size: Int): ByteArray {
        require(size >= 0) { "Random byte count cannot be negative" }
        return ByteArray(size).also(secureRandom::nextBytes)
    }
}
