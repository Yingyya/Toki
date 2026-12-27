package cn.yingyya.android.toki.core.avatar

import androidx.compose.runtime.Immutable
import java.util.Locale

private val IssuerAssetSeparators = Regex("[\\s_.-]+")

@Immutable
data class IssuerIcon(val name: String)

/**
 * 将用户填写的服务名转换为 assets/issuers 下使用的规范化资源名。
 */
internal fun issuerAssetKey(issuer: String): String =
    issuer
        .trim()
        .lowercase(Locale.ROOT)
        .replace(IssuerAssetSeparators, "-")
        .trim('-')
