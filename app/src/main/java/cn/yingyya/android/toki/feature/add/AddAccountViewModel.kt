package cn.yingyya.android.toki.feature.add

import androidx.annotation.StringRes
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import cn.yingyya.android.toki.R
import cn.yingyya.android.toki.core.otp.HmacAlgorithm
import cn.yingyya.android.toki.core.otp.InvalidOTPAuthException
import cn.yingyya.android.toki.core.otp.OTPAuthUri
import cn.yingyya.android.toki.core.otp.OTPParser
import cn.yingyya.android.toki.core.ui.BaseEventViewModel
import cn.yingyya.android.toki.data.accounts.AccountRepository
import cn.yingyya.android.toki.data.accounts.DuplicateAccountException
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

data class ExternalOtpAuthPreview(
    val issuer: String,
    val accountName: String,
    val algorithm: HmacAlgorithm,
    val digits: Int,
    val period: Int,
)

@HiltViewModel
class AddAccountViewModel @Inject constructor(
    private val repository: AccountRepository
) : BaseEventViewModel<AddAccountEvent>() {
    val serviceName = TextFieldState()
    val accountName = TextFieldState()
    val secret = TextFieldState()
    var selectedAlgorithmIndex by mutableIntStateOf(0)
    var digits by mutableIntStateOf(6)
    var selectedPeriodIndex by mutableIntStateOf(DefaultPeriodIndex)
    private var pendingExternalOtpAuth: OTPAuthUri? = null
    private val _externalOtpAuthPreview =
        MutableStateFlow<ExternalOtpAuthPreview?>(null)
    val externalOtpAuthPreview: StateFlow<ExternalOtpAuthPreview?> =
        _externalOtpAuthPreview.asStateFlow()

    val canSubmit by derivedStateOf {
        serviceName.text.isNotBlank() &&
                accountName.text.isNotBlank() &&
                secret.text.count { it.isSecretContent() } >= MIN_SECRET_LENGTH
    }

    fun addManualAccount() {
        viewModelScope.launch {
            val result = addAccount(
                issuer = serviceName.text.toString().trim(),
                accountName = accountName.text.toString().trim(),
                secretBase32 = secret.text.toString(),
                algorithm = HmacAlgorithmEntries[selectedAlgorithmIndex],
                digits = digits,
                period = PeriodOptions[selectedPeriodIndex].toInt(),
            )

            when (result) {
                AddAccountResult.Added -> {
                    serviceName.clearText()
                    accountName.clearText()
                    secret.clearText()
                    selectedAlgorithmIndex = 0
                    digits = 6
                    selectedPeriodIndex = DefaultPeriodIndex
                }

                AddAccountResult.Duplicate -> {
                    sendEvent(AddAccountEvent.ShowToast(R.string.account_already_exists))
                }

                AddAccountResult.Failed -> Unit
            }
        }
    }

    /**
     * 解析二维码中的 otpauth URI 并添加账号。
     *
     * 仅在账号成功写入后发送完成事件，并通过 [onResult] 区分成功、重复和失败，
     * 让扫码界面决定是继续扫描还是先展示重复账号提示。
     *
     * @param uri 二维码中包含的 otpauth URI。
     * @param onResult 处理完成后的结果。
     */
    fun addQRCodeAccount(
        uri: String,
        onResult: (QRCodeAddResult) -> Unit = {},
    ) {
        addOtpAuthUriInternal(
            uri = uri,
            invalidUriRes = R.string.add_account_invalid_qr_content,
            parseFailureRes = R.string.add_account_qr_parse_failed,
        ) { result ->
            onResult(
                when (result) {
                    AddAccountResult.Added -> QRCodeAddResult.Added
                    AddAccountResult.Duplicate -> QRCodeAddResult.Duplicate
                    AddAccountResult.Failed -> QRCodeAddResult.Failed
                }
            )
        }
    }

    /**
     * 解析外部 `otpauth://` 链接并准备账户预览，不写入数据库。
     *
     * 解析成功后等待用户确认；链接非法或解析失败时直接显示错误并保持无待确认状态。
     *
     * @param uri 由外部应用传入的 `otpauth://` URI。
     */
    fun prepareExternalOtpAuthUri(uri: String) {
        cancelExternalOtpAuth()
        val parsed = try {
            OTPParser.parse(uri)
        } catch (_: InvalidOTPAuthException) {
            sendEvent(AddAccountEvent.ShowToast(R.string.add_account_invalid_link))
            return
        } catch (_: Exception) {
            sendEvent(AddAccountEvent.ShowToast(R.string.add_account_link_parse_failed))
            return
        }
        pendingExternalOtpAuth = parsed
        _externalOtpAuthPreview.value = ExternalOtpAuthPreview(
            issuer = parsed.issuer,
            accountName = parsed.accountName,
            algorithm = parsed.algorithm,
            digits = parsed.digits,
            period = parsed.period,
        )
    }

    /**
     * 确认添加用户刚从外部链接预览的账户。
     */
    fun confirmExternalOtpAuth() {
        val parsed = pendingExternalOtpAuth ?: return
        pendingExternalOtpAuth = null
        _externalOtpAuthPreview.value = null
        viewModelScope.launch {
            when (
                addAccount(
                    issuer = parsed.issuer,
                    accountName = parsed.accountName,
                    secretBase32 = parsed.secret,
                    algorithm = parsed.algorithm,
                    digits = parsed.digits,
                    period = parsed.period,
                )
            ) {
                AddAccountResult.Added -> sendEvent(AddAccountEvent.Finish)
                AddAccountResult.Duplicate ->
                    sendEvent(AddAccountEvent.ShowToast(R.string.account_already_exists))

                AddAccountResult.Failed -> Unit
            }
        }
    }

    /**
     * 取消添加外部链接中的账户，并清除内存中的待确认信息。
     */
    fun cancelExternalOtpAuth() {
        pendingExternalOtpAuth = null
        _externalOtpAuthPreview.value = null
    }

    private fun addOtpAuthUriInternal(
        uri: String,
        @StringRes invalidUriRes: Int,
        @StringRes parseFailureRes: Int,
        onResult: (AddAccountResult) -> Unit,
    ) {
        viewModelScope.launch {
            val result = try {
                val parsed = OTPParser.parse(uri)

                addAccount(
                    issuer = parsed.issuer,
                    accountName = parsed.accountName,
                    secretBase32 = parsed.secret,
                    algorithm = parsed.algorithm,
                    digits = parsed.digits,
                    period = parsed.period,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: InvalidOTPAuthException) {
                sendEvent(AddAccountEvent.ShowToast(invalidUriRes))
                AddAccountResult.Failed
            } catch (_: Exception) {
                sendEvent(AddAccountEvent.ShowToast(parseFailureRes))
                AddAccountResult.Failed
            }
            if (result == AddAccountResult.Added) {
                sendEvent(AddAccountEvent.Finish)
            }
            onResult(result)
        }
    }

    private suspend fun addAccount(
        issuer: String,
        accountName: String,
        secretBase32: String,
        algorithm: HmacAlgorithm,
        digits: Int,
        period: Int,
    ): AddAccountResult {
        return try {
            repository.addAccount(
                issuer = issuer,
                accountName = accountName,
                secretBase32 = secretBase32,
                algorithm = algorithm,
                digits = digits,
                period = period,
            )

            sendEvent(AddAccountEvent.ShowToast(R.string.add_account_success))
            AddAccountResult.Added

        } catch (e: CancellationException) {
            throw e
        } catch (_: DuplicateAccountException) {
            AddAccountResult.Duplicate
        } catch (_: InvalidOTPAuthException) {
            sendEvent(AddAccountEvent.ShowToast(R.string.add_account_invalid_otp))
            AddAccountResult.Failed
        } catch (_: Exception) {
            sendEvent(AddAccountEvent.ShowToast(R.string.add_account_failed))
            AddAccountResult.Failed
        }
    }

    private fun Char.isSecretContent(): Boolean =
        !isWhitespace() && this != '-' && this != '='

    companion object {
        const val MIN_SECRET_LENGTH = 16
        val HmacAlgorithmEntries = HmacAlgorithm.entries
        val HmacAlgorithmOptions = HmacAlgorithmEntries.map { it.jcaName }
        val PeriodOptions = intArrayOf(10, 15, 30, 45, 60, 90).map(Int::toString)
        val DefaultPeriodIndex = 2
    }
}

private enum class AddAccountResult {
    Added,
    Duplicate,
    Failed,
}
