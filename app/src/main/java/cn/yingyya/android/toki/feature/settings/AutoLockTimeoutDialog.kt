package cn.yingyya.android.toki.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.delete
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cn.yingyya.android.toki.R
import cn.yingyya.android.toki.core.security.AppLockTimeout
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.overlay.OverlayDialog

@Composable
fun AutoLockTimeoutDialog(
    show: Boolean,
    state: TextFieldState,
    onDismissRequest: () -> Unit,
    onConfirmRequest: (Int) -> Unit,
) {
    val inputTransformation = remember {
        InputTransformation {
            val text = asCharSequence()
            for (index in text.length - 1 downTo 0) {
                if (!text[index].isDigit()) {
                    delete(index, index + 1)
                }
            }
            val seconds = asCharSequence().toString().toIntOrNull()
            if (seconds != null && seconds > AppLockTimeout.MAX_SECONDS) {
                revertAllChanges()
            }
        }.maxLengthReject(AppLockTimeout.MAX_SECONDS.toString().length)
    }
    val seconds = state.text.toString().toIntOrNull()
    val canConfirm = seconds != null && seconds in AppLockTimeout.MIN_SECONDS..AppLockTimeout.MAX_SECONDS

    OverlayDialog(
        show = show,
        title = stringResource(R.string.auto_lock_timeout_title),
        summary = stringResource(
            R.string.auto_lock_timeout_dialog_summary,
            AppLockTimeout.MIN_SECONDS,
            AppLockTimeout.MAX_SECONDS,
        ),
        onDismissRequest = onDismissRequest,
        content = {
            TextField(
                state = state,
                modifier = Modifier.padding(bottom = 16.dp),
                label = stringResource(R.string.auto_lock_timeout_seconds_label),
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                inputTransformation = inputTransformation,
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
                        if (seconds != null) {
                            onConfirmRequest(AppLockTimeout.coerce(seconds))
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = canConfirm,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        },
    )
}
