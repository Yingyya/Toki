package cn.yingyya.android.toki.feature.security

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import cn.yingyya.android.toki.R
import cn.yingyya.android.toki.core.security.AppLockAuthenticationResult
import cn.yingyya.android.toki.core.security.AppLockManager
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

private enum class UnlockFeedback {
    None,
    Cancelled,
    Failed,
    CredentialsUnavailable,
    ResetFailed,
}

@Composable
fun AppLockScreen(
    appLockManager: AppLockManager,
    autoTriggerOnStart: Boolean = true,
    onUnlocked: () -> Unit,
    onResetAppData: () -> Unit,
    resetInProgress: Boolean = false,
    resetFailed: Boolean = false,
) {
    val context = LocalContext.current
    val currentOnUnlocked by rememberUpdatedState(onUnlocked)
    var authenticating by remember { mutableStateOf(false) }
    var feedback by rememberSaveable { mutableStateOf(UnlockFeedback.None) }
    var recoveryRequired by rememberSaveable { mutableStateOf(false) }
    var autoTriggered by rememberSaveable { mutableStateOf(false) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    var canAuthenticate by rememberSaveable {
        mutableStateOf(appLockManager.isSupported())
    }
    var isActive by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        isActive = true
        onDispose { isActive = false }
    }

    fun triggerUnlock() {
        if (authenticating || resetInProgress || !isActive || recoveryRequired) return
        authenticating = true
        feedback = UnlockFeedback.None
        appLockManager.unlockIfNeeded { result ->
            if (!isActive) return@unlockIfNeeded
            authenticating = false
            when (result) {
                AppLockAuthenticationResult.Success -> currentOnUnlocked()
                AppLockAuthenticationResult.Cancelled -> feedback = UnlockFeedback.Cancelled
                AppLockAuthenticationResult.Failed -> feedback = UnlockFeedback.Failed

                AppLockAuthenticationResult.CredentialsUnavailable -> {
                    canAuthenticate = false
                    recoveryRequired = false
                    feedback = UnlockFeedback.CredentialsUnavailable
                }

                AppLockAuthenticationResult.KeyRecoveryRequired -> {
                    recoveryRequired = true
                    feedback = UnlockFeedback.None
                }
            }
        }
    }

    fun openSecuritySettings() {
        if (resetInProgress) return
        try {
            context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
        } catch (_: Exception) {
            feedback = UnlockFeedback.Failed
        }
    }

    fun requestReset() {
        if (!resetInProgress) {
            showResetDialog = true
        }
    }

    LaunchedEffect(autoTriggerOnStart) {
        if (autoTriggerOnStart && !autoTriggered) {
            autoTriggered = true
            triggerUnlock()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canAuthenticate = appLockManager.isSupported()
        if (
            canAuthenticate &&
            feedback == UnlockFeedback.CredentialsUnavailable &&
            !recoveryRequired
        ) {
            triggerUnlock()
        }
    }

    val title = if (recoveryRequired) {
        stringResource(R.string.app_lock_recovery_required_title)
    } else {
        stringResource(R.string.app_lock_locked_title)
    }
    val summary = if (recoveryRequired) {
        stringResource(R.string.app_lock_recovery_required_summary)
    } else {
        stringResource(R.string.app_lock_locked_summary)
    }
    val displayedFeedback = when {
        resetInProgress -> UnlockFeedback.None
        resetFailed -> UnlockFeedback.ResetFailed
        else -> feedback
    }

    Scaffold { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 28.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MiuixTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                    ) {
                        Image(
                            painter = painterResource(R.mipmap.ic_launcher_foreground),
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = 1.5f
                                    scaleY = 1.5f
                                },
                        )
                    }

                    Spacer(Modifier.height(20.dp))

                    Text(
                        text = stringResource(R.string.app_name),
                        style = MiuixTheme.textStyles.title2,
                        color = MiuixTheme.colorScheme.primary,
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = title,
                        style = MiuixTheme.textStyles.title1,
                        color = MiuixTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = summary,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        textAlign = TextAlign.Center,
                    )

                    // 固定最小高度，避免错误内容出现时整张卡片上下跳动
                    Box(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .heightIn(min = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedContent(
                            targetState = displayedFeedback,
                            label = "UnlockFeedback",
                        ) { state ->
                            when (state) {
                                UnlockFeedback.None -> Unit
                                UnlockFeedback.Cancelled -> Text(
                                    text = stringResource(R.string.app_lock_cancelled),
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    textAlign = TextAlign.Center,
                                )

                                UnlockFeedback.Failed -> Text(
                                    text = stringResource(R.string.app_lock_failed),
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.error,
                                    textAlign = TextAlign.Center,
                                )

                                UnlockFeedback.CredentialsUnavailable -> Text(
                                    text = stringResource(
                                        R.string.app_lock_credentials_unavailable,
                                    ),
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    textAlign = TextAlign.Center,
                                )

                                UnlockFeedback.ResetFailed -> Text(
                                    text = stringResource(R.string.app_lock_reset_failed),
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.error,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(24.dp))

                    when {
                        recoveryRequired -> {
                            Button(
                                onClick = ::requestReset,
                                enabled = !resetInProgress,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                            ) {
                                if (resetInProgress) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(stringResource(R.string.app_lock_resetting))
                                } else {
                                    Text(stringResource(R.string.app_lock_erase_data))
                                }
                            }
                        }

                        feedback == UnlockFeedback.CredentialsUnavailable -> {
                            Button(
                                onClick = ::openSecuritySettings,
                                enabled = !resetInProgress,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                            ) {
                                Text(
                                    stringResource(
                                        R.string.app_lock_open_security_settings,
                                    ),
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            TextButton(
                                text = stringResource(R.string.app_lock_erase_data),
                                onClick = ::requestReset,
                                enabled = !resetInProgress,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        else -> {
                            Button(
                                onClick = ::triggerUnlock,
                                enabled = !authenticating && !resetInProgress,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                            ) {
                                if (authenticating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(stringResource(R.string.app_lock_verifying))
                                } else {
                                    Text(stringResource(R.string.app_lock_unlock))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    ResetAppDataDialog(
        show = showResetDialog,
        onDismissRequest = {
            showResetDialog = false
        },
        onConfirmRequest = {
            showResetDialog = false
            onResetAppData()
        },
    )
}

@Composable
private fun ResetAppDataDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    onConfirmRequest: () -> Unit,
) {
    OverlayDialog(
        show = show,
        title = stringResource(R.string.app_lock_reset_dialog_title),
        summary = stringResource(R.string.app_lock_reset_dialog_summary),
        onDismissRequest = onDismissRequest,
        content = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(
                    text = stringResource(R.string.common_cancel),
                    onClick = onDismissRequest,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(20.dp))
                TextButton(
                    text = stringResource(R.string.app_lock_reset_confirm),
                    onClick = onConfirmRequest,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        },
    )
}
