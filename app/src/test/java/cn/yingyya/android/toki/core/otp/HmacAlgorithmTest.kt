/**
 * 验证 HMAC 算法名称解析与未知值回退规则。
 */
package cn.yingyya.android.toki.core.otp

import org.junit.Assert.assertEquals
import org.junit.Test

class HmacAlgorithmTest {
    @Test
    fun `fromName accepts enum names and JCA names`() {
        HmacAlgorithm.entries.forEach { algorithm ->
            assertEquals(algorithm, HmacAlgorithm.fromName(algorithm.name))
            assertEquals(
                algorithm,
                HmacAlgorithm.fromName(algorithm.name.lowercase()),
            )
            assertEquals(algorithm, HmacAlgorithm.fromName(algorithm.jcaName))
            assertEquals(
                algorithm,
                HmacAlgorithm.fromName(algorithm.jcaName.lowercase()),
            )
        }
    }

    @Test
    fun `fromName falls back to SHA1 for missing or unknown values`() {
        assertEquals(HmacAlgorithm.SHA1, HmacAlgorithm.fromName(null))
        assertEquals(HmacAlgorithm.SHA1, HmacAlgorithm.fromName(""))
        assertEquals(HmacAlgorithm.SHA1, HmacAlgorithm.fromName("unknown"))
    }
}
