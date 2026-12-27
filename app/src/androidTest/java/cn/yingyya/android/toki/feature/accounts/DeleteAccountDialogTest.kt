/**
 * 验证删除账号确认对话框的文案以及确认、取消回调。
 */
package cn.yingyya.android.toki.feature.accounts

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.yingyya.android.toki.core.ui.TokiTheme
import cn.yingyya.android.toki.core.ui.ChineseLocaleRule
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.yukonga.miuix.kmp.basic.Scaffold

@RunWith(AndroidJUnit4::class)
class DeleteAccountDialogTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val chineseLocaleRule = ChineseLocaleRule()

    @Test
    fun `confirm button invokes delete callback`() {
        var dismissed = false
        var confirmed = false
        composeRule.setContent {
            TokiTheme {
                Scaffold {
                    DeleteAccountDialog(
                        show = true,
                        issuer = "GitHub",
                        accountName = "alice",
                        onDismissRequest = { dismissed = true },
                        onConfirmRequest = { confirmed = true },
                    )
                }
            }
        }

        composeRule.onNodeWithText("删除账号").assertIsDisplayed()
        composeRule.onNodeWithText(
            "确定要删除“GitHub · alice”吗？删除后将无法恢复。",
        ).assertIsDisplayed()
        composeRule.onNodeWithText("删除").performClick()
        composeRule.runOnIdle {
            assertTrue(confirmed)
            assertFalse(dismissed)
        }
    }

    @Test
    fun `cancel button invokes dismiss callback`() {
        var dismissed = false
        var confirmed = false
        composeRule.setContent {
            TokiTheme {
                Scaffold {
                    DeleteAccountDialog(
                        show = true,
                        issuer = "",
                        accountName = "",
                        onDismissRequest = { dismissed = true },
                        onConfirmRequest = { confirmed = true },
                    )
                }
            }
        }

        composeRule.onNodeWithText(
            "确定要删除这个账号吗？删除后将无法恢复。",
        ).assertIsDisplayed()
        composeRule.onNodeWithText("取消").performClick()
        composeRule.runOnIdle {
            assertTrue(dismissed)
            assertFalse(confirmed)
        }
    }
}
