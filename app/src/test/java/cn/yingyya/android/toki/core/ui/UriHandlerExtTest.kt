package cn.yingyya.android.toki.core.ui

import androidx.compose.ui.platform.UriHandler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UriHandlerExtTest {
    @Test
    fun `successful uri launch does not invoke fallback`() {
        val uriHandler = FakeUriHandler()
        var failed = false

        uriHandler.openUriSafely("https://example.com") {
            failed = true
        }

        assertEquals(listOf("https://example.com"), uriHandler.openedUris)
        assertFalse(failed)
    }

    @Test
    fun `unavailable uri handler invokes fallback instead of crashing`() {
        val uriHandler = FakeUriHandler(
            failure = IllegalArgumentException("No activity found"),
        )
        var failed = false

        uriHandler.openUriSafely("mailto:user@example.com") {
            failed = true
        }

        assertTrue(failed)
    }

    private class FakeUriHandler(
        private val failure: Throwable? = null,
    ) : UriHandler {
        val openedUris = mutableListOf<String>()

        override fun openUri(uri: String) {
            openedUris += uri
            failure?.let { throw it }
        }
    }
}
