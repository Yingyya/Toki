/**
 * 验证第三方许可页面的标题、许可内容展示与返回操作。
 */
package cn.yingyya.android.toki.feature.about

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.yingyya.android.toki.core.ui.TokiTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ThirdPartyLicensesScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `screen displays title and first license and handles back`() {
        var backRequested = false
        composeRule.setContent {
            TokiTheme {
                ThirdPartyLicensesScreen(
                    onBack = { backRequested = true },
                )
            }
        }

        composeRule.onNodeWithText("第三方协议").assertIsDisplayed()
        composeRule.onNodeWithText("Kotlin").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("返回").performClick()
        composeRule.runOnIdle {
            assertTrue(backRequested)
        }
    }
}
