package cn.yingyya.android.toki.feature.settings

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.yingyya.android.toki.R
import cn.yingyya.android.toki.core.backup.BackupFormat
import cn.yingyya.android.toki.core.ui.CollectEvent
import cn.yingyya.android.toki.core.ui.navigation.AppRoute
import cn.yingyya.android.toki.core.ui.navigation.LocalNavigator
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel(), onBack: () -> Unit) {
    val ctx = LocalContext.current
    val resources = LocalResources.current
    val navigator = LocalNavigator.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val canEnableAppLock by viewModel.canEnableAppLock.collectAsStateWithLifecycle()
    val backupOperation by viewModel.backupOperation.collectAsStateWithLifecycle()
    val backupInProgress = backupOperation != null
    val autoLockTimeoutState = rememberTextFieldState()
    var pendingImportUri by rememberSaveable { mutableStateOf<String?>(null) }
    var showExportPasswordDialog by rememberSaveable { mutableStateOf(false) }
    var showImportPasswordDialog by rememberSaveable { mutableStateOf(false) }
    var showAutoLockTimeoutDialog by rememberSaveable { mutableStateOf(false) }
    val autoLockTimeoutEnabled = settings.requireUnlock && canEnableAppLock
    val scrollBehavior = MiuixScrollBehavior()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshAppLockSupport()
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(BackupFormat.MIME_TYPE),
    ) { uri ->
        if (uri != null) {
            viewModel.exportPendingBackup(uri)
        } else {
            viewModel.cancelPendingBackupExport()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            pendingImportUri = uri.toString()
            showImportPasswordDialog = true
        } else {
            pendingImportUri = null
            showImportPasswordDialog = false
        }
    }

    viewModel.CollectEvent { event ->
        when (event) {
            is SettingsEvent.ShowMessage -> {
                val message = if (event.formatArgs.isEmpty()) {
                    resources.getString(event.messageRes)
                } else {
                    resources.getString(
                        event.messageRes,
                        *event.formatArgs.toTypedArray(),
                    )
                }
                Toast.makeText(ctx, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.settings_title),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            rememberSymbolPainter(MiuixIcons.Symbol.Back),
                            contentDescription = stringResource(R.string.common_back),
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .padding(paddingValues)
        ) {
            LazyColumn {
                item("security") {
                    PreferenceGroup(R.string.settings_security_group) {
                        SwitchPreference(
                            title = stringResource(R.string.settings_hide_codes_title),
                            summary = stringResource(R.string.settings_hide_codes_summary),
                            checked = settings.hideCodes,
                            onCheckedChange = viewModel::setHideCodes
                        )
                        SwitchPreference(
                            title = stringResource(R.string.settings_allow_screenshots_title),
                            summary = stringResource(R.string.settings_allow_screenshots_summary),
                            checked = settings.allowScreenshots,
                            onCheckedChange = viewModel::setAllowScreenshots
                        )
                        SwitchPreference(
                            title = stringResource(R.string.app_lock_title),
                            summary = when {
                                !canEnableAppLock ->
                                    stringResource(R.string.app_lock_unavailable_summary)

                                !settings.requireUnlock ->
                                    stringResource(R.string.app_lock_disabled_summary)

                                settings.autoLockTimeoutSeconds == 0 ->
                                    stringResource(R.string.app_lock_immediate_summary)

                                else -> pluralStringResource(
                                    R.plurals.app_lock_delayed_summary,
                                    settings.autoLockTimeoutSeconds,
                                    settings.autoLockTimeoutSeconds,
                                )
                            },
                            checked = settings.requireUnlock && canEnableAppLock,
                            enabled = canEnableAppLock,
                            onCheckedChange = { value ->
                                if (value) {
                                    viewModel.verifyAppLock { ok ->
                                        if (ok) viewModel.setRequireUnlock(true)
                                    }
                                } else {
                                    viewModel.setRequireUnlock(false)
                                }
                            }
                        )
                        ArrowPreference(
                            title = stringResource(R.string.auto_lock_timeout_title),
                            summary = stringResource(R.string.auto_lock_timeout_summary),
                            enabled = autoLockTimeoutEnabled,
                            endActions = {
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.auto_lock_timeout_value,
                                        settings.autoLockTimeoutSeconds,
                                        settings.autoLockTimeoutSeconds,
                                    ),
                                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                                    color = if (autoLockTimeoutEnabled) {
                                        MiuixTheme.colorScheme.onSurfaceVariantActions
                                    } else {
                                        MiuixTheme.colorScheme.disabledOnSecondaryVariant
                                    },
                                )
                            },
                            onClick = {
                                autoLockTimeoutState.setTextAndPlaceCursorAtEnd(
                                    settings.autoLockTimeoutSeconds.toString()
                                )
                                showAutoLockTimeoutDialog = true
                            },
                        )
                        AutoLockTimeoutDialog(
                            show = showAutoLockTimeoutDialog,
                            state = autoLockTimeoutState,
                            onDismissRequest = {
                                showAutoLockTimeoutDialog = false
                            },
                            onConfirmRequest = { seconds ->
                                showAutoLockTimeoutDialog = false
                                viewModel.setAutoLockTimeoutSeconds(seconds)
                            },
                        )
                    }
                }

                item("backup") {
                    PreferenceGroup(R.string.settings_backup_group) {
                        ArrowPreference(
                            title = stringResource(R.string.backup_export_title),
                            summary = if (backupInProgress) {
                                stringResource(R.string.backup_processing_summary)
                            } else {
                                stringResource(R.string.backup_export_summary)
                            },
                            enabled = !backupInProgress,
                            onClick = {
                                if (!backupInProgress) {
                                    showExportPasswordDialog = true
                                }
                            }
                        )
                        BackupPasswordDialog(
                            show = showExportPasswordDialog,
                            title = stringResource(R.string.backup_export_password_title),
                            summary = pluralStringResource(
                                R.plurals.backup_export_password_summary,
                                BackupPasswordPolicy.MIN_LENGTH,
                                BackupPasswordPolicy.MIN_LENGTH,
                            ),
                            confirmText = stringResource(R.string.common_export),
                            requireConfirmation = true,
                            onDismissRequest = {
                                showExportPasswordDialog = false
                            },
                            onConfirmRequest = { password ->
                                showExportPasswordDialog = false
                                if (viewModel.prepareBackupExport(password)) {
                                    runCatching {
                                        exportLauncher.launch(createBackupFileName())
                                    }.onFailure {
                                        viewModel.cancelPendingBackupExport()
                                    }
                                } else {
                                    password.fill('\u0000')
                                }
                            }
                        )

                        ArrowPreference(
                            title = stringResource(R.string.backup_import_title),
                            summary = if (backupInProgress) {
                                stringResource(R.string.backup_processing_summary)
                            } else {
                                stringResource(R.string.backup_import_summary)
                            },
                            enabled = !backupInProgress,
                            onClick = {
                                if (!backupInProgress) {
                                    importLauncher.launch(
                                        arrayOf(
                                            BackupFormat.MIME_TYPE,
                                            BackupFormat.GENERIC_MIME_TYPE,
                                        ),
                                    )
                                }
                            }
                        )
                        BackupPasswordDialog(
                            show = showImportPasswordDialog,
                            title = stringResource(R.string.backup_import_password_title),
                            summary = stringResource(R.string.backup_import_password_summary),
                            confirmText = stringResource(R.string.common_import),
                            requireConfirmation = false,
                            onDismissRequest = {
                                showImportPasswordDialog = false
                                pendingImportUri = null
                            },
                            onConfirmRequest = { password ->
                                showImportPasswordDialog = false
                                pendingImportUri
                                    ?.let(Uri::parse)
                                    ?.let { uri -> viewModel.importBackup(uri, password) }
                                    ?: password.fill('\u0000')
                                pendingImportUri = null
                            }
                        )
                    }
                }

                // 关于
                item("other") {
                    PreferenceGroup(R.string.settings_other_group) {
                        ArrowPreference(stringResource(R.string.about_title), onClick = {
                            navigator.navigate(AppRoute.About)
                        })
                    }
                }
            }

            BackupProgressDialog(operation = backupOperation)
        }
    }
}

private fun createBackupFileName(): String {
    val timestamp = LocalDateTime.now().format(
        DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
    )
    return "toki-backup-$timestamp${BackupFormat.FILE_EXTENSION}"
}

@Composable
private fun PreferenceGroup(
    @StringRes titleRes: Int? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (titleRes != null) {
        SmallTitle(text = stringResource(titleRes))
    }
    Card(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp),
    ) {
        content()
    }
}

