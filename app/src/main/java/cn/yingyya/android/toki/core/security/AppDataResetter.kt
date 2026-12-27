package cn.yingyya.android.toki.core.security

import cn.yingyya.android.toki.core.coroutines.IODispatcher
import cn.yingyya.android.toki.core.crypto.SecretCipher
import cn.yingyya.android.toki.data.database.TokiDatabase
import cn.yingyya.android.toki.data.settings.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 在应用锁密钥无法恢复时清除本机全部账号、设置和密钥材料。
 */
interface AppDataResetter {
    /**
     * 不可逆地清除本机数据，并恢复到首次安装后的空白状态。
     */
    suspend fun reset()
}

/**
 * 通过 Room、DataStore 和 Keystore 完成应用内数据重置。
 */
class DefaultAppDataResetter @Inject constructor(
    private val database: TokiDatabase,
    private val settingsRepository: SettingsRepository,
    private val secretCipher: SecretCipher,
    private val appLockManager: AppLockManager,
    private val sensitiveMemoryRegistry: SensitiveMemoryRegistry,
    @IODispatcher private val ioDispatcher: CoroutineDispatcher,
) : AppDataResetter {
    /**
     * 防止界面的重复点击并发执行多次重置。
     */
    private val resetMutex = Mutex()

    override suspend fun reset() {
        resetMutex.withLock {
            withContext(NonCancellable) {
                sensitiveMemoryRegistry.clearAll()
                withContext(ioDispatcher) {
                    database.clearAllTables()
                    settingsRepository.setRequireUnlock(false)
                    settingsRepository.setHideCodes(false)
                    settingsRepository.setAllowScreenshots(true)
                    settingsRepository.setAutoLockTimeoutSeconds(
                        AppLockTimeout.DEFAULT_SECONDS,
                    )
                    secretCipher.wipeAllKeyMaterial()
                }
                appLockManager.resetAfterDataWipe()
                sensitiveMemoryRegistry.clearAll()
            }
        }
    }
}

/**
 * 将数据重置能力绑定给应用锁界面使用。
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class AppDataResetterModule {
    @Binds
    @Singleton
    abstract fun bindAppDataResetter(
        implementation: DefaultAppDataResetter,
    ): AppDataResetter
}
