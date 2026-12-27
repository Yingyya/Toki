package cn.yingyya.android.toki.feature.accounts

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.yingyya.android.toki.core.avatar.IssuerIcon
import cn.yingyya.android.toki.core.avatar.issuerAssetKey
import coil3.compose.SubcomposeAsyncImage
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import kotlin.time.Duration.Companion.seconds

@Composable
fun OTPCard(
    modifier: Modifier = Modifier,
    item: AccountListItemUiState,
    nowMillis: Long,
    hideCodes: Boolean = false,
    onLongPress: (() -> Unit)? = null,
    onRetryCode: () -> Unit = {},
) {
    val timerState = rememberTimer(
        nowMillis = nowMillis,
        periodMillis = item.periodSeconds.coerceAtLeast(1) * 1_000L,
    )
    val timer = timerState.value
    val timerColor = timer.timerColor
    var revealed by remember { mutableStateOf(false) }

    LaunchedEffect(hideCodes, revealed) {
        if (hideCodes && revealed) {
            delay(5.seconds)
            revealed = false
        }
    }

    val hidden = hideCodes && !revealed

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 12.dp),
        insideMargin = PaddingValues(16.dp),
        pressFeedbackType = PressFeedbackType.Tilt,
        onClick = {
            when (item.codeState) {
                is AccountCodeUiState.Available -> if (hideCodes) revealed = true
                is AccountCodeUiState.Unavailable -> onRetryCode()
            }
        },
        onLongPress = onLongPress,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IssuerAvatar(issuer = item.issuer)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.issuer,
                    style = MiuixTheme.textStyles.body1.copy(
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.accountName,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                when (val codeState = item.codeState) {
                    is AccountCodeUiState.Available -> Text(
                        text = formatCode(codeState.code.maskIf(hidden)),
                        style = MiuixTheme.textStyles.title2.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 2.sp,
                            color = timerColor,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    is AccountCodeUiState.Unavailable -> Text(
                        text = stringResource(codeState.messageRes),
                        style = MiuixTheme.textStyles.body1.copy(
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MiuixTheme.colorScheme.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    progress = { timerState.value.progress },
                    colors = ProgressIndicatorDefaults.progressIndicatorColors()
                        .copy(foregroundColor = timerColor),
                    size = 48.dp,
                )
                Text(
                    text = timer.timeRemaining.toString(),
                    style = MiuixTheme.textStyles.body1.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = timerColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

private fun formatCode(code: String): String {
    return code.chunked(3).joinToString(" ")
}

@Composable
private fun IssuerAvatar(issuer: String) {
    val size = 40.dp
    Box(
        modifier = Modifier
            .size(size)
            .squircleSurface(
                color = MiuixTheme.colorScheme.tertiaryContainer,
                cornerRadius = 12.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        SubcomposeAsyncImage(
            model = IssuerIcon(issuerAssetKey(issuer)),
            contentDescription = null,
            modifier = Modifier.size(size),
            loading = {
                IssuerAvatarPlaceholder(issuer)
            },
            error = {
                IssuerAvatarPlaceholder(issuer)
            }
        )
    }
}

@Composable
fun IssuerAvatarPlaceholder(issuer: String) {
    val label = issuer.trim().firstOrNull()?.uppercase() ?: "#"
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MiuixTheme.textStyles.body1.copy(
                fontWeight = FontWeight.SemiBold,
            ),
            color = MiuixTheme.colorScheme.onTertiaryContainer
        )
    }
}

private fun String.maskIf(hidden: Boolean): String =
    if (hidden) replace(Regex("\\d"), "*") else this
