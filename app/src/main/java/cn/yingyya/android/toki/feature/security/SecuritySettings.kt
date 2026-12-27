package cn.yingyya.android.toki.feature.security

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.yingyya.android.toki.core.security.AppLockManager
import cn.yingyya.android.toki.data.settings.TokiSettings
import top.yukonga.miuix.kmp.basic.Scaffold

@Composable
fun SecuritySettings(
    appLockManager: AppLockManager,
    onInitialContentReady: () -> Unit = {},
    viewModel: SecuritySettingsViewModel = hiltViewModel(),
    content: @Composable (TokiSettings) -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val locked by viewModel.locked.collectAsStateWithLifecycle()
    val secretProtectionUnlocked by
        viewModel.secretProtectionUnlocked.collectAsStateWithLifecycle()
    val keyRecoveryRequired = viewModel.keyRecoveryRequired
    val appDataResetState by
        viewModel.appDataResetState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val activity = lifecycleOwner as? ComponentActivity
    val currentSettings = settings

    if (currentSettings == null) {
        Scaffold { }
        return
    }

    LaunchedEffect(Unit) {
        onInitialContentReady()
    }

    DisposableEffect(
        lifecycleOwner,
        currentSettings.allowScreenshots,
        activity,
    ) {
        activity?.let { currentActivity ->
            if (currentSettings.allowScreenshots) {
                currentActivity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                currentActivity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        onDispose { }
    }

    if (
        keyRecoveryRequired ||
        !secretProtectionUnlocked ||
        (currentSettings.requireUnlock && locked)
    ) {
        AppLockScreen(
            appLockManager = appLockManager,
            onUnlocked = viewModel::unlock,
            onResetAppData = viewModel::resetAppData,
            resetInProgress = appDataResetState == AppDataResetState.InProgress,
            resetFailed = appDataResetState == AppDataResetState.Failed,
        )
    } else {
        content(currentSettings)
    }
}
