/**
 * 验证设置界面重新查询设备能力后会更新应用锁状态并阻止无效开启。
 */
package cn.yingyya.android.toki.feature.settings

import android.net.Uri
import androidx.lifecycle.ViewModelStore
import cn.yingyya.android.toki.core.backup.BackupImportResult
import cn.yingyya.android.toki.core.security.AppLockAuthenticationResult
import cn.yingyya.android.toki.core.security.AppLockController
import cn.yingyya.android.toki.core.security.AppLockTimeout
import cn.yingyya.android.toki.data.backup.BackupRepository
import cn.yingyya.android.toki.data.settings.SettingsRepository
import cn.yingyya.android.toki.data.settings.TokiSettings
import cn.yingyya.android.toki.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.InputStream
import java.io.OutputStream

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val viewModelStore = ViewModelStore()
    private val settingsRepository = FakeSettingsRepository()

    @After
    fun tearDown() {
        viewModelStore.clear()
    }

    @Test
    fun `refreshing app lock support picks up newly available credentials`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val controller = FakeAppLockController(supported = false)
            val viewModel = createViewModel(controller)

            assertFalse(viewModel.canEnableAppLock.value)

            controller.supported = true
            assertFalse(viewModel.canEnableAppLock.value)

            viewModel.refreshAppLockSupport()
            assertTrue(viewModel.canEnableAppLock.value)

            viewModel.setRequireUnlock(true)
            advanceUntilIdle()

            assertEquals(
                listOf(
                    AppLockSettingsUpdate(
                        requireUnlock = true,
                        autoLockTimeoutSeconds = AppLockTimeout.DEFAULT_SECONDS,
                    ),
                ),
                controller.settingsUpdates,
            )
            assertEquals(listOf(true), settingsRepository.requireUnlockUpdates)
        }

    @Test
    fun `refreshing removed credentials disables the switch and rejects enabling`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val controller = FakeAppLockController(supported = true)
            val viewModel = createViewModel(controller)

            assertTrue(viewModel.canEnableAppLock.value)

            controller.supported = false
            viewModel.refreshAppLockSupport()
            viewModel.setRequireUnlock(true)
            advanceUntilIdle()

            assertFalse(viewModel.canEnableAppLock.value)
            assertTrue(controller.settingsUpdates.isEmpty())
            assertTrue(settingsRepository.requireUnlockUpdates.isEmpty())
        }

    @Test
    fun `app lock verification only unlocks the controller after success`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val controller = FakeAppLockController(supported = true).apply {
                authenticationResult = AppLockAuthenticationResult.CredentialsUnavailable
            }
            val viewModel = createViewModel(controller)
            var verified: Boolean? = null

            viewModel.verifyAppLock { verified = it }

            assertEquals(false, verified)
            assertEquals(0, controller.unlockCount)

            controller.authenticationResult = AppLockAuthenticationResult.Success
            viewModel.verifyAppLock { verified = it }

            assertEquals(true, verified)
            assertEquals(1, controller.unlockCount)
        }

    @Test
    fun `export password is retained until the destination is selected`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = createViewModel(
                controller = FakeAppLockController(supported = true),
            )
            val password = "Secure123".toCharArray()

            assertTrue(viewModel.prepareBackupExport(password))

            val pending = viewModel.takePendingExportPassword()

            assertArrayEquals("Secure123".toCharArray(), pending)
            pending?.fill('\u0000')
            assertEquals(null, viewModel.takePendingExportPassword())
        }

    @Test
    fun `canceling the destination picker discards the pending password`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = createViewModel(
                controller = FakeAppLockController(supported = true),
            )
            val password = "Secure123".toCharArray()

            assertTrue(viewModel.prepareBackupExport(password))
            viewModel.cancelPendingBackupExport()

            assertTrue(password.all { it == '\u0000' })
            assertEquals(null, viewModel.takePendingExportPassword())
        }

    private fun createViewModel(
        controller: AppLockController,
        backupRepository: BackupRepository = FakeBackupRepository(),
    ): SettingsViewModel = SettingsViewModel(
        settingsRepository = settingsRepository,
        appLockController = controller,
        backupRepository = backupRepository,
    ).also {
        viewModelStore.put("settings", it)
    }

    private data class AppLockSettingsUpdate(
        val requireUnlock: Boolean,
        val autoLockTimeoutSeconds: Int,
    )

    private class FakeAppLockController(
        var supported: Boolean,
    ) : AppLockController {
        val settingsUpdates = mutableListOf<AppLockSettingsUpdate>()
        var authenticationResult = AppLockAuthenticationResult.Success
        var unlockCount = 0

        override fun isSupported(): Boolean = supported

        override fun unlockIfNeeded(
            enableLock: Boolean,
            onResult: (AppLockAuthenticationResult) -> Unit,
        ) {
            onResult(authenticationResult)
        }

        override fun unlock() {
            unlockCount += 1
        }

        override fun updateSettings(
            requireUnlock: Boolean,
            autoLockTimeoutSeconds: Int,
        ) {
            settingsUpdates += AppLockSettingsUpdate(
                requireUnlock = requireUnlock,
                autoLockTimeoutSeconds = autoLockTimeoutSeconds,
            )
        }
    }

    private class FakeSettingsRepository : SettingsRepository {
        private val currentSettings = MutableStateFlow(TokiSettings())

        override val settings: Flow<TokiSettings> = currentSettings

        val requireUnlockUpdates = mutableListOf<Boolean>()

        override suspend fun setHideCodes(value: Boolean) {
            currentSettings.value = currentSettings.value.copy(hideCodes = value)
        }

        override suspend fun setAllowScreenshots(value: Boolean) {
            currentSettings.value = currentSettings.value.copy(
                allowScreenshots = value,
            )
        }

        override suspend fun setRequireUnlock(value: Boolean) {
            requireUnlockUpdates += value
            currentSettings.value = currentSettings.value.copy(
                requireUnlock = value,
            )
        }

        override suspend fun setAutoLockTimeoutSeconds(value: Int) {
            currentSettings.value = currentSettings.value.copy(
                autoLockTimeoutSeconds = value,
            )
        }
    }

    private class FakeBackupRepository : BackupRepository {
        override suspend fun export(uri: Uri, password: CharArray) =
            error("不支持的测试操作")

        override suspend fun import(
            uri: Uri,
            password: CharArray,
        ): BackupImportResult = error("不支持的测试操作")

        override suspend fun export(output: OutputStream, password: CharArray) =
            error("不支持的测试操作")

        override suspend fun import(
            input: InputStream,
            password: CharArray,
        ): BackupImportResult = error("不支持的测试操作")
    }

}
