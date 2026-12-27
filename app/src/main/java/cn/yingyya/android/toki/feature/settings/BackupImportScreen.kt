package cn.yingyya.android.toki.feature.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.yingyya.android.toki.R
import cn.yingyya.android.toki.core.ui.CollectEvent
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val MAX_PASSWORD_LENGTH = 256

/**
 * 展示从外部应用打开的 `.toki` 备份文件导入流程。
 *
 * 页面直接提供备份密码输入表单，导入期间显示不可误关闭的进度对话框并禁用
 * 表单。成功后通过 [onImportCompleted] 返回账号列表；返回时调用 [onBack]。
 *
 * @param backupUri 外部应用通过 `ACTION_VIEW` 传入的备份文件 URI 字符串。
 * @param onBack 关闭导入页面并返回上一页面的回调。
 * @param onImportCompleted 备份验证并恢复成功后的导航回调。
 * @param viewModel 管理密码重试、导入状态和一次性事件的 ViewModel。
 */
@Suppress("DEPRECATION")
@Composable
fun BackupImportScreen(
    backupUri: String,
    onBack: () -> Unit,
    onImportCompleted: () -> Unit,
    viewModel: BackupImportViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollBehavior = MiuixScrollBehavior()
    val focusManager = LocalFocusManager.current
    val passwordTransformation = remember { PasswordVisualTransformation() }
    var password by remember { mutableStateOf("") }

    fun submitPassword() {
        if (uiState.isImporting || password.isEmpty()) {
            return
        }
        val enteredPassword = password.toCharArray()
        password = ""
        focusManager.clearFocus()
        viewModel.importBackup(backupUri, enteredPassword)
    }

    viewModel.CollectEvent { event ->
        when (event) {
            is BackupImportEvent.ShowMessage -> {
                Toast.makeText(
                    context,
                    resources.getString(event.messageRes),
                    Toast.LENGTH_LONG,
                ).show()
            }

            is BackupImportEvent.ImportCompleted -> {
                Toast.makeText(
                    context,
                    resources.getString(
                        R.string.backup_restored_accounts,
                        event.accountCount,
                    ),
                    Toast.LENGTH_LONG,
                ).show()
                onImportCompleted()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.open_toki_backup),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (!uiState.isImporting) {
                                onBack()
                            }
                        },
                    ) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Back),
                            contentDescription = stringResource(R.string.common_back),
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .padding(paddingValues),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.backup_external_file_title),
                            style = MiuixTheme.textStyles.title3,
                        )
                        Text(
                            text = stringResource(R.string.backup_external_file_summary),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.backup_import_password_title),
                            style = MiuixTheme.textStyles.title3,
                        )
                        Text(
                            text = stringResource(R.string.backup_import_password_description),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                        TextField(
                            value = password,
                            onValueChange = { value ->
                                if (value.length <= MAX_PASSWORD_LENGTH) {
                                    password = value
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp),
                            label = stringResource(R.string.password_label),
                            singleLine = true,
                            enabled = !uiState.isImporting,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { submitPassword() },
                            ),
                            visualTransformation = passwordTransformation,
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = ::submitPassword,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            enabled = !uiState.isImporting && password.isNotEmpty(),
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            Text(stringResource(R.string.common_import))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            BackupProgressDialog(
                operation = if (uiState.isImporting) {
                    BackupOperation.Import
                } else {
                    null
                },
            )
        }
    }
}
