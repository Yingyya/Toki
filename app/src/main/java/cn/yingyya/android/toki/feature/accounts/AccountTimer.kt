package cn.yingyya.android.toki.feature.accounts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Immutable
data class TimerUi(
    val remainingMillis: Long,
    val timeRemaining: Int,
    val progress: Float,
    val timerColor: Color,
)

@Composable
fun rememberTimer(
    nowMillis: Long,
    periodMillis: Long,
): State<TimerUi> {
    val safePeriodMillis = periodMillis.coerceAtLeast(1L)
    val remainingMillis = safePeriodMillis - nowMillis % safePeriodMillis
    val targetProgress = (remainingMillis / safePeriodMillis.toFloat())
        .coerceIn(0f, 1f)

    val animatedProgress = remember {
        Animatable(targetProgress)
    }

    LaunchedEffect(nowMillis, safePeriodMillis) {
        // 每秒用真实时间校正一次，避免累计漂移
        animatedProgress.snapTo(targetProgress)

        // 在剩余时间内线性走到 0
        animatedProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(
                durationMillis = remainingMillis.toInt(),
                easing = LinearEasing,
            ),
        )
    }

    val errorColor = MiuixTheme.colorScheme.error
    val primaryColor = MiuixTheme.colorScheme.primary

    return remember(nowMillis, safePeriodMillis, errorColor, primaryColor) {
        derivedStateOf {
            val progress = animatedProgress.value
            TimerUi(
                remainingMillis = remainingMillis,
                timeRemaining = ((remainingMillis + 999L) / 1_000L).toInt(),
                progress = progress,
                timerColor = lerp(
                    errorColor,
                    primaryColor,
                    progress,
                )
            )
        }
    }
}