package cn.yingyya.android.toki.feature.add

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cn.yingyya.android.toki.R
import cn.yingyya.android.toki.core.ui.CollectEvent
import cn.yingyya.android.toki.core.ui.navigation.LocalNavigator
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.TabRowDefaults
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter

@Composable
fun AddAccountScreen(
    modifier: Modifier = Modifier,
    viewModel: AddAccountViewModel = hiltViewModel(),
    onBack: () -> Unit,
    otpauthUri: String? = null,
    onOtpauthUriConsumed: () -> Unit = {},
) {
    val navigator = LocalNavigator.current
    val addAccountTabs = listOf(
        stringResource(R.string.add_account_tab_manual),
        stringResource(R.string.add_account_tab_qr),
    )
    val pagerState = rememberPagerState { addAccountTabs.size }
    val scope = rememberCoroutineScope()
    val scrollBehavior = MiuixScrollBehavior()
    val context = LocalContext.current
    val resources = LocalResources.current
    val externalOtpAuthPreview by
        viewModel.externalOtpAuthPreview.collectAsStateWithLifecycle()

    viewModel.CollectEvent {
        when (it) {
            is AddAccountEvent.ShowToast -> {
                scope.launch {
                    Toast.makeText(
                        context,
                        resources.getString(it.messageRes),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }

            is AddAccountEvent.Finish -> {
                navigator.back()
            }
        }
    }

    LaunchedEffect(otpauthUri) {
        val uri = otpauthUri ?: return@LaunchedEffect
        viewModel.prepareExternalOtpAuthUri(uri)
        onOtpauthUriConsumed()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = stringResource(R.string.add_account_title),
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Back),
                            contentDescription = stringResource(R.string.common_back),
                        )
                    }
                }
            )
        },
    ) { paddingValues ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .padding(paddingValues),
        ) {
            Column {
                TabRow(
                    tabs = addAccountTabs,
                    selectedTabIndex = pagerState.currentPage,
                    onTabSelected = { index ->
                        if (index != pagerState.currentPage) {
                            scope.launch { pagerState.animateScrollToPage(index) }
                        }
                    },
                    cornerRadius = TabRowDefaults.TabRowCornerRadius * 2,
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .padding(bottom = 8.dp),
                )
                HorizontalPager(
                    state = pagerState,
                    verticalAlignment = Alignment.Top,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) { page ->
                    when (page) {
                        0 -> ManualAddPage(
                            viewModel = viewModel,
                            modifier = Modifier.fillMaxSize(),
                        )

                        else -> QRCodeAddPage(
                            viewModel = viewModel,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            ExternalOtpAuthDialog(
                preview = externalOtpAuthPreview,
                onCancel = viewModel::cancelExternalOtpAuth,
                onConfirm = viewModel::confirmExternalOtpAuth,
            )
        }
    }
}
