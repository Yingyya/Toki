/**
 * 验证账号列表加载期间不会提前展示空账户页面。
 */
package cn.yingyya.android.toki.feature.accounts

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.yingyya.android.toki.core.ui.TokiTheme
import cn.yingyya.android.toki.core.ui.ChineseLocaleRule
import cn.yingyya.android.toki.data.settings.TokiSettings
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccountListBodyTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val chineseLocaleRule = ChineseLocaleRule()

    @Test
    fun `loading state shows progress instead of empty accounts`() {
        setAccountListBody(AccountListUiState(isLoading = true))

        composeRule
            .onNodeWithContentDescription("正在加载账户")
            .assertIsDisplayed()
        composeRule.onNodeWithText("没有账户").assertDoesNotExist()
        composeRule.onNodeWithText("添加新的账户").assertDoesNotExist()
    }

    @Test
    fun `empty state is shown only after loading completes`() {
        setAccountListBody(AccountListUiState(isLoading = false))

        composeRule
            .onNodeWithContentDescription("正在加载账户")
            .assertDoesNotExist()
        composeRule.onNodeWithText("没有账户").assertIsDisplayed()
        composeRule.onNodeWithText("添加新的账户").assertIsDisplayed()
    }

    private fun setAccountListBody(uiState: AccountListUiState) {
        composeRule.setContent {
            TokiTheme {
                AccountListBody(
                    uiState = uiState,
                    settings = TokiSettings(),
                    nowMillis = 60_000L,
                    onAddClick = {},
                    onAccountLongPress = {},
                    onRetryCode = {},
                )
            }
        }
    }
}
