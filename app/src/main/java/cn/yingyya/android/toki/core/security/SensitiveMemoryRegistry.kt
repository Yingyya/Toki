package cn.yingyya.android.toki.core.security

import javax.inject.Inject
import javax.inject.Singleton

/**
 * 敏感内存缓存的清理协调器。
 *
 * 缓存所有者通过 [register] 注册清理动作。[clearAll] 会先递增内存代次，再通知
 * 所有已注册的缓存清理内容。异步计算可以在开始和写回缓存前比较代次，避免清理
 * 完成后把旧计算得到的数据重新写入缓存。
 */
@Singleton
class SensitiveMemoryRegistry @Inject constructor() {
    /**
     * 表示一项敏感内存缓存的清理动作。
     */
    fun interface Cleaner {
        /**
         * 立即移除或覆盖对应缓存中的敏感内容。
         */
        fun clear()
    }

    /**
     * 清理动作的注册凭据。
     */
    fun interface Registration : AutoCloseable {
        /**
         * 取消注册；重复关闭不会产生额外影响。
         */
        override fun close()
    }

    /**
     * 以独立实例标识一次注册，避免值相等导致错误的取消行为。
     */
    private class Entry(
        val cleaner: Cleaner,
    )

    /**
     * 同时保护已注册清理动作和当前内存代次。
     */
    private val lock = Any()

    /**
     * 当前仍然有效的清理动作。
     */
    private val entries = linkedSetOf<Entry>()

    /**
     * 每次请求清理时递增的内存代次。
     */
    private var generation = 0L

    /**
     * 获取当前内存代次。
     *
     * @return 单调递增的代次值；每次 [clearAll] 执行时都会变化。
     */
    fun currentGeneration(): Long = synchronized(lock) {
        generation
    }

    /**
     * 注册一个敏感内存清理动作。
     *
     * @param cleaner 在清理敏感内存时执行的动作。
     * @return 用于取消注册的凭据；调用方销毁时应关闭该凭据。
     */
    fun register(cleaner: Cleaner): Registration {
        val entry = Entry(cleaner)
        synchronized(lock) {
            entries += entry
        }
        return Registration {
            synchronized(lock) {
                entries.remove(entry)
            }
        }
    }

    /**
     * 清理所有已注册的敏感内存缓存。
     *
     * 此方法先递增内存代次，再在注册表锁之外调用清理动作，避免调用较慢或需要
     * 再次访问注册表时形成死锁。
     */
    fun clearAll() {
        val cleaners = synchronized(lock) {
            generation += 1L
            entries.map(Entry::cleaner)
        }
        cleaners.forEach(Cleaner::clear)
    }
}
