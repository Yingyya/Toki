package cn.yingyya.android.toki.feature.accounts

import androidx.lifecycle.viewModelScope
import cn.yingyya.android.toki.R
import cn.yingyya.android.toki.core.security.SensitiveMemoryRegistry
import cn.yingyya.android.toki.core.time.TimeProvider
import cn.yingyya.android.toki.core.ui.BaseEventViewModel
import cn.yingyya.android.toki.data.accounts.Account
import cn.yingyya.android.toki.data.accounts.AccountId
import cn.yingyya.android.toki.data.accounts.AccountRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.milliseconds

/**
 * 管理账号列表与当前时间步长内的验证码缓存。
 *
 * 验证码只作为短期显示数据存在，应用锁触发清理后会立即丢弃，并在重新进入
 * 可查看验证码的界面时按需重新生成。
 */
@HiltViewModel
class AccountListViewModel @Inject constructor(
    private val repository: AccountRepository,
    private val timeProvider: TimeProvider,
    private val sensitiveMemoryRegistry: SensitiveMemoryRegistry,
) : BaseEventViewModel<AccountListEvent>() {
    private data class CachedCode(
        val step: Long,
        val state: AccountCodeUiState,
    )

    private sealed interface AccountLoadState {
        data object Failed : AccountLoadState
        data class Loaded(val accounts: List<Account>) : AccountLoadState
    }

    /**
     * 同时保护验证码缓存及其代次校验后的写回。
     */
    private val codeCacheLock = Any()

    /**
     * 仅保存当前时间步长内已经生成的验证码，应用锁清理后会整体丢弃。
     */
    private val codeCache = mutableMapOf<AccountId, CachedCode>()
    private val deletingAccountIds = mutableSetOf<AccountId>()
    private val codeRetryVersion = MutableStateFlow(0L)
    private val loadRetryVersion = MutableStateFlow(0L)
    private val sensitiveMemoryRegistration = sensitiveMemoryRegistry.register {
        clearSensitiveMemory()
    }

    val nowMillis = flow {
        while (true) {
            val now = timeProvider.currentTimeMillis()
            emit(now)
            delay((1_000L - now % 1_000L).milliseconds)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = timeProvider.currentTimeMillis()
    )

    /**
     * 账号列表界面状态流。
     *
     * 此流不使用 `stateIn`，ViewModel 因此不会保留最后一份包含验证码的快照；
     * 界面离开组合后，验证码状态可随收集协程一并释放。
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val accountLoadState: Flow<AccountLoadState> = loadRetryVersion.flatMapLatest {
        repository.observeAccounts()
            .map<List<Account>, AccountLoadState>(AccountLoadState::Loaded)
            .catch { emit(AccountLoadState.Failed) }
    }

    val uiState: Flow<AccountListUiState> = combine(
        accountLoadState,
        nowMillis,
        codeRetryVersion,
    ) { loadState, now, _ ->
        when (loadState) {
            AccountLoadState.Failed -> AccountListUiState(
                isLoading = false,
                errorMessageRes = R.string.account_load_failed,
            )

            is AccountLoadState.Loaded -> loadedState(
                accounts = loadState.accounts,
                now = now,
            )
        }
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    private suspend fun loadedState(
        accounts: List<Account>,
        now: Long,
    ): AccountListUiState {
        val activeIds = accounts.mapTo(HashSet(accounts.size)) { it.id }
        synchronized(codeCacheLock) {
            codeCache.keys.retainAll(activeIds)
        }

        val items = ArrayList<AccountListItemUiState>(accounts.size)
        for (account in accounts) {
            items += AccountListItemUiState(
                id = account.id,
                issuer = account.issuer,
                accountName = account.accountName,
                periodSeconds = account.period,
                digits = account.digits,
                codeState = codeFor(account, now),
            )
        }

        return AccountListUiState(
            accounts = items,
            isLoading = false,
        )
    }

    fun deleteAccount(id: AccountId) {
        if (!deletingAccountIds.add(id)) return

        viewModelScope.launch {
            try {
                if (repository.deleteAccount(id)) {
                    synchronized(codeCacheLock) {
                        codeCache.remove(id)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                sendEvent(AccountListEvent.ShowError(R.string.account_delete_failed))
            } finally {
                deletingAccountIds.remove(id)
            }
        }
    }

    /**
     * 清除指定账号在当前时间步长内的失败状态并立即重试验证码生成。
     *
     * @param id 需要重试验证码生成的账号标识。
     */
    fun retryCode(id: AccountId) {
        synchronized(codeCacheLock) {
            codeCache.remove(id)
        }
        codeRetryVersion.update { it + 1L }
    }

    /**
     * 重新订阅账号数据源，用于从数据库读取失败的状态恢复。
     */
    fun retryLoad() {
        loadRetryVersion.update { it + 1L }
    }

    /**
     * 注销清理回调并清除本 ViewModel 持有的敏感内存数据。
     */
    override fun onCleared() {
        sensitiveMemoryRegistration.close()
        clearSensitiveMemory()
        super.onCleared()
    }

    private suspend fun codeFor(account: Account, now: Long): AccountCodeUiState {
        val periodMillis = account.period.coerceAtLeast(1) * 1_000L
        val step = now / periodMillis
        val generation = sensitiveMemoryRegistry.currentGeneration()

        val cached = synchronized(codeCacheLock) {
            codeCache[account.id]
        }
        if (cached != null && cached.step == step) {
            return cached.state
        }

        val codeState = generate(account)
        synchronized(codeCacheLock) {
            if (sensitiveMemoryRegistry.currentGeneration() == generation) {
                codeCache[account.id] = CachedCode(
                    step = step,
                    state = codeState,
                )
            }
        }
        return codeState
    }

    /**
     * 丢弃全部验证码缓存，使锁定期间和清理后不再保留验证码引用。
     */
    private fun clearSensitiveMemory() {
        synchronized(codeCacheLock) {
            codeCache.clear()
        }
    }

    private suspend fun generate(account: Account): AccountCodeUiState =
        try {
            AccountCodeUiState.Available(repository.generateCode(account))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            AccountCodeUiState.Unavailable(
                messageRes = R.string.account_code_generation_failed,
            )
        }
}
