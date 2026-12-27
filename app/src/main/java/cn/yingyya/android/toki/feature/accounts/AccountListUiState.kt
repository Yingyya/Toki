package cn.yingyya.android.toki.feature.accounts

import androidx.annotation.StringRes
import cn.yingyya.android.toki.data.accounts.AccountId

/**
 * 账号卡片中验证码区域的可展示状态。
 */
sealed interface AccountCodeUiState {
    /**
     * 验证码已生成，可以展示或按隐藏设置遮蔽。
     *
     * @property code 当前时间步长内的验证码。
     */
    data class Available(val code: String) : AccountCodeUiState

    /**
     * 当前时间步长内无法生成验证码。
     *
     * 此状态不会携带占位验证码，界面应展示明确的错误提示。
     *
     * @property messageRes 供卡片展示的错误提示资源。
     */
    data class Unavailable(@StringRes val messageRes: Int) : AccountCodeUiState
}

data class AccountListItemUiState(
    val id: AccountId,
    val issuer: String,
    val accountName: String,
    val periodSeconds: Int,
    val digits: Int,
    val codeState: AccountCodeUiState,
)

data class AccountListUiState(
    val accounts: List<AccountListItemUiState> = emptyList(),
    val isLoading: Boolean = true,
    @StringRes val errorMessageRes: Int? = null,
)
