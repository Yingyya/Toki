package cn.yingyya.android.toki.feature.add

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import cn.yingyya.android.toki.R
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog

@Composable
fun DuplicateAccountDialog(
    show: Boolean,
    onContinueRequest: () -> Unit,
) {
    OverlayDialog(
        show = show,
        title = stringResource(R.string.account_already_exists),
        summary = stringResource(R.string.add_account_duplicate_summary),
        onDismissRequest = null,
        content = {
            TextButton(
                text = stringResource(R.string.add_account_duplicate_continue),
                onClick = onContinueRequest,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.textButtonColorsPrimary(),
            )
        },
    )
}
