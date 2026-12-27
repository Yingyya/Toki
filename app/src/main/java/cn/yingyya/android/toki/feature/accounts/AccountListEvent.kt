package cn.yingyya.android.toki.feature.accounts

import androidx.annotation.StringRes

sealed interface AccountListEvent {
    data class ShowError(@StringRes val messageRes: Int) : AccountListEvent
}
