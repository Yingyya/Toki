package cn.yingyya.android.toki.core.ui.navigation

import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

@Serializable
sealed interface AppRoute : NavKey {
    @Serializable
    data object Home : AppRoute

    @Serializable
    data object Setting : AppRoute

    @Serializable
    data object About : AppRoute

    @Serializable
    data object ThirdPartyLicenses : AppRoute

    @Serializable
    data object Add : AppRoute

    @Serializable
    data class ImportBackup(val uri: String) : AppRoute
}
