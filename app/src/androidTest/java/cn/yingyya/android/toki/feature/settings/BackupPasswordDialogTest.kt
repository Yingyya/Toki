/**
 * 验证备份密码对话框的强度提示、确认校验与旧密码导入兼容性。
 */
package cn.yingyya.android.toki.feature.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.yingyya.android.toki.core.ui.TokiTheme
import cn.yingyya.android.toki.core.ui.ChineseLocaleRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.yukonga.miuix.kmp.basic.Scaffold

@RunWith(AndroidJUnit4::class)
class BackupPasswordDialogTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val chineseLocaleRule = ChineseLocaleRule()

    @Test
    fun `export password requires strength and matching confirmation`() {
        var confirmedPassword: CharArray? = null
        setDialogContent(
            requireConfirmation = true,
            confirmText = "导出",
            onConfirmRequest = { confirmedPassword = it },
        )
        val fields = composeRule.onAllNodes(hasSetTextAction())

        fields[0].performTextInput("abc1234")
        fields[1].performTextInput("abc1234")

        composeRule
            .onNodeWithText("密码至少需要 8 个字符")
            .assertIsDisplayed()
        composeRule.onNodeWithText("导出").assertIsNotEnabled()

        fields[0].performTextReplacement("toki2026")
        fields[1].performTextReplacement("toki2026")

        composeRule
            .onNodeWithText("密码至少需要 8 个字符")
            .assertDoesNotExist()
        composeRule.onNodeWithText("导出").assertIsEnabled()

        fields[1].performTextReplacement("toki2027")

        composeRule
            .onNodeWithText("两次输入的密码不一致")
            .assertIsDisplayed()
        composeRule.onNodeWithText("导出").assertIsNotEnabled()

        fields[1].performTextReplacement("toki2026")
        composeRule.onNodeWithText("导出").assertIsEnabled().performClick()

        composeRule.runOnIdle {
            assertEquals("toki2026", confirmedPassword?.concatToString())
        }
        confirmedPassword?.fill('\u0000')
    }

    @Test
    fun `import accepts a short legacy password`() {
        var confirmedPassword: CharArray? = null
        setDialogContent(
            requireConfirmation = false,
            confirmText = "导入",
            onConfirmRequest = { confirmedPassword = it },
        )

        composeRule
            .onAllNodes(hasSetTextAction())[0]
            .performTextInput("a")

        composeRule
            .onNodeWithText("密码至少需要 8 个字符")
            .assertDoesNotExist()
        composeRule.onNodeWithText("导入").assertIsEnabled().performClick()

        composeRule.runOnIdle {
            assertEquals("a", confirmedPassword?.concatToString())
        }
        confirmedPassword?.fill('\u0000')
    }

    private fun setDialogContent(
        requireConfirmation: Boolean,
        confirmText: String,
        onConfirmRequest: (CharArray) -> Unit,
    ) {
        composeRule.setContent {
            TokiTheme {
                Scaffold {
                    BackupPasswordDialog(
                        show = true,
                        title = if (requireConfirmation) "设置备份密码" else "输入备份密码",
                        summary = "备份密码说明",
                        confirmText = confirmText,
                        requireConfirmation = requireConfirmation,
                        onDismissRequest = {},
                        onConfirmRequest = onConfirmRequest,
                    )
                }
            }
        }
    }
}
