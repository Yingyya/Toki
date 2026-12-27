package cn.yingyya.android.toki.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import cn.yingyya.android.toki.R
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val MAX_PASSWORD_LENGTH = 256

@Suppress("DEPRECATION")
@Composable
fun BackupPasswordDialog(
    show: Boolean,
    title: String,
    summary: String,
    confirmText: String,
    requireConfirmation: Boolean,
    onDismissRequest: () -> Unit,
    onConfirmRequest: (CharArray) -> Unit,
) {
    var password by remember(show) { mutableStateOf("") }
    var confirmation by remember(show) { mutableStateOf("") }
    val transformation = remember { PasswordVisualTransformation() }
    val passwordError = if (requireConfirmation) {
        BackupPasswordPolicy.validationIssue(password)
    } else {
        null
    }
    val passwordErrorMessage = when (passwordError) {
        BackupPasswordValidationIssue.TooShort -> pluralStringResource(
            R.plurals.backup_password_too_short,
            BackupPasswordPolicy.MIN_LENGTH,
            BackupPasswordPolicy.MIN_LENGTH,
        )

        BackupPasswordValidationIssue.MissingRequiredCharacterTypes ->
            stringResource(R.string.backup_password_requires_letters_and_digits)

        null -> null
    }
    val confirmationMismatch = requireConfirmation &&
        confirmation.isNotEmpty() &&
        confirmation != password
    val canConfirm = BackupPasswordPolicy.canConfirm(
        password = password,
        confirmation = confirmation,
        requireConfirmation = requireConfirmation,
    )

    fun clear() {
        password = ""
        confirmation = ""
    }

    fun dismiss() {
        clear()
        onDismissRequest()
    }

    OverlayDialog(
        show = show,
        title = title,
        summary = summary,
        onDismissRequest = ::dismiss,
        content = {
            TextField(
                value = password,
                onValueChange = { value ->
                    if (value.length <= MAX_PASSWORD_LENGTH) {
                        password = value
                    }
                },
                modifier = Modifier.padding(
                    bottom = when {
                        passwordErrorMessage != null -> 4.dp
                        requireConfirmation -> 12.dp
                        else -> 16.dp
                    },
                ),
                label = stringResource(R.string.password_label),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = if (requireConfirmation) ImeAction.Next else ImeAction.Done,
                ),
                visualTransformation = transformation,
            )
            if (passwordErrorMessage != null) {
                Text(
                    text = passwordErrorMessage,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.error,
                    modifier = Modifier.padding(
                        start = 12.dp,
                        bottom = 12.dp,
                    ),
                )
            }
            if (requireConfirmation) {
                TextField(
                    value = confirmation,
                    onValueChange = { value ->
                        if (value.length <= MAX_PASSWORD_LENGTH) {
                            confirmation = value
                        }
                    },
                    modifier = Modifier.padding(
                        bottom = if (confirmationMismatch) 4.dp else 16.dp,
                    ),
                    label = stringResource(R.string.backup_password_confirm_label),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    visualTransformation = transformation,
                )
                if (confirmationMismatch) {
                    Text(
                        text = stringResource(R.string.backup_password_mismatch),
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.error,
                        modifier = Modifier.padding(
                            start = 12.dp,
                            bottom = 16.dp,
                        ),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(
                    text = stringResource(R.string.common_cancel),
                    onClick = ::dismiss,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(20.dp))
                TextButton(
                    text = confirmText,
                    onClick = {
                        val enteredPassword = password.toCharArray()
                        clear()
                        onConfirmRequest(enteredPassword)
                    },
                    modifier = Modifier.weight(1f),
                    enabled = canConfirm,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    )
}
