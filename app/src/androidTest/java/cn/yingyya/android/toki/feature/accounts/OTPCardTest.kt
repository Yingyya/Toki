/**
 * 验证验证码生成失败时卡片展示错误状态并支持点击重试。
 */
package cn.yingyya.android.toki.feature.accounts

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.yingyya.android.toki.R
import cn.yingyya.android.toki.core.ui.TokiTheme
import cn.yingyya.android.toki.core.ui.ChineseLocaleRule
import cn.yingyya.android.toki.data.accounts.AccountId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.yukonga.miuix.kmp.basic.Scaffold

@RunWith(AndroidJUnit4::class)
class OTPCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val chineseLocaleRule = ChineseLocaleRule()

    @Test
    fun `unavailable code shows an error and clicking it retries`() {
        var retried = false
        composeRule.setContent {
            TokiTheme {
                Scaffold {
                    OTPCard(
                        item = AccountListItemUiState(
                            id = AccountId("account-id"),
                            issuer = "GitHub",
                            accountName = "alice",
                            periodSeconds = 30,
                            digits = 6,
                            codeState = AccountCodeUiState.Unavailable(
                                R.string.account_code_generation_failed,
                            ),
                        ),
                        nowMillis = 60_000L,
                        hideCodes = true,
                        onRetryCode = { retried = true },
                    )
                }
            }
        }

        composeRule
            .onNodeWithText("验证码生成失败，点击重试")
            .assertIsDisplayed()
        composeRule
            .onNodeWithText("000000")
            .assertDoesNotExist()
        composeRule
            .onNodeWithText("验证码生成失败，点击重试")
            .performTouchInput { click() }
        composeRule.runOnIdle {
            assertTrue(retried)
        }
    }

    @Test
    fun `issuer placeholder is centered within tight image constraints`() {
        composeRule.setContent {
            TokiTheme {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("issuer-avatar"),
                    contentAlignment = Alignment.Center,
                    propagateMinConstraints = true,
                ) {
                    IssuerAvatarPlaceholder("IT-Tools")
                }
            }
        }

        val avatarBounds = composeRule
            .onNodeWithTag("issuer-avatar")
            .getUnclippedBoundsInRoot()
        val labelBounds = composeRule
            .onNodeWithText("I")
            .getUnclippedBoundsInRoot()

        assertTrue(labelBounds.right - labelBounds.left < avatarBounds.right - avatarBounds.left)
        assertTrue(labelBounds.bottom - labelBounds.top < avatarBounds.bottom - avatarBounds.top)
        assertEquals(
            (avatarBounds.left.value + avatarBounds.right.value) / 2,
            (labelBounds.left.value + labelBounds.right.value) / 2,
            0.5f,
        )
        assertEquals(
            (avatarBounds.top.value + avatarBounds.bottom.value) / 2,
            (labelBounds.top.value + labelBounds.bottom.value) / 2,
            0.5f,
        )
    }
}
