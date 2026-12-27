package cn.yingyya.android.toki.feature.settings

import androidx.annotation.StringRes

sealed interface SettingsEvent {
    data class ShowMessage(
        @StringRes val messageRes: Int,
        val formatArgs: List<Any> = emptyList(),
    ) : SettingsEvent
}
