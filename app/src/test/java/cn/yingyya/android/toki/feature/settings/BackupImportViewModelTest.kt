/**
 * 验证外部备份导入的状态切换、错误重试与密码清零行为。
 */
package cn.yingyya.android.toki.feature.settings

import cn.yingyya.android.toki.R
import cn.yingyya.android.toki.core.backup.BackupErrorCode
import cn.yingyya.android.toki.core.backup.BackupException
import cn.yingyya.android.toki.core.backup.BackupImportResult
import cn.yingyya.android.toki.data.backup.BackupFileImporter
import cn.yingyya.android.toki.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BackupImportViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `initial state is idle and ready for password entry`() {
        val viewModel = BackupImportViewModel(FakeBackupFileImporter())

        assertEquals(
            BackupImportUiState(isImporting = false),
            viewModel.uiState.value,
        )
    }

    @Test
    fun `successful import reports count and clears the password`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val importer = FakeBackupFileImporter(accountCount = 3)
            val viewModel = BackupImportViewModel(importer)
            val password = "toki2026".toCharArray()

            viewModel.importBackup(
                backupUri = "content://example.test/backup.toki",
                password = password,
            )

            assertTrue(viewModel.uiState.value.isImporting)

            advanceUntilIdle()

            assertEquals(
                "content://example.test/backup.toki",
                importer.backupUris.single(),
            )
            assertEquals("toki2026", importer.passwords.single())
            assertArrayEquals(CharArray(8), password)
            assertEquals(
                BackupImportEvent.ImportCompleted(accountCount = 3),
                viewModel.events.first(),
            )
            assertEquals(
                BackupImportUiState(isImporting = false),
                viewModel.uiState.value,
            )
        }

    @Test
    fun `failed import stops loading and allows a retry`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val importer = FakeBackupFileImporter(accountCount = 2).apply {
                failure = BackupException(
                    code = BackupErrorCode.INVALID_PASSWORD,
                    message = "invalid password",
                )
            }
            val viewModel = BackupImportViewModel(importer)
            val failedPassword = "wrong".toCharArray()

            viewModel.importBackup(
                backupUri = "content://example.test/backup.toki",
                password = failedPassword,
            )
            advanceUntilIdle()

            assertArrayEquals(CharArray(failedPassword.size), failedPassword)
            assertEquals(
                BackupImportEvent.ShowMessage(R.string.backup_error_invalid_password),
                viewModel.events.first(),
            )
            assertEquals(
                BackupImportUiState(isImporting = false),
                viewModel.uiState.value,
            )

            importer.failure = null
            val retriedPassword = "right".toCharArray()
            viewModel.importBackup(
                backupUri = "content://example.test/backup.toki",
                password = retriedPassword,
            )
            advanceUntilIdle()

            assertEquals(listOf("wrong", "right"), importer.passwords)
            assertArrayEquals(CharArray(retriedPassword.size), retriedPassword)
            assertEquals(
                BackupImportEvent.ImportCompleted(accountCount = 2),
                viewModel.events.first(),
            )
        }

    @Test
    fun `unexpected import failure shows a generic message and keeps the page retryable`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val importer = FakeBackupFileImporter().apply {
                failure = IllegalStateException("unexpected")
            }
            val viewModel = BackupImportViewModel(importer)

            viewModel.importBackup(
                backupUri = "content://example.test/backup.toki",
                password = "secret".toCharArray(),
            )
            advanceUntilIdle()

            assertEquals(
                BackupImportEvent.ShowMessage(R.string.backup_import_failed),
                viewModel.events.first(),
            )
            assertFalse(viewModel.uiState.value.isImporting)
        }

    @Test
    fun `additional import request while loading is ignored and clears its password`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val gate = CompletableDeferred<Unit>()
            val importer = FakeBackupFileImporter(accountCount = 1).apply {
                importGate = gate
            }
            val viewModel = BackupImportViewModel(importer)
            val firstPassword = "first".toCharArray()
            val additionalPassword = "extra".toCharArray()

            viewModel.importBackup(
                backupUri = "content://example.test/backup.toki",
                password = firstPassword,
            )
            viewModel.importBackup(
                backupUri = "content://example.test/backup.toki",
                password = additionalPassword,
            )

            assertArrayEquals(CharArray(additionalPassword.size), additionalPassword)
            assertTrue(viewModel.uiState.value.isImporting)

            gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(listOf("first"), importer.passwords)
            assertArrayEquals(CharArray(firstPassword.size), firstPassword)
            assertFalse(viewModel.uiState.value.isImporting)
        }

    private class FakeBackupFileImporter(
        private val accountCount: Int = 0,
    ) : BackupFileImporter {
        val backupUris = mutableListOf<String>()
        val passwords = mutableListOf<String>()
        var failure: Throwable? = null
        var importGate: CompletableDeferred<Unit>? = null

        override suspend fun import(
            backupUri: String,
            password: CharArray,
        ): BackupImportResult {
            backupUris += backupUri
            passwords += password.concatToString()
            importGate?.await()
            failure?.let { throw it }
            return BackupImportResult(accountCount)
        }
    }
}
