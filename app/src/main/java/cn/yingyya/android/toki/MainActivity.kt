package cn.yingyya.android.toki

import android.content.Intent
import android.graphics.drawable.Animatable
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import cn.yingyya.android.toki.core.security.AppLockLifecycleObserver
import cn.yingyya.android.toki.core.security.AppLockManager
import cn.yingyya.android.toki.core.ui.TokiTheme
import cn.yingyya.android.toki.navigation.AppNavigationHost
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject
    lateinit var appLockManager: AppLockManager

    /**
     * 等待导航到备份导入页的外部文件 URI。
     *
     * 此值会在配置变更期间通过实例状态保存，并在导入路由进入返回栈后立即清除，
     * 避免从最近任务恢复时重复打开导入页面。
     */
    private var pendingBackupUri by mutableStateOf<String?>(null)

    /**
     * 等待添加到 Toki 的外部 `otpauth://` URI。
     *
     * 此值会在配置变更期间保存，并在添加页面接管后清除，避免恢复时重复添加。
     */
    private var pendingOtpAuthUri by mutableStateOf<String?>(null)

    private val appLockLifecycleObserver by lazy {
        AppLockLifecycleObserver(
            onForegrounded = appLockManager::onAppForegrounded,
            onPaused = appLockManager::onAppBackgrounded,
            isChangingConfigurations = { isChangingConfigurations },
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val incomingBackupUri = intent.backupFileUriString()
        val incomingOtpAuthUri = intent.otpAuthUriString()
        val isExternalLinkColdStart =
            savedInstanceState == null &&
                (incomingBackupUri != null || incomingOtpAuthUri != null)
        val onSplashContentReady =
            setupSplashScreen(savedInstanceState, isExternalLinkColdStart)
        super.onCreate(savedInstanceState)
        pendingBackupUri = if (savedInstanceState == null) {
            incomingBackupUri
        } else {
            savedInstanceState.getString(KEY_PENDING_BACKUP_URI)
        }
        pendingOtpAuthUri = if (savedInstanceState == null) {
            incomingOtpAuthUri
        } else {
            savedInstanceState.getString(KEY_PENDING_OTP_AUTH_URI)
        }
        // 应用锁
        appLockManager.bind(this)
        lifecycle.addObserver(appLockLifecycleObserver)

        enableEdgeToEdge()
        setContent {
            TokiTheme {
                AppNavigationHost(
                    appLockManager = appLockManager,
                    pendingBackupUri = pendingBackupUri,
                    onPendingBackupUriConsumed = {
                        pendingBackupUri = null
                    },
                    pendingOtpAuthUri = pendingOtpAuthUri,
                    onPendingOtpAuthUriConsumed = {
                        pendingOtpAuthUri = null
                    },
                    onInitialContentReady = onSplashContentReady,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val backupUri = intent.backupFileUriString()
        if (backupUri != null) {
            pendingBackupUri = backupUri
            pendingOtpAuthUri = null
            return
        }
        intent.otpAuthUriString()?.let { uri ->
            pendingOtpAuthUri = uri
            pendingBackupUri = null
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(KEY_PENDING_BACKUP_URI, pendingBackupUri)
        outState.putString(KEY_PENDING_OTP_AUTH_URI, pendingOtpAuthUri)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        lifecycle.removeObserver(appLockLifecycleObserver)
        appLockManager.unbind(this)
        super.onDestroy()
    }

    private fun setupSplashScreen(
        savedInstanceState: Bundle?,
        isExternalLinkColdStart: Boolean,
    ): () -> Unit {
        // SplashScreen 在 super.onCreate 之前安装，才能在第一帧绘制前接管启动页。
        val splashScreen = installSplashScreen()
        var initialContentReady = false
        var contentReadyCallback: (() -> Unit)? = null

        if (isExternalLinkColdStart) {
            splashScreen.setOnExitAnimationListener { provider ->
                val animationStartMillis = provider.iconAnimationStartMillis
                val animationDurationMillis = provider.iconAnimationDurationMillis
                if (
                    !hasSystemSplashIconAnimation(
                        iconAnimationStartMillis = animationStartMillis,
                        iconAnimationDurationMillis = animationDurationMillis,
                    )
                ) {
                    // 经系统选择器启动时平台可能只创建纯色 Splash，需要由应用补播完整动画。
                    var fallbackAnimationFinished = false
                    var dismissFallback: (() -> Unit)? = null
                    var fallbackDismissed = false

                    fun dismissFallbackIfReady() {
                        if (
                            fallbackDismissed ||
                            !fallbackAnimationFinished ||
                            !initialContentReady
                        ) {
                            return
                        }
                        fallbackDismissed = true
                        contentReadyCallback = null
                        dismissFallback?.invoke()
                    }

                    dismissFallback = showFallbackSplashAnimation(
                        onAnimationFinished = {
                            fallbackAnimationFinished = true
                            dismissFallbackIfReady()
                        },
                    )
                    if (dismissFallback == null) {
                        provider.remove()
                    } else {
                        contentReadyCallback = { dismissFallbackIfReady() }
                        // 先移除系统纯色窗口；应用内覆盖层已挂载，不会露出加载中的空页面。
                        provider.remove()
                        dismissFallbackIfReady()
                    }
                } else {
                    val remainingAnimationMillis =
                        remainingSystemSplashAnimationMillis(
                            iconAnimationStartMillis = animationStartMillis,
                            iconAnimationDurationMillis = animationDurationMillis,
                            nowEpochMillis = System.currentTimeMillis(),
                        )
                    var systemAnimationFinished =
                        remainingAnimationMillis == 0L
                    var systemSplashRemoved = false

                    fun removeSystemSplashIfReady() {
                        if (
                            systemSplashRemoved ||
                            !systemAnimationFinished ||
                            !initialContentReady
                        ) {
                            return
                        }
                        systemSplashRemoved = true
                        contentReadyCallback = null
                        provider.remove()
                    }

                    contentReadyCallback = { removeSystemSplashIfReady() }
                    if (systemAnimationFinished) {
                        removeSystemSplashIfReady()
                    } else {
                        // 同时等待内容就绪和系统图标动画完整播放。
                        provider.view.postDelayed(
                            {
                                systemAnimationFinished = true
                                removeSystemSplashIfReady()
                            },
                            remainingAnimationMillis,
                        )
                    }
                }
            }
        }

        var animationEndUptimeMillis = 0L

        // 外部 URI 冷启动完全由退出监听控制。
        // 配置变更重建不会重新播放启动动画；其他首次启动或进程恢复时等待完整时长。
        val shouldWaitForSplashAnimation =
            !isExternalLinkColdStart &&
                (savedInstanceState == null || !isChangingConfigurations)
        val animationDurationMillis =
            resources.getInteger(R.integer.splash_screen_animation_duration).toLong()
        if (shouldWaitForSplashAnimation) {
            animationEndUptimeMillis =
                SystemClock.uptimeMillis() + animationDurationMillis
        }

        // 外部 URI 启动由退出监听接管，首帧即开始播放或保留系统启动页。
        // 其他启动方式在此保证图标动画完整结束。
        splashScreen.setKeepOnScreenCondition {
            !isExternalLinkColdStart && (!initialContentReady ||
                    SystemClock.uptimeMillis() < animationEndUptimeMillis)
        }

        if (animationEndUptimeMillis > 0L) {
            // 使用 lifecycleScope 确保 Activity 被销毁时，任务也停止
            lifecycleScope.launch {
                val remainingAnimationMillis =
                    (animationEndUptimeMillis - SystemClock.uptimeMillis()).coerceAtLeast(0L)
                delay(remainingAnimationMillis.milliseconds)
                animationEndUptimeMillis = 0L

                // 主动请求一帧，保持条件重新求值并结束启动页
                window.decorView.invalidate()
            }
        }

        return {
            initialContentReady = true
            contentReadyCallback?.invoke()

            // 内容延后就绪时也需要触发重绘，否则缺少下一帧时启动页可能不能退出
            window.decorView.invalidate()
        }
    }

    private fun showFallbackSplashAnimation(
        onAnimationFinished: () -> Unit,
    ): (() -> Unit)? {
        val content = findViewById<ViewGroup>(android.R.id.content) ?: return null
        val iconSize = resources.getDimensionPixelSize(
            R.dimen.splash_screen_icon_size,
        )
        val animationDurationMillis = resources
            .getInteger(R.integer.splash_screen_animation_duration)
            .coerceAtLeast(0)
            .toLong()
        val fadeDurationMillis = resources
            .getInteger(R.integer.splash_screen_exit_fade_duration)
            .coerceAtLeast(0)
            .toLong()
        val iconView = ImageView(this).apply {
            setImageResource(R.drawable.ic_splash_animated)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        val splashOverlay = FrameLayout(this).apply {
            setBackgroundColor(
                ContextCompat.getColor(context, R.color.splash_screen_background),
            )
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            isClickable = true
            importantForAccessibility =
                View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            addView(
                iconView,
                FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER),
            )
        }
        content.addView(splashOverlay)

        val iconAnimation = iconView.drawable as? Animatable
        splashOverlay.postOnAnimation {
            iconAnimation?.start()
            splashOverlay.postDelayed(
                onAnimationFinished,
                animationDurationMillis,
            )
        }
        return {
            iconAnimation?.stop()
            splashOverlay.animate()
                .alpha(0f)
                .setDuration(fadeDurationMillis)
                .withEndAction {
                    content.removeView(splashOverlay)
                }
                .start()
        }
    }

    /**
     * 从外部“打开方式” Intent 中读取备份文件 URI。
     *
     * 仅处理 `ACTION_VIEW` 且 scheme 为 `content` 或 `file` 的 URI，
     * 避免把 `otpauth://` 等其他外部链接误判为备份文件。
     */
    private fun Intent.backupFileUriString(): String? {
        if (action != Intent.ACTION_VIEW) return null
        val uri = data ?: return null
        val isBackupFileUri =
            uri.scheme.equals("content", ignoreCase = true) ||
                uri.scheme.equals("file", ignoreCase = true)
        if (!isBackupFileUri) return null
        return uri.toString().takeIf { it.isNotBlank() }
    }

    /**
     * 从外部“打开方式” Intent 中读取 `otpauth://` URI。
     */
    private fun Intent.otpAuthUriString(): String? {
        if (action != Intent.ACTION_VIEW) return null
        val uri = data ?: return null
        if (!uri.scheme.equals("otpauth", ignoreCase = true)) return null
        return uri.toString().takeIf { it.isNotBlank() }
    }

    private companion object {
        const val KEY_PENDING_BACKUP_URI = "pending_backup_uri"
        const val KEY_PENDING_OTP_AUTH_URI = "pending_otp_auth_uri"
    }
}
