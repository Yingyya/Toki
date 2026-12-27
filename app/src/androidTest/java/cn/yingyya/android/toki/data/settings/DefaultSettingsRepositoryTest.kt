/**
 * 验证应用设置的 DataStore 持久化、跨实例读取与数值范围修正。
 */
package cn.yingyya.android.toki.data.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.yingyya.android.toki.core.security.AppLockTimeout
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DefaultSettingsRepositoryTest {
    private lateinit var repository: DefaultSettingsRepository
    private lateinit var originalSettings: TokiSettings

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        repository = DefaultSettingsRepository(context)
        originalSettings = repository.settings.first()
    }

    @After
    fun tearDown() = runBlocking {
        repository.setHideCodes(originalSettings.hideCodes)
        repository.setAllowScreenshots(originalSettings.allowScreenshots)
        repository.setRequireUnlock(originalSettings.requireUnlock)
        repository.setAutoLockTimeoutSeconds(
            originalSettings.autoLockTimeoutSeconds,
        )
    }

    @Test
    fun `boolean settings persist and are emitted by the settings flow`() =
        runBlocking {
            repository.setHideCodes(!originalSettings.hideCodes)
            repository.setAllowScreenshots(!originalSettings.allowScreenshots)
            repository.setRequireUnlock(!originalSettings.requireUnlock)

            val updated = repository.settings.first()

            assertEquals(!originalSettings.hideCodes, updated.hideCodes)
            assertEquals(
                !originalSettings.allowScreenshots,
                updated.allowScreenshots,
            )
            assertEquals(!originalSettings.requireUnlock, updated.requireUnlock)
        }

    @Test
    fun `auto lock timeout is coerced before it is persisted`() = runBlocking {
        repository.setAutoLockTimeoutSeconds(-10)
        assertEquals(0, repository.settings.first().autoLockTimeoutSeconds)

        repository.setAutoLockTimeoutSeconds(AppLockTimeout.MAX_SECONDS + 1)
        assertEquals(
            AppLockTimeout.MAX_SECONDS,
            repository.settings.first().autoLockTimeoutSeconds,
        )

        repository.setAutoLockTimeoutSeconds(75)
        assertEquals(75, repository.settings.first().autoLockTimeoutSeconds)
    }

    @Test
    fun `new repository instances observe persisted settings`() = runBlocking {
        val target = TokiSettings(
            hideCodes = !originalSettings.hideCodes,
            allowScreenshots = !originalSettings.allowScreenshots,
            requireUnlock = !originalSettings.requireUnlock,
            autoLockTimeoutSeconds = 123,
        )
        repository.setHideCodes(target.hideCodes)
        repository.setAllowScreenshots(target.allowScreenshots)
        repository.setRequireUnlock(target.requireUnlock)
        repository.setAutoLockTimeoutSeconds(target.autoLockTimeoutSeconds)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val anotherRepository = DefaultSettingsRepository(context)

        assertEquals(target, anotherRepository.settings.first())
        if (target.hideCodes) {
            assertTrue(anotherRepository.settings.first().hideCodes)
        } else {
            assertFalse(anotherRepository.settings.first().hideCodes)
        }
    }
}
