package cn.yingyya.android.toki.core.avatar

import org.junit.Assert.assertEquals
import org.junit.Test

class IssuerIconTest {
    @Test
    fun `issuer names map to matching asset keys`() {
        assertEquals("google-cloud", issuerAssetKey("Google Cloud"))
        assertEquals("microsoft-azure", issuerAssetKey("  Microsoft Azure  "))
        assertEquals("tencent-cloud", issuerAssetKey("Tencent_Cloud"))
        assertEquals("google-cloud", issuerAssetKey("google.cloud"))
        assertEquals("", issuerAssetKey("  ---  "))
    }
}
