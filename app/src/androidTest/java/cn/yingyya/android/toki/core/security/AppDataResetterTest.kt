package cn.yingyya.android.toki.core.security

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cn.yingyya.android.toki.core.crypto.SecretCipher
import cn.yingyya.android.toki.core.time.TimeProvider
import cn.yingyya.android.toki.data.database.AccountEntity
import cn.yingyya.android.toki.data.database.TokiDatabase
import cn.yingyya.android.toki.data.settings.SettingsRepository
import cn.yingyya.android.toki.data.settings.TokiSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.security.GeneralSecurityException
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Instant

@RunWith(AndroidJUnit4::class)
class AppDataResetterTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var database: TokiDatabase

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(context, TokiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `reset clears accounts settings and recovery key material`() = runBlocking {
        database.accountDao().insert(
            AccountEntity(
                id = "account-id",
                issuer = "Example",
                accountName = "alice",
                fingerprint = "fingerprint",
                secretCipher = byteArrayOf(1, 2, 3),
                secretIv = byteArrayOf(4, 5, 6),
                algorithm = "HmacSHA1",
                digits = 6,
                period = 30,
                createdAt = 0L,
                updatedAt = 0L,
                sortOrder = 0,
            ),
        )
        val namespace = "app-data-reset-${UUID.randomUUID()}"
        val originalCipher = SecretCipher(context, namespace)
        val oldEncrypted = originalCipher.encrypt("account-id", byteArrayOf(1, 2, 3))
        originalCipher.setLockEnabled(true)
        context.getSharedPreferences("${namespace}_secret_cipher", Context.MODE_PRIVATE)
            .edit()
            .putInt("data_key_protection_mode", -1)
            .putString("authenticated_wrapped_data_key_cipher", "not-base64")
            .commit()
        val secretCipher = SecretCipher(context, namespace)
        assertTrue(secretCipher.requiresKeyReset)

        val sensitiveMemoryRegistry = SensitiveMemoryRegistry()
        val clearCount = AtomicInteger()
        val registration = sensitiveMemoryRegistry.register {
            clearCount.incrementAndGet()
        }
        val appLockManager = AppLockManager(
            context = context,
            timeProvider = FakeTimeProvider(),
            sensitiveMemoryRegistry = sensitiveMemoryRegistry,
            secretCipher = secretCipher,
        )
        appLockManager.updateSettings(
            requireUnlock = true,
            autoLockTimeoutSeconds = 45,
        )
        val settingsRepository = FakeSettingsRepository(
            TokiSettings(
                hideCodes = true,
                allowScreenshots = false,
                requireUnlock = true,
                autoLockTimeoutSeconds = 45,
            ),
        )
        val resetter = DefaultAppDataResetter(
            database = database,
            settingsRepository = settingsRepository,
            secretCipher = secretCipher,
            appLockManager = appLockManager,
            sensitiveMemoryRegistry = sensitiveMemoryRegistry,
            ioDispatcher = Dispatchers.Unconfined,
        )

        resetter.reset()

        assertTrue(database.accountDao().getAll().isEmpty())
        assertEquals(TokiSettings(), settingsRepository.state.value)
        assertFalse(appLockManager.locked.value)
        assertFalse(secretCipher.requiresKeyReset)
        assertTrue(secretCipher.sessionUnlocked.value)
        assertTrue(clearCount.get() >= 2)
        assertThrows(GeneralSecurityException::class.java) {
            secretCipher.decrypt("account-id", oldEncrypted)
        }
        registration.close()
    }

    private class FakeSettingsRepository(
        initial: TokiSettings,
    ) : SettingsRepository {
        val state = MutableStateFlow(initial)

        override val settings: Flow<TokiSettings> = state

        override suspend fun setHideCodes(value: Boolean) {
            state.update { it.copy(hideCodes = value) }
        }

        override suspend fun setAllowScreenshots(value: Boolean) {
            state.update { it.copy(allowScreenshots = value) }
        }

        override suspend fun setRequireUnlock(value: Boolean) {
            state.update { it.copy(requireUnlock = value) }
        }

        override suspend fun setAutoLockTimeoutSeconds(value: Int) {
            state.update { it.copy(autoLockTimeoutSeconds = value) }
        }
    }

    private class FakeTimeProvider(
        var elapsedRealtimeMillis: Long = 0L,
    ) : TimeProvider {
        override fun currentTimeMillis(): Long = elapsedRealtimeMillis

        override fun elapsedRealtimeMillis(): Long = elapsedRealtimeMillis

        override fun epochSecond(): Long = elapsedRealtimeMillis / 1_000L

        override fun now(): Instant =
            Instant.fromEpochMilliseconds(elapsedRealtimeMillis)
    }
}
