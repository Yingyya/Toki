package cn.yingyya.android.toki.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import cn.yingyya.android.toki.core.security.AppLockManager
import cn.yingyya.android.toki.core.ui.navigation.AppRoute
import cn.yingyya.android.toki.core.ui.navigation.LocalNavigator
import cn.yingyya.android.toki.core.ui.navigation.Navigator
import cn.yingyya.android.toki.feature.about.AboutScreen
import cn.yingyya.android.toki.feature.about.ThirdPartyLicensesScreen
import cn.yingyya.android.toki.feature.accounts.AccountListScreen
import cn.yingyya.android.toki.feature.add.AddAccountScreen
import cn.yingyya.android.toki.feature.security.SecuritySettings
import cn.yingyya.android.toki.feature.settings.BackupImportScreen
import cn.yingyya.android.toki.feature.settings.SettingsScreen
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack

@Composable
fun AppNavigationHost(
    appLockManager: AppLockManager,
    pendingBackupUri: String? = null,
    onPendingBackupUriConsumed: () -> Unit = {},
    pendingOtpAuthUri: String? = null,
    onPendingOtpAuthUriConsumed: () -> Unit = {},
    onInitialContentReady: () -> Unit = {},
) {
    val backStack = rememberNavBackStack(AppRoute.Home)
    val navigator = remember { Navigator(backStack) }
    val currentOnPendingBackupUriConsumed by rememberUpdatedState(
        onPendingBackupUriConsumed,
    )
    val currentOnPendingOtpAuthUriConsumed by rememberUpdatedState(
        onPendingOtpAuthUriConsumed,
    )

    LaunchedEffect(pendingBackupUri) {
        val uri = pendingBackupUri ?: return@LaunchedEffect
        navigator.navigateReplacing(
            navKey = AppRoute.ImportBackup(uri),
            replace = { route -> route is AppRoute.ImportBackup },
        )
        currentOnPendingBackupUriConsumed()
    }

    LaunchedEffect(pendingOtpAuthUri) {
        if (pendingOtpAuthUri == null) return@LaunchedEffect
        navigator.navigateReplacing(
            navKey = AppRoute.Add,
            replace = { route -> route is AppRoute.Add },
        )
    }

    CompositionLocalProvider(LocalNavigator provides navigator) {
        SecuritySettings(
            appLockManager = appLockManager,
            onInitialContentReady = onInitialContentReady,
        ) { settings ->
            NavDisplay(
                backStack = backStack,
                onBack = navigator::back
            ) {
                entry<AppRoute.Home> {
                    AccountListScreen(settings = settings)
                }

                entry<AppRoute.Setting> {
                    SettingsScreen(onBack = navigator::back)
                }

                entry<AppRoute.ImportBackup> { route ->
                    BackupImportScreen(
                        backupUri = route.uri,
                        onBack = navigator::back,
                        onImportCompleted = {
                            navigator.navigateReplacing(AppRoute.Home)
                        },
                    )
                }

                entry<AppRoute.Add> {
                    AddAccountScreen(
                        otpauthUri = pendingOtpAuthUri,
                        onOtpauthUriConsumed = currentOnPendingOtpAuthUriConsumed,
                        onBack = navigator::back,
                    )
                }

                entry<AppRoute.About> {
                    AboutScreen(
                        onBack = navigator::back,
                        onOpenThirdPartyLicenses = {
                            navigator.navigate(AppRoute.ThirdPartyLicenses)
                        },
                    )
                }

                entry<AppRoute.ThirdPartyLicenses> {
                    ThirdPartyLicensesScreen(onBack = navigator::back)
                }
            }
        }
    }
}
