package cn.yingyya.android.toki.feature.add

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.allCaps
import androidx.compose.foundation.text.input.delete
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.then
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cn.yingyya.android.toki.R
import cn.yingyya.android.toki.core.ui.Base32InputTransformation
import cn.yingyya.android.toki.core.ui.StripBlankTransformation
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme


@Composable
fun ManualAddPage(
    viewModel: AddAccountViewModel,
    modifier: Modifier = Modifier,
) {
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }
    var showDigitsDialog by rememberSaveable { mutableStateOf(false) }

    DigitsDialog(
        show = showDigitsDialog,
        initialValue = viewModel.digits,
        onDismissRequest = { showDigitsDialog = false },
        onConfirmRequest = {
            viewModel.digits = it
            showDigitsDialog = false
        },
    )

    LazyColumn(modifier = modifier.fillMaxSize()) {
        item("basic") {
            SmallTitle(stringResource(R.string.add_account_basic_section))
            Column(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextField(
                    state = viewModel.serviceName,
                    label = stringResource(R.string.add_account_service_name_label),
                    inputTransformation = InputTransformation
                        .maxLengthReject(64),
                )
                TextField(
                    state = viewModel.accountName,
                    label = stringResource(R.string.add_account_account_name_label),
                    inputTransformation = InputTransformation
                        .maxLengthReject(256),
                )
                TextField(
                    state = viewModel.secret,
                    label = stringResource(R.string.add_account_secret_label),
                    inputTransformation = InputTransformation
                        .allCaps(LocalLocale.current)
                        .then(StripBlankTransformation)
                        .then(Base32InputTransformation)
                )
            }
        }

        item("advanced") {
            SmallTitle(stringResource(R.string.add_account_advanced_section))
            Card(modifier = Modifier.padding(horizontal = 12.dp)) {
                SwitchPreference(
                    checked = advancedExpanded,
                    onCheckedChange = { advancedExpanded = it },
                    title = stringResource(R.string.add_account_advanced_options_title),
                )

                AnimatedVisibility(
                    visible = advancedExpanded,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Column {
                        OverlayDropdownPreference(
                            title = stringResource(R.string.add_account_hmac_algorithm_title),
                            items = AddAccountViewModel.HmacAlgorithmOptions,
                            selectedIndex = viewModel.selectedAlgorithmIndex,
                            onSelectedIndexChange = { viewModel.selectedAlgorithmIndex = it },
                        )
                        ArrowPreference(
                            title = stringResource(R.string.add_account_digits_title),
                            onClick = {
                                showDigitsDialog = true
                            },
                            endActions = {
                                Text(
                                    text = viewModel.digits.toString(),
                                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                )
                            }
                        )
                        OverlayDropdownPreference(
                            title = stringResource(R.string.add_account_period_title),
                            items = AddAccountViewModel.PeriodOptions,
                            selectedIndex = viewModel.selectedPeriodIndex,
                            onSelectedIndexChange = { viewModel.selectedPeriodIndex = it },
                        )
                    }
                }
            }
        }

        item("actions") {
            Button(
                onClick = viewModel::addManualAccount,
                colors = ButtonDefaults.buttonColorsPrimary(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                enabled = viewModel.canSubmit,
            ) {
                Text(stringResource(R.string.add_account_submit))
            }
        }
    }
}


@Composable
private fun DigitsDialog(
    show: Boolean,
    initialValue: Int,
    onDismissRequest: () -> Unit,
    onConfirmRequest: (Int) -> Unit
) {
    OverlayDialog(
        show = show,
        title = stringResource(R.string.add_account_digits_dialog_title),
        summary = stringResource(R.string.add_account_digits_dialog_summary),
        onDismissRequest = onDismissRequest,
        content = {
            val textState = rememberTextFieldState(
                initialText = initialValue.toString(),
            )
            TextField(
                state = textState,
                modifier = Modifier.padding(bottom = 16.dp),
                lineLimits = TextFieldLineLimits.SingleLine,
                inputTransformation = InputTransformation {
                    val text = asCharSequence()
                    for (i in text.length - 1 downTo 0) {
                        if (!text[i].isDigit()) {
                            delete(i, i + 1)
                        }
                    }

                    val value = asCharSequence().toString().toIntOrNull()

                    if (value != null && value !in 6..8) {
                        revertAllChanges()
                    }
                }.maxLengthReject(1),
            )
            Row(horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(
                    text = stringResource(R.string.common_cancel),
                    onClick = onDismissRequest,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(20.dp))
                TextButton(
                    text = stringResource(R.string.common_confirm),
                    onClick = {
                        val digits = textState.text.toString().toIntOrNull()
                        if (digits != null) {
                            onConfirmRequest(digits)
                        } else {
                            onDismissRequest()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        },
    )
}
