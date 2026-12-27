/**
 * 验证账号模型对字节数组字段的相等性与哈希语义。
 */
package cn.yingyya.android.toki.data.accounts

import cn.yingyya.android.toki.core.otp.HmacAlgorithm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Test
import kotlin.time.Instant

class AccountTest {
    @Test
    fun `equality compares byte arrays by content`() {
        val original = account()
        val equalCopy = original.copy(
            secretCipher = original.secretCipher.copyOf(),
            secretIv = original.secretIv.copyOf(),
        )

        assertNotSame(original.secretCipher, equalCopy.secretCipher)
        assertEquals(original, equalCopy)
        assertEquals(original.hashCode(), equalCopy.hashCode())
    }

    @Test
    fun `equality detects changes to encrypted byte arrays`() {
        val original = account()

        assertNotEquals(
            original,
            original.copy(secretCipher = byteArrayOf(9, 2, 3)),
        )
        assertNotEquals(
            original,
            original.copy(secretIv = byteArrayOf(9, 6, 7)),
        )
    }

    @Test
    fun `account ids expose their entity representation`() {
        val id = AccountId("abc-123")

        assertEquals("abc-123", id.toEntityId())
    }

    private fun account(): Account =
        Account(
            id = AccountId("id"),
            issuer = "Issuer",
            accountName = "account",
            fingerprint = "fingerprint",
            secretCipher = byteArrayOf(1, 2, 3),
            secretIv = byteArrayOf(4, 5, 6),
            algorithm = HmacAlgorithm.SHA1,
            createdAt = Instant.fromEpochMilliseconds(10),
            updatedAt = Instant.fromEpochMilliseconds(20),
        )
}
