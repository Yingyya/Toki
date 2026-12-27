/**
 * 验证外部备份导入页面的内联密码表单、进度提示与成功返回行为。
 */
package cn.yingyya.android.toki.feature.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.yingyya.android.toki.core.backup.BackupImportResult
import cn.yingyya.android.toki.core.ui.TokiTheme
import cn.yingyya.android.toki.core.ui.ChineseLocaleRule
import cn.yingyya.android.toki.data.backup.BackupFileImporter
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupImportScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val chineseLocaleRule = ChineseLocaleRule()

    @Test
    fun `screen shows inline password form progress and completion`() {
        val importGate = CompletableDeferred<Unit>()
        val importer = FakeBackupFileImporter(accountCount = 4).apply {
            this.importGate = importGate
        }
        val viewModel = BackupImportViewModel(importer)
        var backCalled = false
        var completed = false

        composeRule.setContent {
            TokiTheme {
                BackupImportScreen(
                    backupUri = "content://example.test/backup.toki",
                    onBack = { backCalled = true },
                    onImportCompleted = { completed = true },
                    viewModel = viewModel,
                )
            }
        }

        composeRule.onNodeWithText("输入备份密码").assertIsDisplayed()
        composeRule.onNodeWithText("取消").assertDoesNotExist()
        composeRule
            .onAllNodes(hasSetTextAction())[0]
            .performTextInput("legacy")
        composeRule.onNodeWithText("导入").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("正在导入").assertIsDisplayed()
        composeRule
            .onNodeWithText("正在验证并恢复账号数据，请稍候…")
            .assertIsDisplayed()
        assertFalse(completed)

        importGate.complete(Unit)
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            completed
        }

        assertEquals(listOf("content://example.test/backup.toki"), importer.backupUris)
        assertEquals(listOf("legacy"), importer.passwords)
        assertFalse(backCalled)
    }

    @Test
    fun `empty password is rejected and back returns to the previous screen`() {
        val importer = FakeBackupFileImporter()
        val viewModel = BackupImportViewModel(importer)
        var backCalled = false

        composeRule.setContent {
            TokiTheme {
                BackupImportScreen(
                    backupUri = "content://example.test/backup.toki",
                    onBack = { backCalled = true },
                    onImportCompleted = {},
                    viewModel = viewModel,
                )
            }
        }

        composeRule.onNodeWithText("输入备份密码").assertIsDisplayed()
        composeRule.onNodeWithText("导入").assertIsNotEnabled()
        composeRule
            .onNodeWithContentDescription("返回")
            .performClick()
        composeRule.waitForIdle()

        assertTrue(backCalled)
        assertTrue(importer.passwords.isEmpty())
    }

    private class FakeBackupFileImporter(
        private val accountCount: Int = 0,
    ) : BackupFileImporter {
        val backupUris = mutableListOf<String>()
        val passwords = mutableListOf<String>()
        var importGate: CompletableDeferred<Unit>? = null

        override suspend fun import(
            backupUri: String,
            password: CharArray,
        ): BackupImportResult {
            backupUris += backupUri
            passwords += password.concatToString()
            importGate?.await()
            return BackupImportResult(accountCount)
        }
    }
}
