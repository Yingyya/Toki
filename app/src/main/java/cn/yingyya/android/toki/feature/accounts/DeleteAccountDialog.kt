package cn.yingyya.android.toki.feature.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cn.yingyya.android.toki.R
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog

@Composable
fun DeleteAccountDialog(
    show: Boolean,
    issuer: String,
    accountName: String,
    onDismissRequest: () -> Unit,
    onConfirmRequest: () -> Unit,
) {
    val accountLabel = listOf(issuer, accountName)
        .map(String::trim)
        .filter(String::isNotEmpty)
        .joinToString(stringResource(R.string.label_separator))
    val summary = if (accountLabel.isEmpty()) {
        stringResource(R.string.account_delete_message)
    } else {
        stringResource(
            R.string.account_delete_message_named,
            accountLabel,
        )
    }

    OverlayDialog(
        show = show,
        title = stringResource(R.string.account_delete_title),
        summary = summary,
        onDismissRequest = onDismissRequest,
        content = {
            Row(horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(
                    text = stringResource(R.string.common_cancel),
                    onClick = onDismissRequest,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(20.dp))
                TextButton(
                    text = stringResource(R.string.common_delete),
                    onClick = onConfirmRequest,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary()
                )
            }
        }
    )
}
