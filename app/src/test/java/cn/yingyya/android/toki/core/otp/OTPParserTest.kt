package cn.yingyya.android.toki.core.otp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class OTPParserTest {
    @Test
    fun `parse applies defaults and reads issuer from label`() {
        val result = OTPParser.parse(
            "otpauth://totp/GitHub:octocat?secret=JBSWY3DPEHPK3PXP",
        )

        assertEquals("GitHub", result.issuer)
        assertEquals("octocat", result.accountName)
        assertEquals("JBSWY3DPEHPK3PXP", result.secret)
        assertEquals(HmacAlgorithm.SHA1, result.algorithm)
        assertEquals(6, result.digits)
        assertEquals(30, result.period)
    }

    @Test
    fun `parse accepts case-insensitive scheme type and parameter names`() {
        val result = OTPParser.parse(
            "OTPAUTH://TOTP/Example%3Aalice" +
                "?SECRET=jbsw%20y3dp-ehpk3pxp%3D%3D%3D%3D%3D%3D" +
                "&ALGORITHM=sha512&DIGITS=8&PERIOD=60",
        )

        assertEquals("Example", result.issuer)
        assertEquals("alice", result.accountName)
        assertEquals("JBSWY3DPEHPK3PXP", result.secret)
        assertEquals(HmacAlgorithm.SHA512, result.algorithm)
        assertEquals(8, result.digits)
        assertEquals(60, result.period)
    }

    @Test
    fun `query issuer overrides label issuer`() {
        val result = OTPParser.parse(
            "otpauth://totp/Label:alice?secret=JBSWY3DPEHPK3PXP&issuer=Override",
        )

        assertEquals("Override", result.issuer)
        assertEquals("alice", result.accountName)
    }

    @Test
    fun `blank query issuer falls back to label issuer`() {
        val result = OTPParser.parse(
            "otpauth://totp/Label:alice?secret=JBSWY3DPEHPK3PXP&issuer=%20",
        )

        assertEquals("Label", result.issuer)
    }

    @Test
    fun `label without separator is used as account name`() {
        val result = OTPParser.parse(
            "otpauth://totp/%20octocat%20?secret=JBSWY3DPEHPK3PXP",
        )

        assertEquals("", result.issuer)
        assertEquals("octocat", result.accountName)
    }

    @Test
    fun `percent encoded unicode values are decoded`() {
        val result = OTPParser.parse(
            "otpauth://totp/%E4%BE%8B%E5%AD%90%3A%E7%94%A8%E6%88%B7" +
                "?secret=JBSWY3DPEHPK3PXP" +
                "&issuer=%E6%B5%8B%E8%AF%95",
        )

        assertEquals("测试", result.issuer)
        assertEquals("用户", result.accountName)
    }

    @Test
    fun `encoded separators remain part of decoded values`() {
        val result = OTPParser.parse(
            "otpauth://totp/Example%3Auser?secret=JBSWY3DPEHPK3PXP" +
                "&issuer=A%26B",
        )

        assertEquals("A&B", result.issuer)
    }

    @Test
    fun `parse accepts supported numeric and algorithmic boundaries`() {
        val minimum = OTPParser.parse(
            "otpauth://totp/a?secret=A&digits=6&period=1&algorithm=SHA256",
        )
        val maximum = OTPParser.parse(
            "otpauth://totp/a?secret=A&digits=8&period=3600&algorithm=sha1",
        )

        assertEquals(6, minimum.digits)
        assertEquals(1, minimum.period)
        assertEquals(HmacAlgorithm.SHA256, minimum.algorithm)
        assertEquals(8, maximum.digits)
        assertEquals(3600, maximum.period)
        assertEquals(HmacAlgorithm.SHA1, maximum.algorithm)
    }

    @Test
    fun `empty input reports EMPTY`() {
        assertError(OTPAuthErrorCode.EMPTY, "")
        assertError(OTPAuthErrorCode.EMPTY, " \t\n")
    }

    @Test
    fun `oversized uri reports URI_TOO_LONG`() {
        assertError(
            OTPAuthErrorCode.URI_TOO_LONG,
            "otpauth://totp/alice?secret=A&padding=" + "a".repeat(4096),
        )
    }

    @Test
    fun `non otp uris report NOT_OTP_AUTH`() {
        listOf(
            "https://example.com",
            "otpauth://totp/%ZZ?secret=A",
            "otpauth://totp/alice?secret=A#fragment",
            "otpauth://totp",
            "otpauth://totp/alice?secret=A&issuer=a&issuer=b",
            "otpauth://totp/alice?secret=A&issuer=a&ISSUER=b",
            "otpauth://totp/%FF?secret=A",
        ).forEach { uri ->
            assertError(OTPAuthErrorCode.NOT_OTP_AUTH, uri)
        }
    }

    @Test
    fun `unsupported otp type reports UNSUPPORTED_TYPE`() {
        assertError(
            OTPAuthErrorCode.UNSUPPORTED_TYPE,
            "otpauth://hotp/alice?secret=A&counter=0",
        )
    }

    @Test
    fun `migration uri reports UNSUPPORTED_MIGRATION`() {
        assertError(
            OTPAuthErrorCode.UNSUPPORTED_MIGRATION,
            "OTPAUTH-MIGRATION://migration?secret=A",
        )
    }

    @Test
    fun `invalid labels report MISSING_LABEL or INVALID_LABEL`() {
        assertError(
            OTPAuthErrorCode.MISSING_LABEL,
            "otpauth://totp/?secret=A",
        )
        assertError(
            OTPAuthErrorCode.MISSING_LABEL,
            "otpauth://totp/GitHub%3A?secret=A",
        )
        assertError(
            OTPAuthErrorCode.INVALID_LABEL,
            "otpauth://totp/${"a".repeat(129)}?secret=A",
        )
        assertError(
            OTPAuthErrorCode.INVALID_LABEL,
            "otpauth://totp/alice?secret=A&issuer=${"a".repeat(129)}",
        )
    }

    @Test
    fun `invalid secrets report MISSING_SECRET or INVALID_SECRET`() {
        assertError(
            OTPAuthErrorCode.MISSING_SECRET,
            "otpauth://totp/alice?issuer=Test",
        )
        assertError(
            OTPAuthErrorCode.MISSING_SECRET,
            "otpauth://totp/alice?secret=%20---%3D%3D%3D",
        )
        assertError(
            OTPAuthErrorCode.INVALID_SECRET,
            "otpauth://totp/alice?secret=0189",
        )
        assertError(
            OTPAuthErrorCode.INVALID_SECRET,
            "otpauth://totp/alice?secret=" + "A".repeat(513),
        )
    }

    @Test
    fun `invalid digits report INVALID_DIGITS`() {
        listOf("", "abc", "5", "9", "999999999999999999999").forEach { value ->
            assertError(
                OTPAuthErrorCode.INVALID_DIGITS,
                "otpauth://totp/alice?secret=A&digits=$value",
            )
        }
    }

    @Test
    fun `invalid periods report INVALID_PERIOD`() {
        listOf("", "abc", "0", "-1", "3601", "999999999999999999999")
            .forEach { value ->
                assertError(
                    OTPAuthErrorCode.INVALID_PERIOD,
                    "otpauth://totp/alice?secret=A&period=$value",
                )
            }
    }

    @Test
    fun `unsupported algorithms report INVALID_ALGORITHM`() {
        assertError(
            OTPAuthErrorCode.INVALID_ALGORITHM,
            "otpauth://totp/alice?secret=A&algorithm=MD5",
        )
    }

    private fun assertError(
        expected: OTPAuthErrorCode,
        uri: String,
    ) {
        val exception = assertThrows(InvalidOTPAuthException::class.java) {
            OTPParser.parse(uri)
        }

        assertEquals(expected, exception.code)
    }
}
