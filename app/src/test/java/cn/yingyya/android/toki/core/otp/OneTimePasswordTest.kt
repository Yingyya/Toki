/**
 * 使用标准测试向量验证 HOTP 与 TOTP 的计算结果。
 */
package cn.yingyya.android.toki.core.otp

import cn.yingyya.android.toki.core.otp.hotp.HmacOneTimePasswordConfig
import cn.yingyya.android.toki.core.otp.hotp.hotp
import cn.yingyya.android.toki.core.otp.totp.TimeOneTimePasswordConfig
import cn.yingyya.android.toki.core.otp.totp.totp
import cn.yingyya.android.toki.core.time.TimeProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class OneTimePasswordTest {
    private val timeProvider = FixedTimeProvider()
    private val otp = OTP(timeProvider)

    @Test
    fun `hotp matches RFC 4226 test vectors`() {
        val config = HmacOneTimePasswordConfig(
            secret = "12345678901234567890".encodeToByteArray(),
            algorithm = HmacAlgorithm.SHA1,
            digits = 6,
        )
        val expectedCodes = listOf(
            "755224",
            "287082",
            "359152",
            "969429",
            "338314",
            "254676",
            "287922",
            "162583",
            "399871",
            "520489",
        )

        expectedCodes.forEachIndexed { counter, expectedCode ->
            assertEquals(
                expectedCode,
                otp.hotp(config, counter.toLong()),
            )
        }
    }

    @Test
    fun `totp matches RFC 6238 SHA1 test vectors`() {
        val config = TimeOneTimePasswordConfig(
            secret = "12345678901234567890".encodeToByteArray(),
            step = 30.seconds,
            digits = 8,
            algorithm = HmacAlgorithm.SHA1,
        )
        val vectors = listOf(
            59L to "94287082",
            1_111_111_109L to "07081804",
            1_111_111_111L to "14050471",
            1_234_567_890L to "89005924",
            2_000_000_000L to "69279037",
            20_000_000_000L to "65353130",
        )

        vectors.forEach { (epochSeconds, expectedCode) ->
            assertEquals(
                expectedCode,
                otp.totp(config, computeMilli = epochSeconds * 1_000L),
            )
        }
    }

    @Test
    fun `totp matches RFC 6238 SHA256 and SHA512 test vectors`() {
        data class Vector(
            val epochSeconds: Long,
            val sha256: String,
            val sha512: String,
        )

        val sha256Config = TimeOneTimePasswordConfig(
            secret = "12345678901234567890123456789012".encodeToByteArray(),
            step = 30.seconds,
            digits = 8,
            algorithm = HmacAlgorithm.SHA256,
        )
        val sha512Config = TimeOneTimePasswordConfig(
            secret = "1234567890123456789012345678901234567890123456789012345678901234"
                .encodeToByteArray(),
            step = 30.seconds,
            digits = 8,
            algorithm = HmacAlgorithm.SHA512,
        )
        val vectors = listOf(
            Vector(59L, "46119246", "90693936"),
            Vector(1_111_111_109L, "68084774", "25091201"),
            Vector(1_111_111_111L, "67062674", "99943326"),
            Vector(1_234_567_890L, "91819424", "93441116"),
            Vector(2_000_000_000L, "90698825", "38618901"),
            Vector(20_000_000_000L, "77737706", "47863826"),
        )

        vectors.forEach { vector ->
            val computeMilli = vector.epochSeconds * 1_000L
            assertEquals(
                vector.sha256,
                otp.totp(sha256Config, computeMilli),
            )
            assertEquals(
                vector.sha512,
                otp.totp(sha512Config, computeMilli),
            )
        }
    }

    @Test
    fun `totp uses the configured time provider when time is not supplied`() {
        timeProvider.currentTimeMillis = 59_000L
        val config = TimeOneTimePasswordConfig(
            secret = "12345678901234567890".encodeToByteArray(),
            digits = 8,
        )

        assertEquals("94287082", otp.totp(config))
    }

    @Test
    fun `totp changes only when crossing a time step`() {
        val config = TimeOneTimePasswordConfig(
            secret = "12345678901234567890".encodeToByteArray(),
            digits = 8,
        )

        assertEquals(
            otp.totp(config, computeMilli = 30_000L),
            otp.totp(config, computeMilli = 59_999L),
        )
        assertNotEquals(
            otp.totp(config, computeMilli = 59_999L),
            otp.totp(config, computeMilli = 60_000L),
        )
    }

    @Test
    fun `totp honors the configured start time`() {
        val config = TimeOneTimePasswordConfig(
            secret = "12345678901234567890".encodeToByteArray(),
            start = Instant.fromEpochSeconds(59),
            step = 30.seconds,
            digits = 8,
        )

        assertEquals(
            "94287082",
            otp.totp(config, computeMilli = 89_000L),
        )
    }

    private class FixedTimeProvider(
        var currentTimeMillis: Long = 0L,
    ) : TimeProvider {
        override fun currentTimeMillis(): Long = currentTimeMillis

        override fun elapsedRealtimeMillis(): Long = currentTimeMillis

        override fun epochSecond(): Long = currentTimeMillis / 1_000L

        override fun now(): Instant =
            Instant.fromEpochMilliseconds(currentTimeMillis)
    }
}
