package cn.yingyya.android.toki.core.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import cn.yingyya.android.toki.R
import cn.yingyya.android.toki.core.crypto.SecretCipher
import cn.yingyya.android.toki.core.time.TimeProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 应用锁的统一管理器。
 *
 * 负责维护内存中的锁定会话、应用失去前台焦点后的计时、应用锁配置镜像，
 * 以及使用当前绑定的 [FragmentActivity] 发起系统身份验证。
 *
 * @param context 用于访问系统生物识别能力和获取主线程执行器的应用上下文。
 * @param timeProvider 提供单调递增的时钟时间，用于计算应用失去前台焦点的时长。
 * @param sensitiveMemoryRegistry 在应用离开前台或进入锁定状态时清理敏感内存缓存。
 * @param secretCipher 提供需要用户认证的账号数据密钥解封与清除能力。
 */
@Singleton
class AppLockManager @Inject constructor(
    @ApplicationContext private val context: Context,
    timeProvider: TimeProvider,
    private val sensitiveMemoryRegistry: SensitiveMemoryRegistry,
    private val secretCipher: SecretCipher,
) : AppLockController {
    /**
     * 维护当前锁定状态、离开前台时间和单次离开计时的内存会话
     */
    private val session = AppLockSession(timeProvider::elapsedRealtimeMillis)

    /**
     * 当前绑定并用于展示系统身份验证界面的 Activity
     */
    private var activity: FragmentActivity? = null

    /**
     * 当前是否启用应用锁，由持久化配置同步到内存
     */
    private var requireUnlock = false

    /**
     * 当前生效的自动锁定等待秒数，其值已限制在支持范围内
     */
    private var autoLockTimeoutSeconds = AppLockTimeout.DEFAULT_SECONDS

    /**
     * 应用锁会话的真实锁定状态。
     *
     * 此状态只表示会话是否处于锁定状态；界面是否展示锁定内容还应结合
     * 应用锁配置是否需要解锁来判断。
     */
    val locked: StateFlow<Boolean> = session.locked

    /**
     * 绑定用于展示身份验证提示和承载系统认证界面的 Activity。
     *
     * @param activity 当前可见并可承载系统身份验证界面的 FragmentActivity。
     */
    fun bind(activity: FragmentActivity) {
        this.activity = activity
    }

    /**
     * 解除当前 Activity 的绑定。
     *
     * 仅当传入的 Activity 与当前绑定实例相同时才执行清理，避免旧实例解除
     * 新实例建立的绑定。
     *
     * @param activity 准备解除绑定的 FragmentActivity。
     */
    fun unbind(activity: FragmentActivity) {
        if (this.activity === activity) {
            this.activity = null
        }
    }

    /**
     * 立即解除内存中的锁定状态并清除离开计时。
     *
     * 此操作不会修改应用锁的持久化配置。
     */
    fun disableLock() {
        session.disable()
    }

    /**
     * 解除内存中的锁定状态；调用方应确保用户已经通过身份验证。
     */
    override fun unlock() {
        session.unlock()
    }

    /**
     * 更新内存中的应用锁配置。
     *
     * [autoLockTimeoutSeconds] 会被限制到 [AppLockTimeout] 支持的范围内；
     * 开启应用锁时会切换到需要用户认证的密钥保护模式；关闭应用锁时会改用
     * 无需解锁的 Keystore 封装模式，并立即解除锁定、清除离开计时。
     *
     * @param requireUnlock 是否启用应用锁。
     * @param autoLockTimeoutSeconds 离开应用后经过多少秒再次锁定；超出支持范围时会自动修正。
     */
    override fun updateSettings(requireUnlock: Boolean, autoLockTimeoutSeconds: Int) {
        this.requireUnlock = requireUnlock
        this.autoLockTimeoutSeconds = AppLockTimeout.coerce(autoLockTimeoutSeconds)
        secretCipher.setLockEnabled(requireUnlock)
        if (!requireUnlock) {
            session.disable()
        }
    }

    /**
     * 记录应用失去前台焦点的时间。
     *
     * 仅在启用应用锁时记录，并保留首次失去前台焦点的时间，
     * 使重复的生命周期回调不会重置离开时长。分屏或小窗场景下应用失去焦点时
     * 也通过此方法开始计时。启用应用锁时还会立即清理内存中的验证码等敏感
     * 缓存，避免应用不在前台期间仍保留敏感数据。
     */
    fun onAppBackgrounded() {
        session.onAppBackgrounded(requireUnlock)
        if (requireUnlock) {
            sensitiveMemoryRegistry.clearAll()
        }
    }

    /**
     * 检查失去前台焦点后的停留时间并决定是否锁定。
     *
     * 重新获得前台焦点时清除计时；停留时间达到配置秒数时重新锁定，
     * 0 秒表示回到前台后立即锁定。检测到当前会话已锁定时会再次清理敏感
     * 内存缓存并覆盖清除明文数据密钥，以覆盖失去焦点时清理之后才结束的
     * 异步计算。
     */
    fun onAppForegrounded() {
        session.onAppForegrounded(requireUnlock, autoLockTimeoutSeconds)
        if (requireUnlock && session.locked.value) {
            secretCipher.clearSessionKey()
            sensitiveMemoryRegistry.clearAll()
        }
    }

    /**
     * 检查设备是否可使用强生物识别或设备凭据完成验证。
     *
     * @return 设备至少支持一种允许的身份验证方式时返回 `true`，否则返回 `false`。
     */
    override fun isSupported(): Boolean {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        return BiometricManager.from(context).canAuthenticate(authenticators) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    /**
     * 清除本机账号及应用锁配置后恢复为空白、无需解锁的状态。
     *
     * 此方法只能由已完成数据库和密钥清理的恢复流程调用。关闭应用锁会创建一份
     * 全新的空数据密钥，因此后续添加的账号不会沿用已销毁的密钥材料。
     */
    internal fun resetAfterDataWipe() {
        updateSettings(
            requireUnlock = false,
            autoLockTimeoutSeconds = AppLockTimeout.DEFAULT_SECONDS,
        )
        sensitiveMemoryRegistry.clearAll()
    }

    /**
     * 通过当前绑定的 Activity 展示强生物识别或设备凭据验证。
     *
     * 验证界面绑定一个 Android Keystore 密码器。只有系统验证成功并返回已授权
     * 的密码器后，才能解封或创建保护账号数据的数据密钥。
     *
     * 通过 [AppLockAuthenticationResult] 区分成功、取消、普通失败、设备凭据缺失
     * 以及不可恢复的密钥状态，便于界面选择重试、系统设置或数据重置路径。
     * 此方法只负责身份验证，不会自行解除锁定状态。
     *
     * @param enableLock 是否把本次认证直接用于开启应用锁对应的密钥保护。
     * 首次开启应用锁时应传入 `true`，使身份验证与认证封装一次完成。
     * @param onResult 身份验证结束后调用的详细结果回调。
     */
    override fun unlockIfNeeded(
        enableLock: Boolean,
        onResult: (AppLockAuthenticationResult) -> Unit,
    ) {
        val currentActivity = activity
        if (currentActivity == null || currentActivity.isFinishing || currentActivity.isDestroyed) {
            onResult(AppLockAuthenticationResult.Failed)
            return
        }
        if (secretCipher.requiresKeyReset) {
            onResult(AppLockAuthenticationResult.KeyRecoveryRequired)
            return
        }
        authenticationAvailabilityResult()?.let { unavailableResult ->
            onResult(unavailableResult)
            return
        }
        val authenticationRequest = try {
            secretCipher.prepareAuthentication(enableLock = enableLock)
        } catch (error: Exception) {
            onResult(error.toAppLockAuthenticationResult())
            return
        }
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(context.getString(R.string.biometric_prompt_title))
            .setSubtitle(context.getString(R.string.biometric_prompt_subtitle))
            .setAllowedAuthenticators(authenticators)
            .build()
        val executor = ContextCompat.getMainExecutor(currentActivity)
        val cryptoObject = BiometricPrompt.CryptoObject(authenticationRequest.cipher)
        val prompt = BiometricPrompt(
            currentActivity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                /**
                 * 系统身份验证成功时，通过回调通知调用方验证结果。
                 */
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    val authenticatedCipher = result.cryptoObject?.cipher
                    val authenticationResult = if (authenticatedCipher == null) {
                        AppLockAuthenticationResult.Failed
                    } else {
                        try {
                            secretCipher.completeAuthentication(
                                request = authenticationRequest,
                                authenticatedCipher = authenticatedCipher,
                            )
                            AppLockAuthenticationResult.Success
                        } catch (error: Exception) {
                            error.toAppLockAuthenticationResult()
                        }
                    }
                    onResult(authenticationResult)
                }

                /**
                 * 系统身份验证出错或被取消时，通过回调通知调用方验证未成功。
                 */
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onResult(appLockAuthenticationErrorResult(errorCode))
                }
            },
        )
        try {
            prompt.authenticate(promptInfo, cryptoObject)
        } catch (error: Exception) {
            onResult(error.toAppLockAuthenticationResult())
        }
    }

    /**
     * 检查当前设备是否存在可立即使用的认证方式。
     *
     * @return 可继续认证时返回 `null`；否则返回适合直接反馈给界面的结果。
     */
    private fun authenticationAvailabilityResult(): AppLockAuthenticationResult? {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        return appLockAvailabilityResult(
            BiometricManager.from(context).canAuthenticate(authenticators),
        )
    }
}
