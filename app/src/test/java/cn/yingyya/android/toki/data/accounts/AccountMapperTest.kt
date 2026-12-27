/**
 * 验证账号业务模型与 Room 实体之间的双向字段映射。
 */
package cn.yingyya.android.toki.data.accounts

import cn.yingyya.android.toki.core.otp.HmacAlgorithm
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Instant

class AccountMapperTest {
    @Test
    fun `domain model round trip preserves every field and algorithm`() {
        HmacAlgorithm.entries.forEach { algorithm ->
            val account = account(algorithm)

            val entity = account.toEntity()
            val restored = entity.toDomain()

            assertEquals(algorithm.jcaName, entity.algorithm)
            assertEquals(account, restored)
        }
    }

    @Test
    fun `entity mapping accepts legacy JCA algorithm names`() {
        HmacAlgorithm.entries.forEach { algorithm ->
            val entity = account(algorithm).toEntity().copy(
                algorithm = algorithm.jcaName,
            )

            assertEquals(algorithm, entity.toDomain().algorithm)
        }
    }

    @Test
    fun `unknown entity algorithm falls back to SHA1`() {
        val entity = account(HmacAlgorithm.SHA256).toEntity().copy(
            algorithm = "unknown",
        )

        assertEquals(HmacAlgorithm.SHA1, entity.toDomain().algorithm)
    }

    @Test
    fun `mapping converts epoch timestamps without losing precision`() {
        val account = account(HmacAlgorithm.SHA1).copy(
            createdAt = Instant.fromEpochMilliseconds(1_234_567_890_123L),
            updatedAt = Instant.fromEpochMilliseconds(1_234_567_999_456L),
        )

        val entity = account.toEntity()
        val restored = entity.toDomain()

        assertEquals(1_234_567_890_123L, entity.createdAt)
        assertEquals(1_234_567_999_456L, entity.updatedAt)
        assertEquals(account.createdAt, restored.createdAt)
        assertEquals(account.updatedAt, restored.updatedAt)
    }

    private fun account(algorithm: HmacAlgorithm): Account =
        Account(
            id = AccountId("account-id"),
            issuer = "Example",
            accountName = "alice@example.com",
            fingerprint = "fingerprint",
            secretCipher = byteArrayOf(1, 2, 3, 4),
            secretIv = byteArrayOf(5, 6, 7, 8),
            algorithm = algorithm,
            digits = 8,
            period = 60,
            createdAt = Instant.fromEpochMilliseconds(1_000L),
            updatedAt = Instant.fromEpochMilliseconds(2_000L),
            sortOrder = 3,
        )
}
