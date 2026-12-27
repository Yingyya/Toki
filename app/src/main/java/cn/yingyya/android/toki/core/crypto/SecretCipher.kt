/**
 * 管理账号密钥的 Keystore 用户认证绑定、数据密钥包装与兼容迁移。
 */
package cn.yingyya.android.toki.core.crypto

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.UserNotAuthenticatedException
import android.util.Base64
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 表示当前认证密钥或持久化密钥封装已经无法恢复。
 *
 * 此异常只用于密钥材料永久损坏、丢失或被 Keystore 失效的场景；普通认证失败、
 * 用户取消和临时硬件错误不应转换为该异常。
 */
internal class SecretKeyRecoveryRequiredException(
    message: String,
    cause: Throwable? = null,
) : GeneralSecurityException(message, cause)

/**
 * 使用 Android Keystore 保护账号密钥。
 *
 * 账号密钥统一由随机数据密钥进行 AES-GCM 加密。应用锁开启时，数据密钥只通过
 * 要求强生物识别或设备凭据的主密钥封装，且主密钥每次使用都必须完成一次用户
 * 认证；解锁流程通过 `BiometricPrompt.CryptoObject` 解封一次数据密钥，随后可在
 * 当前解锁会话内处理多个账号。应用锁关闭时，数据密钥使用独立的非认证 Keystore
 * 密钥封装，以保持无需解锁即可查看验证码的原有行为。
 */
@Singleton
class SecretCipher private constructor(
    private val context: Context,
    private val configuration: KeyConfiguration,
) {
    /**
     * 隔离生产与测试环境所需的偏好文件及 Keystore 别名配置。
     */
    private data class KeyConfiguration(
        val preferencesName: String,
        val legacyDataKeyAlias: String,
        val deviceWrapKeyAlias: String,
        val authenticatedWrapKeyAlias: String,
    )

    /**
     * 一次等待用户认证的封装或解封操作。
     *
     * @property cipher 已绑定 Keystore 密钥并交给 `BiometricPrompt.CryptoObject` 的密码器。
     * @property decrypting 是否正在解封现有数据密钥；否则正在创建新的认证封装。
     * @property wrappedDataKey 解密时使用的认证封装。
     * @property encryptionIv 加密时生成的 GCM 初始化向量。
     * @property enableLock 本次认证是否用于直接开启应用锁保护。
     */
    internal class AuthenticationRequest(
        internal val cipher: Cipher,
        internal val decrypting: Boolean,
        internal val wrappedDataKey: EncryptedSecret?,
        internal val encryptionIv: ByteArray?,
        internal val enableLock: Boolean,
    )

    /**
     * 通过 Hilt 创建使用生产别名与偏好文件的密钥管理器。
     *
     * @param context 应用上下文，用于访问私有偏好文件和 Android Keystore。
     */
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        context = context,
        configuration = DEFAULT_CONFIGURATION,
    )

    /**
     * 创建使用独立命名空间的密钥管理器，供隔离的仪器测试使用。
     *
     * @param context 应用上下文。
     * @param namespace 测试命名空间；不同命名空间会使用不同的偏好文件和密钥别名。
     */
    internal constructor(
        context: Context,
        namespace: String,
    ) : this(
        context = context,
        configuration = KeyConfiguration(
            preferencesName = "${namespace}_secret_cipher",
            legacyDataKeyAlias = "${namespace}_legacy_data_v1",
            deviceWrapKeyAlias = "${namespace}_device_wrap_v1",
            authenticatedWrapKeyAlias = "${namespace}_auth_wrap_v2",
        ),
    )

    /**
     * 保存包装后数据密钥及初始化向量的私有偏好文件。
     */
    private val preferences = context.getSharedPreferences(
        configuration.preferencesName,
        Context.MODE_PRIVATE,
    )

    /**
     * 访问 Android Keystore 中非导出密钥的入口。
     */
    private val keyStore: KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply {
        load(null)
    }

    /**
     * 保护内存数据密钥、认证状态和应用锁保护模式的锁。
     */
    private val stateLock = Any()

    /**
     * 当前实例是否已经确认密钥材料无法恢复。
     */
    private var keyRecoveryRequired = false

    /**
     * 首次触发恢复状态的底层异常，用于诊断和后续错误传递。
     */
    private var keyRecoveryCause: Throwable? = null

    /**
     * 当前数据密钥的保护模式，初始值来自上一次成功持久化的模式。
     *
     * 损坏的持久化封装不能从构造函数抛出，否则应用会在恢复界面出现前崩溃；
     * 此处捕获后由 [requiresKeyReset] 和后续认证流程统一进入恢复状态。
     */
    private var protectionMode = readProtectionModeSafely()

    /**
     * 当前进程是否已经通过认证封装或解封了数据密钥。
     */
    private var sessionAuthenticated = false

    /**
     * 仅在当前解锁会话内保留的明文数据密钥；锁定时必须覆盖清零。
     */
    private var dataKey: ByteArray? = null

    /**
     * 当前是否已加载可用于账号加解密的数据密钥。
     */
    private val _sessionUnlocked = MutableStateFlow(false)

    init {
        if (keyRecoveryRequired) {
            _sessionUnlocked.value = false
        }
    }

    /**
     * 当前密钥材料是否已经无法通过重新认证恢复。
     */
    internal val requiresKeyReset: Boolean
        get() = synchronized(stateLock) {
            keyRecoveryRequired
        }

    /**
     * 供界面判断是否仍需要完成密钥解锁认证的状态流。
     */
    val sessionUnlocked: StateFlow<Boolean> = _sessionUnlocked.asStateFlow()

    /**
     * 切换应用锁对应的密钥保护模式。
     *
     * 开启应用锁时，如果尚未完成本次认证，会丢弃内存中的无认证数据密钥并使
     * 界面重新进入解锁流程。关闭应用锁时，会先用设备级非认证密钥重新封装当前
     * 数据密钥，使后续进程启动无需认证即可继续读取已有账号；若当前只有认证
     * 封装，则需要再完成一次系统认证后才能完成转换。
     *
     * @param enabled 是否启用与用户认证绑定的密钥保护。
     */
    fun setLockEnabled(enabled: Boolean) {
        synchronized(stateLock) {
            if (keyRecoveryRequired) {
                clearDataKeyLocked()
                return
            }
            try {
                if (enabled) {
                    enableAuthenticatedProtectionLocked()
                } else {
                    disableAuthenticatedProtectionLocked()
                }
            } catch (error: SecretKeyRecoveryRequiredException) {
                markKeyRecoveryRequiredLocked(error)
                clearDataKeyLocked()
            }
        }
    }

    /**
     * 开启与用户认证绑定的数据密钥保护。
     *
     * 保护模式会先持久化再清理内存数据密钥，避免进程在切换途中被终止后，
     * 新实例错误地把尚未来得及认证封装的设备密钥当作无需认证的密钥使用。
     */
    private fun enableAuthenticatedProtectionLocked() {
        if (protectionMode != ProtectionMode.AUTHENTICATED) {
            persistProtectionMode(ProtectionMode.AUTHENTICATED)
            protectionMode = ProtectionMode.AUTHENTICATED
        }

        if (!sessionAuthenticated) {
            clearDataKeyLocked()
        }
        if (readWrappedDataKey(WrapperType.AUTHENTICATED) != null) {
            removeWrappedDataKey(WrapperType.DEVICE)
            retireWrappingKeyIfPresent(configuration.deviceWrapKeyAlias)
        }
    }

    /**
     * 关闭与用户认证绑定的数据密钥保护。
     *
     * 当前会话已经拥有明文数据密钥时，立即重新封装为设备密钥格式。若只剩
     * 认证封装而没有已解锁的数据密钥，则进入待转换模式：界面继续要求完成
     * 一次系统认证，认证成功后再安全地转换为设备密钥格式，绝不会静默生成新
     * 数据密钥而覆盖原有账号。
     */
    private fun disableAuthenticatedProtectionLocked() {
        if (protectionMode == ProtectionMode.DEVICE) {
            val currentKey = loadOrCreateDeviceDataKeyLocked()
            if (currentKey == null) {
                publishSessionUnlockedLocked(false)
                return
            }
            if (readWrappedDataKey(WrapperType.DEVICE) == null) {
                writeWrappedDataKey(
                    type = WrapperType.DEVICE,
                    wrapped = encryptDataKeyWithDeviceKeyLocked(currentKey),
                )
            }
            dataKey = currentKey
            if (readWrappedDataKey(WrapperType.AUTHENTICATED) != null) {
                removeWrappedDataKey(WrapperType.AUTHENTICATED)
            }
            publishSessionUnlockedLocked(true)
            return
        }

        val authenticatedWrapped = readWrappedDataKey(WrapperType.AUTHENTICATED)
        val currentKey = when {
            sessionAuthenticated -> dataKey
            authenticatedWrapped != null -> null
            else -> loadOrCreateDeviceDataKeyLocked()
        }
        if (currentKey == null) {
            persistProtectionMode(ProtectionMode.PENDING_DEVICE)
            protectionMode = ProtectionMode.PENDING_DEVICE
            sessionAuthenticated = false
            clearDataKeyLocked()
            return
        }

        writeWrappedDataKey(
            type = WrapperType.DEVICE,
            wrapped = encryptDataKeyWithDeviceKeyLocked(currentKey),
        )
        persistProtectionMode(ProtectionMode.DEVICE)
        protectionMode = ProtectionMode.DEVICE
        sessionAuthenticated = false
        dataKey = currentKey
        publishSessionUnlockedLocked(true)
        if (authenticatedWrapped != null) {
            removeWrappedDataKey(WrapperType.AUTHENTICATED)
        }
    }

    /**
     * 准备一次需要用户认证的密钥封装或解封操作。
     *
     * 返回的密码器必须放入 `BiometricPrompt.CryptoObject`，并在强生物识别或
     * 设备凭据验证成功后才能用于 [completeAuthentication]。
     *
     * @param enableLock 是否在认证成功后直接建立认证封装；用于首次开启应用锁，
     * 避免验证成功后因保护模式尚未切换而再次要求认证。
     * @return 绑定当前认证主密钥的请求对象。
     * @throws GeneralSecurityException 认证主密钥已被设备安全状态变化永久失效时抛出。
     */
    internal fun prepareAuthentication(
        enableLock: Boolean = false,
    ): AuthenticationRequest {
        synchronized(stateLock) {
            throwIfKeyRecoveryRequiredLocked()
            val wrapped = try {
                readWrappedDataKey(WrapperType.AUTHENTICATED)
            } catch (error: SecretKeyRecoveryRequiredException) {
                markKeyRecoveryRequiredLocked(error)
                throw error
            }
            val wrappingKey = if (
                wrapped == null &&
                protectionMode == ProtectionMode.DEVICE
            ) {
                replaceAuthenticatedWrappingKey()
            } else {
                loadOrCreateAuthenticatedWrappingKey()
            }
            val cipher = Cipher.getInstance(WRAP_TRANSFORMATION)
            return if (wrapped == null) {
                cipher.init(Cipher.ENCRYPT_MODE, wrappingKey)
                AuthenticationRequest(
                    cipher = cipher,
                    decrypting = false,
                    wrappedDataKey = null,
                    encryptionIv = cipher.iv.copyOf(),
                    enableLock = enableLock,
                )
            } else {
                try {
                    cipher.init(
                        Cipher.DECRYPT_MODE,
                        wrappingKey,
                        GCMParameterSpec(GCM_TAG_BITS, wrapped.iv),
                    )
                } catch (error: GeneralSecurityException) {
                    val recoveryError = SecretKeyRecoveryRequiredException(
                        "Unable to initialize authenticated key decryption",
                        error,
                    )
                    markKeyRecoveryRequiredLocked(recoveryError)
                    throw recoveryError
                }
                AuthenticationRequest(
                    cipher = cipher,
                    decrypting = true,
                    wrappedDataKey = wrapped,
                    encryptionIv = null,
                    enableLock = enableLock,
                )
            }
        }
    }

    /**
     * 使用已通过用户认证的密码器完成数据密钥解封或认证封装。
     *
     * @param request 由 [prepareAuthentication] 返回并交给系统认证界面的请求。
     * @param authenticatedCipher 系统认证成功后从 `CryptoObject` 返回的密码器。
     */
    internal fun completeAuthentication(
        request: AuthenticationRequest,
        authenticatedCipher: Cipher,
    ) {
        synchronized(stateLock) {
            val authenticatedWrapped: EncryptedSecret?
            val resultingDataKey = if (request.decrypting) {
                authenticatedWrapped = null
                val wrapped = requireNotNull(request.wrappedDataKey)
                try {
                    authenticatedCipher.updateAAD(DEK_WRAP_AAD)
                    authenticatedCipher.doFinal(wrapped.cipherText).also { decryptedKey ->
                        if (decryptedKey.size != DATA_KEY_SIZE_BYTES) {
                            decryptedKey.fill(0)
                            throw GeneralSecurityException(
                                "Unwrapped data key has an invalid size",
                            )
                        }
                    }
                } catch (error: GeneralSecurityException) {
                    val recoveryError = SecretKeyRecoveryRequiredException(
                        "Unable to unwrap the data key",
                        error,
                    )
                    markKeyRecoveryRequiredLocked(recoveryError)
                    throw recoveryError
                }
            } else {
                val sourceKey = dataKey
                    ?: readWrappedDataKey(WrapperType.DEVICE)?.let {
                        decryptDataKeyWithDeviceKeyLocked(it)
                    }
                    ?: throw SecretKeyRecoveryRequiredException(
                        "No existing data key is available to protect",
                    ).also(::markKeyRecoveryRequiredLocked)
                authenticatedCipher.updateAAD(DEK_WRAP_AAD)
                val encrypted = authenticatedCipher.doFinal(sourceKey)
                authenticatedWrapped = EncryptedSecret(
                    cipherText = encrypted,
                    iv = requireNotNull(request.encryptionIv),
                )
                sourceKey
            }

            val completionMode = if (request.enableLock) {
                ProtectionMode.AUTHENTICATED
            } else {
                protectionMode
            }
            when (completionMode) {
                ProtectionMode.AUTHENTICATED -> {
                    if (authenticatedWrapped != null) {
                        writeWrappedDataKey(
                            type = WrapperType.AUTHENTICATED,
                            wrapped = authenticatedWrapped,
                        )
                    }
                    if (protectionMode != ProtectionMode.AUTHENTICATED) {
                        persistProtectionMode(ProtectionMode.AUTHENTICATED)
                        protectionMode = ProtectionMode.AUTHENTICATED
                    }
                    removeWrappedDataKey(WrapperType.DEVICE)
                    retireWrappingKeyIfPresent(configuration.deviceWrapKeyAlias)
                    sessionAuthenticated = true
                }

                ProtectionMode.PENDING_DEVICE -> {
                    writeWrappedDataKey(
                        type = WrapperType.DEVICE,
                        wrapped = encryptDataKeyWithDeviceKeyLocked(resultingDataKey),
                    )
                    persistProtectionMode(ProtectionMode.DEVICE)
                    protectionMode = ProtectionMode.DEVICE
                    removeWrappedDataKey(WrapperType.AUTHENTICATED)
                    sessionAuthenticated = false
                }

                ProtectionMode.DEVICE -> {
                    if (readWrappedDataKey(WrapperType.DEVICE) == null) {
                        writeWrappedDataKey(
                            type = WrapperType.DEVICE,
                            wrapped = encryptDataKeyWithDeviceKeyLocked(resultingDataKey),
                        )
                    }
                    removeWrappedDataKey(WrapperType.AUTHENTICATED)
                    sessionAuthenticated = false
                }
            }

            dataKey?.takeIf { it !== resultingDataKey }?.fill(0)
            dataKey = resultingDataKey
            publishSessionUnlockedLocked(true)
        }
    }

    /**
     * 清除当前进程中的明文数据密钥并恢复锁定状态。
     */
    fun clearSessionKey() {
        synchronized(stateLock) {
            sessionAuthenticated = false
            clearDataKeyLocked()
        }
    }

    /**
     * 使用当前会话数据密钥加密账号明文密钥。
     *
     * @param accountId 用作附加认证数据的账号唯一标识。
     * @param plainSecret 待加密的明文 TOTP 密钥。
     * @return 带格式版本标记的 AES-GCM 密文与初始化向量。
     * @throws UserNotAuthenticatedException 应用锁开启但当前会话尚未完成用户认证时抛出。
     */
    fun encrypt(
        accountId: String,
        plainSecret: ByteArray,
    ): EncryptedSecret = synchronized(stateLock) {
        encryptWithDataKeyLocked(
            accountId = accountId,
            plainSecret = plainSecret,
            key = requireDataKeyLocked(),
        )
    }

    /**
     * 解密账号明文密钥。
     *
     * 新格式使用当前会话数据密钥；应用锁关闭时仍可读取旧版 Keystore 密码直接
     * 加密的数据。应用锁开启时，旧格式必须先由迁移流程转换为认证保护格式。
     *
     * @param accountId 用作附加认证数据的账号唯一标识。
     * @param encrypted 数据库或备份流程传入的加密密钥块。
     * @return 解密后的明文字节数组，由调用方负责清零。
     * @throws UserNotAuthenticatedException 应用锁开启但当前会话尚未完成用户认证时抛出。
     */
    fun decrypt(
        accountId: String,
        encrypted: EncryptedSecret,
    ): ByteArray = synchronized(stateLock) {
        when {
            isLegacyFormat(encrypted) -> {
                if (protectionMode != ProtectionMode.DEVICE) {
                    throw IllegalStateException(
                        "Legacy account secrets must be migrated before changing key protection",
                    )
                }
                decryptLegacySecretLocked(accountId, encrypted)
            }

            else -> decryptWithDataKeyLocked(
                accountId = accountId,
                encrypted = encrypted,
                key = requireDataKeyLocked(),
            )
        }
    }

    /**
     * 判断加密密钥块是否使用应用旧版的直接 Keystore 加密格式。
     *
     * @param encrypted 准备检查的加密密钥块。
     * @return 使用旧版格式时返回 `true`。
     */
    fun isLegacyFormat(encrypted: EncryptedSecret): Boolean =
        encrypted.iv.size == LEGACY_GCM_IV_SIZE

    /**
     * 将旧版直接 Keystore 加密的账号密钥迁移为当前数据密钥加密格式。
     *
     * @param accountId 用作附加认证数据的账号唯一标识。
     * @param encrypted 旧版加密密钥块。
     * @return 迁移后的新格式；输入已经是新格式时返回 `null`。
     */
    internal fun migrateLegacySecret(
        accountId: String,
        encrypted: EncryptedSecret,
    ): EncryptedSecret? = synchronized(stateLock) {
        if (!isLegacyFormat(encrypted)) return@synchronized null

        val dataKeyForMigration = requireDataKeyLocked()
        val plainSecret = decryptLegacySecretLocked(accountId, encrypted)
        try {
            encryptWithDataKeyLocked(
                accountId = accountId,
                plainSecret = plainSecret,
                key = dataKeyForMigration,
            )
        } finally {
            plainSecret.fill(0)
        }
    }

    /**
     * 为旧数据迁移准备当前会话数据密钥。
     *
     * 应用锁关闭时会按需从设备封装恢复数据密钥，或创建首个随机数据密钥；
     * 应用锁开启但尚未完成用户认证时返回 `false`，调用方必须保留旧数据并等待
     * 正常解锁流程。封装损坏等真实密码学错误仍会向上抛出，避免被误判为未解锁。
     *
     * @return 当前会话已经具备可用于迁移的数据密钥时返回 `true`。
     */
    internal fun prepareDataKeyForMigration(): Boolean = synchronized(stateLock) {
        try {
            requireDataKeyLocked()
            true
        } catch (_: UserNotAuthenticatedException) {
            false
        }
    }

    /**
     * 删除旧版直接加密账号密钥所用的非认证 Keystore 别名。
     *
     * 仅当迁移流程确认数据库中的所有账号都已转换为新格式并成功提交后调用，
     * 避免继续保留可脱离应用锁读取历史密文的长期密钥。
     */
    internal fun retireLegacyDataKey() {
        synchronized(stateLock) {
            retireWrappingKeyIfPresent(configuration.legacyDataKeyAlias)
        }
    }

    /**
     * 删除已不再需要的 Keystore 包装密钥。
     *
     * 调用方必须先成功替换或移除对应的持久化封装，确保删除密钥不会导致当前
     * 数据无法恢复。
     */
    private fun retireWrappingKeyIfPresent(alias: String) {
        try {
            if (keyStore.containsAlias(alias)) {
                keyStore.deleteEntry(alias)
            }
        } catch (error: GeneralSecurityException) {
            Log.w(LOG_TAG, "Failed to retire an unused Keystore wrapping key.", error)
        }
    }

    /**
     * 加载或创建应用锁关闭时使用的数据密钥。
     */
    private fun requireDataKeyLocked(): ByteArray {
        val loaded = dataKey
        if (loaded != null) {
            if (protectionMode != ProtectionMode.DEVICE && !sessionAuthenticated) {
                throw UserNotAuthenticatedException("Authentication is required to use the data key")
            }
            return loaded
        }
        if (protectionMode != ProtectionMode.DEVICE) {
            throw UserNotAuthenticatedException("Authentication is required to use the data key")
        }

        val deviceKey = loadOrCreateDeviceDataKeyLocked()
            ?: throw UserNotAuthenticatedException(
                "Authentication is required to restore the encrypted data key",
            )
        dataKey = deviceKey
        writeWrappedDataKey(
            type = WrapperType.DEVICE,
            wrapped = encryptDataKeyWithDeviceKeyLocked(deviceKey),
        )
        publishSessionUnlockedLocked(true)
        return deviceKey
    }

    /**
     * 加载当前会话或设备封装的数据密钥，不存在时创建新的随机数据密钥。
     */
    private fun loadOrCreateDeviceDataKeyLocked(): ByteArray? {
        dataKey?.let { return it }
        val wrapped = readWrappedDataKey(WrapperType.DEVICE)
        if (wrapped != null) {
            return decryptDataKeyWithDeviceKeyLocked(wrapped)
        }
        if (readWrappedDataKey(WrapperType.AUTHENTICATED) != null) return null
        return generateDataKey()
    }

    /**
     * 获取旧版账号密钥的直接 Keystore 密钥。
     */
    private fun loadOrCreateLegacyDataKey(): SecretKey =
        loadOrCreateUnprotectedKey(configuration.legacyDataKeyAlias)

    /**
     * 获取应用锁关闭时用于封装数据密钥的非认证 Keystore 密钥。
     */
    private fun loadOrCreateDeviceWrappingKey(): SecretKey =
        loadOrCreateUnprotectedKey(configuration.deviceWrapKeyAlias)

    /**
     * 获取或创建要求每次使用都完成强用户认证的密钥封装主密钥。
     */
    private fun loadOrCreateAuthenticatedWrappingKey(): SecretKey {
        val existing = keyStore.getEntry(configuration.authenticatedWrapKeyAlias, null)
        if (existing != null) {
            return (existing as? KeyStore.SecretKeyEntry)?.secretKey
                ?: throw SecretKeyRecoveryRequiredException(
                    "Authenticated wrapping key has an unexpected type",
                )
        }

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE,
        )
        generator.init(
            KeyGenParameterSpec.Builder(
                configuration.authenticatedWrapKeyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(DATA_KEY_SIZE_BYTES * Byte.SIZE_BITS)
                .setUserAuthenticationRequired(true)
                .setUserAuthenticationParameters(
                    0,
                    KeyProperties.AUTH_BIOMETRIC_STRONG or
                        KeyProperties.AUTH_DEVICE_CREDENTIAL,
                )
                // 同时允许设备凭据时，系统会保留 PIN/图案/密码回退而忽略注册失效；
                // 仍显式请求该策略，使仅支持生物识别的实现保持最严格行为。
                .setInvalidatedByBiometricEnrollment(true)
                .build(),
        )
        return generator.generateKey()
    }

    /**
     * 删除并重建没有被任何已存封装引用的认证包装密钥。
     *
     * 在首次开启应用锁或认证封装已不存在时，旧别名不承载任何数据，重建可以
     * 避免复用已被系统永久失效的密钥。
     */
    private fun replaceAuthenticatedWrappingKey(): SecretKey {
        val alias = configuration.authenticatedWrapKeyAlias
        if (keyStore.containsAlias(alias)) {
            keyStore.deleteEntry(alias)
        }
        return loadOrCreateAuthenticatedWrappingKey()
    }

    /**
     * 获取或创建不要求单次用户认证的 AES-GCM Keystore 密钥。
     */
    private fun loadOrCreateUnprotectedKey(alias: String): SecretKey {
        val existing = keyStore.getEntry(alias, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE,
        )
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(DATA_KEY_SIZE_BYTES * Byte.SIZE_BITS)
                .build(),
        )
        return generator.generateKey()
    }

    /**
     * 使用设备级 Keystore 密钥加密数据密钥。
     */
    private fun encryptDataKeyWithDeviceKeyLocked(dataKey: ByteArray): EncryptedSecret {
        val cipher = Cipher.getInstance(WRAP_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, loadOrCreateDeviceWrappingKey())
        cipher.updateAAD(DEK_WRAP_AAD)
        return EncryptedSecret(
            cipherText = cipher.doFinal(dataKey),
            iv = cipher.iv,
        )
    }

    /**
     * 使用设备级 Keystore 密钥解密数据密钥。
     */
    private fun decryptDataKeyWithDeviceKeyLocked(wrapped: EncryptedSecret): ByteArray {
        val cipher = Cipher.getInstance(WRAP_TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            loadOrCreateDeviceWrappingKey(),
            GCMParameterSpec(GCM_TAG_BITS, wrapped.iv),
        )
        cipher.updateAAD(DEK_WRAP_AAD)
        return cipher.doFinal(wrapped.cipherText).also { decryptedKey ->
            if (decryptedKey.size != DATA_KEY_SIZE_BYTES) {
                decryptedKey.fill(0)
                throw GeneralSecurityException("Unwrapped data key has an invalid size")
            }
        }
    }

    /**
     * 使用数据密钥加密账号明文。
     */
    private fun encryptWithDataKeyLocked(
        accountId: String,
        plainSecret: ByteArray,
        key: ByteArray,
    ): EncryptedSecret {
        val cipher = Cipher.getInstance(DATA_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, KeyProperties.KEY_ALGORITHM_AES))
        cipher.updateAAD(accountId.toByteArray(Charsets.UTF_8))
        val iv = cipher.iv
        val versionedIv = ByteArray(iv.size + 1)
        versionedIv[0] = V2_IV_VERSION
        iv.copyInto(versionedIv, destinationOffset = 1)
        return EncryptedSecret(
            cipherText = cipher.doFinal(plainSecret),
            iv = versionedIv,
        )
    }

    /**
     * 使用数据密钥解密新格式账号密文。
     */
    private fun decryptWithDataKeyLocked(
        accountId: String,
        encrypted: EncryptedSecret,
        key: ByteArray,
    ): ByteArray {
        if (encrypted.iv.size != DATA_GCM_IV_SIZE ||
            encrypted.iv[0] != V2_IV_VERSION
        ) {
            throw GeneralSecurityException("Unsupported secret ciphertext format")
        }
        val iv = encrypted.iv.copyOfRange(1, encrypted.iv.size)
        val cipher = Cipher.getInstance(DATA_TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(key, KeyProperties.KEY_ALGORITHM_AES),
            GCMParameterSpec(GCM_TAG_BITS, iv),
        )
        cipher.updateAAD(accountId.toByteArray(Charsets.UTF_8))
        return cipher.doFinal(encrypted.cipherText)
    }

    /**
     * 使用旧版 Keystore 主密钥解密历史账号密文。
     */
    private fun decryptLegacySecretLocked(
        accountId: String,
        encrypted: EncryptedSecret,
    ): ByteArray {
        val cipher = Cipher.getInstance(DATA_TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            loadOrCreateLegacyDataKey(),
            GCMParameterSpec(GCM_TAG_BITS, encrypted.iv),
        )
        cipher.updateAAD(accountId.toByteArray(Charsets.UTF_8))
        return cipher.doFinal(encrypted.cipherText)
    }

    /**
     * 生成新的随机 AES-256 数据密钥。
     */
    private fun generateDataKey(): ByteArray =
        ByteArray(DATA_KEY_SIZE_BYTES).also(SecureRandom()::nextBytes)

    /**
     * 清零并移除当前会话数据密钥。
     */
    private fun clearDataKeyLocked() {
        dataKey?.fill(0)
        dataKey = null
        publishSessionUnlockedLocked(false)
    }

    /**
     * 销毁当前持久化密钥材料，使已有账号密文不可再被解密。
     *
     * 调用方必须先清空账号数据库。偏好文件先成功清空，再删除 Keystore 别名，
     * 避免进程中断后留下指向已删除密钥的保护模式或封装。
     */
    internal fun wipeAllKeyMaterial() {
        synchronized(stateLock) {
            sessionAuthenticated = false
            clearDataKeyLocked()
            val committed = preferences.edit().clear().commit()
            if (!committed) {
                throw GeneralSecurityException("Unable to clear wrapped key material")
            }
            keyRecoveryRequired = false
            keyRecoveryCause = null
            protectionMode = ProtectionMode.DEVICE
            retireWrappingKeyIfPresent(configuration.legacyDataKeyAlias)
            retireWrappingKeyIfPresent(configuration.deviceWrapKeyAlias)
            retireWrappingKeyIfPresent(configuration.authenticatedWrapKeyAlias)
        }
    }

    /**
     * 将数据密钥的会话可用状态发布给界面。
     */
    private fun publishSessionUnlockedLocked(unlocked: Boolean) {
        _sessionUnlocked.value = unlocked
    }

    /**
     * 读取上一次持久化的数据密钥保护模式。
     *
     * 升级前的偏好文件没有模式字段。此时只要存在认证封装，就按认证保护模式
     * 处理，防止新进程在设置尚未同步前通过旧的设备封装绕过认证；其他情况按
     * 原有无需解锁模式处理，以兼容应用锁关闭时的既有用户。
     */
    private fun readProtectionModeSafely(): ProtectionMode =
        try {
            readProtectionMode()
        } catch (error: SecretKeyRecoveryRequiredException) {
            keyRecoveryRequired = true
            keyRecoveryCause = error
            ProtectionMode.AUTHENTICATED
        }

    /**
     * 读取持久化保护模式；调用方负责在首次构造时捕获恢复异常。
     */
    private fun readProtectionMode(): ProtectionMode {
        val storedMode = preferences.getInt(
            PROTECTION_MODE_KEY,
            PROTECTION_MODE_UNSET,
        )
        return when (storedMode) {
            ProtectionMode.DEVICE.storageValue -> ProtectionMode.DEVICE
            ProtectionMode.AUTHENTICATED.storageValue -> ProtectionMode.AUTHENTICATED
            ProtectionMode.PENDING_DEVICE.storageValue -> ProtectionMode.PENDING_DEVICE
            else -> {
                if (readWrappedDataKey(WrapperType.AUTHENTICATED) != null) {
                    ProtectionMode.AUTHENTICATED
                } else {
                    ProtectionMode.DEVICE
                }
            }
        }
    }

    /**
     * 持久化数据密钥保护模式，确保进程重建后仍维持相同的安全边界。
     */
    private fun persistProtectionMode(mode: ProtectionMode) {
        val committed = preferences.edit()
            .putInt(PROTECTION_MODE_KEY, mode.storageValue)
            .commit()
        if (!committed) {
            throw GeneralSecurityException("Unable to persist key protection mode")
        }
    }

    /**
     * 从私有偏好文件读取指定类型的封装数据密钥。
     */
    private fun readWrappedDataKey(type: WrapperType): EncryptedSecret? {
        val cipherText = preferences.getString(type.cipherTextKey, null)
        val iv = preferences.getString(type.ivKey, null)
        if (cipherText == null && iv == null) return null
        if (cipherText == null || iv == null) {
            throw SecretKeyRecoveryRequiredException("Incomplete wrapped data key")
        }
        return try {
            EncryptedSecret(
                cipherText = Base64.decode(cipherText, Base64.NO_WRAP),
                iv = Base64.decode(iv, Base64.NO_WRAP),
            )
        } catch (error: IllegalArgumentException) {
            throw SecretKeyRecoveryRequiredException("Invalid wrapped data key", error)
        }
    }

    /**
     * 在当前持锁状态下拒绝继续使用已经不可恢复的密钥材料。
     */
    private fun throwIfKeyRecoveryRequiredLocked() {
        if (keyRecoveryRequired) {
            throw SecretKeyRecoveryRequiredException(
                message = "Key recovery is required before authentication can continue",
                cause = keyRecoveryCause,
            )
        }
    }

    /**
     * 在当前持锁状态下记录密钥材料永久不可用。
     */
    private fun markKeyRecoveryRequiredLocked(cause: Throwable) {
        keyRecoveryRequired = true
        if (keyRecoveryCause == null) {
            keyRecoveryCause = cause
        }
    }

    /**
     * 将封装数据密钥持久化到私有偏好文件。
     */
    private fun writeWrappedDataKey(
        type: WrapperType,
        wrapped: EncryptedSecret,
    ) {
        val committed = preferences.edit()
            .putString(
                type.cipherTextKey,
                Base64.encodeToString(wrapped.cipherText, Base64.NO_WRAP),
            )
            .putString(
                type.ivKey,
                Base64.encodeToString(wrapped.iv, Base64.NO_WRAP),
            )
            .commit()
        if (!committed) {
            throw GeneralSecurityException("Unable to persist wrapped data key")
        }
    }

    /**
     * 移除指定类型的封装数据密钥。
     */
    private fun removeWrappedDataKey(type: WrapperType) {
        val committed = preferences.edit()
            .remove(type.cipherTextKey)
            .remove(type.ivKey)
            .commit()
        if (!committed) {
            throw GeneralSecurityException("Unable to remove wrapped data key")
        }
    }

    /**
     * 区分设备非认证封装与用户认证封装在偏好文件中的存储键。
     */
    private enum class WrapperType(
        val cipherTextKey: String,
        val ivKey: String,
    ) {
        DEVICE(
            cipherTextKey = "device_wrapped_data_key_cipher",
            ivKey = "device_wrapped_data_key_iv",
        ),
        AUTHENTICATED(
            cipherTextKey = "authenticated_wrapped_data_key_cipher",
            ivKey = "authenticated_wrapped_data_key_iv",
        ),
    }

    /**
     * 数据密钥在持久化存储中的保护阶段。
     */
    private enum class ProtectionMode(
        val storageValue: Int,
    ) {
        /**
         * 使用设备级非认证密钥封装，用于应用锁关闭状态。
         */
        DEVICE(0),

        /**
         * 使用每次操作都需要强认证的主密钥封装或等待首次认证封装。
         */
        AUTHENTICATED(1),

        /**
         * 应用锁已关闭，但仍需完成一次认证才能把认证封装转换为设备封装。
         */
        PENDING_DEVICE(2),
    }

    private companion object {
        /**
         * 输出非致命密钥清理失败时使用的日志标签。
         */
        const val LOG_TAG = "SecretCipher"

        /**
         * Android Keystore 的系统提供程序名称。
         */
        const val ANDROID_KEYSTORE = "AndroidKeyStore"

        /**
         * 用于账号密钥与数据密钥封装的 AES-GCM 转换名称。
         */
        const val DATA_TRANSFORMATION = "AES/GCM/NoPadding"

        /**
         * 用于封装随机数据密钥的 AES-GCM 转换名称。
         */
        const val WRAP_TRANSFORMATION = "AES/GCM/NoPadding"

        /**
         * GCM 认证标签长度。
         */
        const val GCM_TAG_BITS = 128

        /**
         * 随机 AES-256 数据密钥的字节长度。
         */
        const val DATA_KEY_SIZE_BYTES = 32

        /**
         * 旧版 Cipher 默认 GCM IV 的字节长度。
         */
        const val LEGACY_GCM_IV_SIZE = 12

        /**
         * 新格式在 GCM IV 前增加一个版本字节后的总长度。
         */
        const val DATA_GCM_IV_SIZE = LEGACY_GCM_IV_SIZE + 1

        /**
         * 新格式账号密文的版本标记。
         */
        const val V2_IV_VERSION: Byte = 2

        /**
         * 保存数据密钥保护模式的偏好键。
         */
        const val PROTECTION_MODE_KEY = "data_key_protection_mode"

        /**
         * 尚未写入保护模式时使用的哨兵值。
         */
        const val PROTECTION_MODE_UNSET = -1

        /**
         * 数据密钥封装使用的附加认证数据。
         */
        val DEK_WRAP_AAD: ByteArray = "toki.dek.wrap.v2".encodeToByteArray()

        /**
         * 生产环境保留旧版主密钥别名，确保已有账号密钥可以迁移。
         */
        val DEFAULT_CONFIGURATION = KeyConfiguration(
            preferencesName = "toki_secret_cipher",
            legacyDataKeyAlias = "totp_secret_master_key_v1",
            deviceWrapKeyAlias = "totp_secret_device_wrap_v1",
            authenticatedWrapKeyAlias = "totp_secret_auth_wrap_v2",
        )
    }
}
