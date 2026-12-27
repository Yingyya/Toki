package cn.yingyya.android.toki.feature.add

import androidx.annotation.StringRes

sealed interface AddAccountEvent {
    data class ShowToast(@StringRes val messageRes: Int) : AddAccountEvent
    data object Finish : AddAccountEvent
}
