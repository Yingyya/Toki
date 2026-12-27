/**
 * 验证导入、导出进度对话框的内容映射及返回键防误关闭行为。
 */
package cn.yingyya.android.toki.feature.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.yingyya.android.toki.core.ui.TokiTheme
import cn.yingyya.android.toki.core.ui.ChineseLocaleRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import top.yukonga.miuix.kmp.basic.Scaffold

@RunWith(AndroidJUnit4::class)
class BackupProgressDialogTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val chineseLocaleRule = ChineseLocaleRule()

    @Test
    fun `export operation displays export progress dialog`() {
        composeRule.setContent {
            TokiTheme {
                Scaffold {
                    BackupProgressDialog(operation = BackupOperation.Export)
                }
            }
        }

        composeRule.onNodeWithText("正在导出").assertIsDisplayed()
        composeRule.onNodeWithText("正在加密并写入账号数据，请稍候…").assertIsDisplayed()
    }

    @Test
    fun `import operation displays import progress dialog`() {
        composeRule.setContent {
            TokiTheme {
                Scaffold {
                    BackupProgressDialog(operation = BackupOperation.Import)
                }
            }
        }

        composeRule.onNodeWithText("正在导入").assertIsDisplayed()
        composeRule.onNodeWithText("正在验证并恢复账号数据，请稍候…").assertIsDisplayed()
    }

    @Test
    fun `back press does not dismiss progress dialog`() {
        composeRule.setContent {
            TokiTheme {
                Scaffold {
                    BackupProgressDialog(operation = BackupOperation.Import)
                }
            }
        }

        pressBack()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("正在导入").assertIsDisplayed()
        composeRule.onNodeWithText("正在验证并恢复账号数据，请稍候…").assertIsDisplayed()
    }
}
