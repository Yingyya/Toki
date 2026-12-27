package cn.yingyya.android.toki.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY sortOrder ASC, createdAt ASC")
    fun getAll(): List<AccountEntity>

    /**
     * 按账号唯一标识读取最新的数据库记录。
     */
    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    fun getById(id: String): AccountEntity?

    @Query(
        "SELECT * FROM accounts " +
            "ORDER BY sortOrder ASC, createdAt ASC, id ASC " +
            "LIMIT :limit OFFSET :offset"
    )
    fun getPage(limit: Int, offset: Int): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE fingerprint = :fingerprint LIMIT 1")
    fun findByFingerprint(fingerprint: String): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: AccountEntity)

    @Upsert
    suspend fun upsert(entity: AccountEntity)

    @Update
    suspend fun update(entity: AccountEntity): Int

    @Query("UPDATE accounts SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: String, sortOrder: Int): Int

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM accounts")
    suspend fun maxSortOrder(): Int

    @Query("DELETE FROM accounts WHERE id = :id")
    fun deleteById(id: String): Int

    @Query("DELETE FROM accounts")
    fun deleteAll(): Int
}
