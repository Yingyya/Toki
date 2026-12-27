package cn.yingyya.android.toki.data.accounts

import cn.yingyya.android.toki.core.otp.HmacAlgorithm
import kotlinx.coroutines.flow.Flow

interface AccountRepository {
    /**
     * 观察全部 OTP 账户
     *
     * @return 按 [Account.sortOrder] 排序的账户流；没有账户时发射空列表
     */
    fun observeAccounts(): Flow<List<Account>>

    /**
     * 一次性获取全部 OTP 账户
     *
     * @return 当前全部账户，排序规则与 [observeAccounts] 一致
     */
    fun getAllAccounts(): List<Account>

    /**
     * 新增 OTP 账户
     *
     * 传入的 [Account] 应已包含唯一 id 和有效时间戳；实现负责持久化，
     * 并可在写入时校正 [Account.updatedAt] 与 [Account.sortOrder]
     *
     * @return 实际持久化后的账户
     */
    suspend fun addAccount(
        issuer: String,
        accountName: String,
        secretBase32: String,
        algorithm: HmacAlgorithm,
        digits: Int,
        period: Int
    ): Account

    /**
     * 生成账号在当前时间步长内的验证码。
     *
     * 实现只应在本次计算期间持有解密后的明文密钥，并在计算结束后立即覆盖
     * 临时明文，不应将其长期保留在内存缓存中。
     *
     * @param account 包含加密密钥和 OTP 参数的账号。
     * @return 当前时间步长内的非空验证码。
     * @throws Exception 无法解密账号密钥或计算验证码时抛出。
     */
    suspend fun generateCode(account: Account): String

    /**
     * 删除 OTP 账户
     *
     * @param id 账户唯一标识
     * @return `true` 表示删除成功；账户不存在时返回 `false`
     */
    suspend fun deleteAccount(id: AccountId): Boolean

    /**
     * 按指定顺序重新排列 OTP 账户
     *
     * 实现应在一个事务中按列表索引重写 [Account.sortOrder]
     * 列表应包含当前全部账户的 id
     *
     * @param orderedIds 按目标顺序排列的账户 id 列表
     */
    suspend fun reorderAccounts(orderedIds: List<AccountId>)

    /**
     * 更新 OTP 账户
     *
     * 根据 [Account.id] 定位账户并更新其字段；实现应同步更新 [Account.updatedAt]
     *
     * @param account 包含最新字段值的 OTP 账户
     * @return `true` 表示更新成功；账户不存在时返回 `false`
     */
    suspend fun updateAccount(account: Account): Boolean
}
