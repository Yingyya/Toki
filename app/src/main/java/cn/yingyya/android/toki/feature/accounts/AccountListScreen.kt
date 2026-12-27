package cn.yingyya.android.toki.feature.accounts

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.yingyya.android.toki.R
import cn.yingyya.android.toki.core.ui.CollectEvent
import cn.yingyya.android.toki.core.ui.navigation.AppRoute
import cn.yingyya.android.toki.core.ui.navigation.LocalNavigator
import cn.yingyya.android.toki.data.accounts.AccountId
import cn.yingyya.android.toki.data.settings.TokiSettings
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AccountListScreen(
    viewModel: AccountListViewModel = hiltViewModel(),
    settings: TokiSettings,
) {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val scrollBehavior = MiuixScrollBehavior()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle(
        initialValue = AccountListUiState(),
    )
    val nowMillis by viewModel.nowMillis.collectAsStateWithLifecycle()
    var deleteTarget by remember { mutableStateOf<AccountListItemUiState?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    viewModel.CollectEvent {
        when (it) {
            is AccountListEvent.ShowError ->
                Toast.makeText(
                    context,
                    resources.getString(it.messageRes),
                    Toast.LENGTH_SHORT,
                ).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.app_name),
                scrollBehavior = scrollBehavior,
                actions = {
                    IconButton(onClick = {
                        navigator.navigate(AppRoute.Setting)
                    }) {
                        Icon(
                            rememberSymbolPainter(MiuixIcons.Symbol.Settings),
                            contentDescription = stringResource(R.string.settings_title),
                        )
                    }
                    IconButton(onClick = {
                        navigator.navigate(AppRoute.Add)
                    }) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Add),
                            contentDescription = stringResource(R.string.add_account_title),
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
                .padding(top = 5.dp)
        ) {
            AccountListBody(
                uiState = uiState,
                settings = settings,
                nowMillis = nowMillis,
                onAddClick = {
                    navigator.navigate(AppRoute.Add)
                },
                onAccountLongPress = { item ->
                    deleteTarget = item
                    showDeleteDialog = true
                },
                onRetryCode = viewModel::retryCode,
                onRetryLoad = viewModel::retryLoad,
            )

            DeleteAccountDialog(
                show = showDeleteDialog,
                issuer = deleteTarget?.issuer.orEmpty(),
                accountName = deleteTarget?.accountName.orEmpty(),
                onDismissRequest = {
                    showDeleteDialog = false
                },
                onConfirmRequest = {
                    val target = deleteTarget
                    showDeleteDialog = false
                    if (target != null) {
                        viewModel.deleteAccount(target.id)
                    }
                }
            )
        }
    }
}

/**
 * 根据账号列表状态展示加载中、账户卡片或空态。
 *
 * 数据库首次返回前 [AccountListUiState.isLoading] 为 `true`，此时必须优先显示
 * 加载指示器，不能把尚未加载完成的空列表误判成“没有账户”。
 */
@Composable
internal fun AccountListBody(
    uiState: AccountListUiState,
    settings: TokiSettings,
    nowMillis: Long,
    modifier: Modifier = Modifier,
    onAddClick: () -> Unit,
    onAccountLongPress: (AccountListItemUiState) -> Unit,
    onRetryCode: (AccountId) -> Unit,
    onRetryLoad: () -> Unit = {},
) {
    when {
        uiState.isLoading -> AccountsLoading(modifier = modifier)
        uiState.errorMessageRes != null -> AccountsLoadError(
            messageRes = uiState.errorMessageRes,
            onRetryClick = onRetryLoad,
            modifier = modifier,
        )
        uiState.accounts.isNotEmpty() -> {
            LazyColumn(modifier = modifier.fillMaxSize()) {
                items(
                    items = uiState.accounts,
                    key = { it.id.value }
                ) { item ->
                    OTPCard(
                        item = item,
                        nowMillis = nowMillis,
                        hideCodes = settings.hideCodes,
                        onLongPress = {
                            onAccountLongPress(item)
                        },
                        onRetryCode = {
                            onRetryCode(item.id)
                        }
                    )
                }
            }
        }

        else -> EmptyAccounts(
            onAddClick = onAddClick,
            modifier = modifier
        )
    }
}

@Composable
private fun AccountsLoadError(
    @StringRes messageRes: Int,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(messageRes),
            style = MiuixTheme.textStyles.title2,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onRetryClick) {
            Text(stringResource(R.string.common_retry))
        }
    }
}

@Composable
private fun AccountsLoading(
    modifier: Modifier = Modifier,
) {
    val loadingDescription = stringResource(
        R.string.accounts_loading_content_description,
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                contentDescription = loadingDescription
            },
        contentAlignment = Alignment.Center
    ) {
        InfiniteProgressIndicator()
    }
}

@Composable
private fun EmptyAccounts(
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.accounts_empty_title),
            style = MiuixTheme.textStyles.title2
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.accounts_empty_summary),
            style = MiuixTheme.textStyles.body2
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onAddClick
        ) {
            Text(stringResource(R.string.accounts_add_button))
        }
    }
}
