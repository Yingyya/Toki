package cn.yingyya.android.toki.core.ui

import androidx.compose.ui.platform.UriHandler

/**
 * 打开外部链接，并在设备上没有可处理该 URI 的应用时执行降级处理。
 */
internal fun UriHandler.openUriSafely(
    uri: String,
    onFailure: () -> Unit,
) {
    if (runCatching { openUri(uri) }.isFailure) {
        onFailure()
    }
}
