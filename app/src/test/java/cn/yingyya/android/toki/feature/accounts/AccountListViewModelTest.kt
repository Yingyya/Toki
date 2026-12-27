package cn.yingyya.android.toki.feature.accounts

import androidx.lifecycle.ViewModelStore
import cn.yingyya.android.toki.R
import cn.yingyya.android.toki.core.otp.HmacAlgorithm
import cn.yingyya.android.toki.core.security.SensitiveMemoryRegistry
import cn.yingyya.android.toki.core.time.TimeProvider
import cn.yingyya.android.toki.data.accounts.Account
import cn.yingyya.android.toki.data.accounts.AccountId
import cn.yingyya.android.toki.data.accounts.AccountRepository
import cn.yingyya.android.toki.testing.MainDispatcherRule
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Instant

class AccountListViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val sensitiveMemoryRegistry = SensitiveMemoryRegistry()
    private val timeProvider = FakeTimeProvider(60_000L)
    private val account = Account(
        id = AccountId("account-id"),
        issuer = "Example",
        accountName = "alice",
        fingerprint = "fingerprint",
        secretCipher = byteArrayOf(1),
        secretIv = byteArrayOf(2),
        algorithm = HmacAlgorithm.SHA1,
        digits = 6,
        period = 30,
        createdAt = Instant.fromEpochMilliseconds(0L),
        updatedAt = Instant.fromEpochMilliseconds(0L),
    )
    private val repository = FakeAccountRepository(listOf(account))
    private val viewModelStore = ViewModelStore()
    private lateinit var viewModel: AccountListViewModel

    @Before
    fun setUp() {
        viewModel = AccountListViewModel(
            repository = repository,
            timeProvider = timeProvider,
            sensitiveMemoryRegistry = sensitiveMemoryRegistry,
        )
        viewModelStore.put("account-list", viewModel)
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
    }

    @Test
    fun `sensitive memory clear removes cached codes and forces regeneration`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val firstState = viewModel.uiState.first()

            assertEquals(
                AccountCodeUiState.Available("123456"),
                firstState.accounts.single().codeState,
            )
            assertEquals(1, repository.generateCodeCount.get())

            sensitiveMemoryRegistry.clearAll()
            val refreshedState = viewModel.uiState.first()

            assertEquals(
                AccountCodeUiState.Available("123456"),
                refreshedState.accounts.single().codeState,
            )
            assertEquals(2, repository.generateCodeCount.get())
        }

    @Test
    fun `generation finishing during clear is not written back to cache`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val generationGate = CompletableDeferred<Unit>()
            repository.generationGate = generationGate

            val firstResult = async {
                viewModel.uiState.first()
            }
            repository.generationStarted.await()

            sensitiveMemoryRegistry.clearAll()
            generationGate.complete(Unit)

            assertEquals(
                AccountCodeUiState.Available("123456"),
                firstResult.await().accounts.single().codeState,
            )
            viewModel.uiState.first()
            assertEquals(2, repository.generateCodeCount.get())
        }

    @Test
    fun `generation failure produces unavailable state and retry regenerates the code`() =
        runTest(mainDispatcherRule.testDispatcher) {
            repository.failure = IllegalStateException("cannot decrypt")

            val failedState = viewModel.uiState.first()

            assertEquals(
                AccountCodeUiState.Unavailable(
                    R.string.account_code_generation_failed,
                ),
                failedState.accounts.single().codeState,
            )
            assertEquals(1, repository.generateCodeCount.get())

            viewModel.uiState.first()
            assertEquals(1, repository.generateCodeCount.get())

            repository.failure = null
            viewModel.retryCode(account.id)

            val retriedState = viewModel.uiState.first()
            assertEquals(
                AccountCodeUiState.Available("123456"),
                retriedState.accounts.single().codeState,
            )
            assertEquals(2, repository.generateCodeCount.get())
        }

    @Test
    fun `load failure shows an error and retry subscribes to the repository again`() =
        runTest(mainDispatcherRule.testDispatcher) {
            repository.observeFailure = IllegalStateException("database unavailable")

            val failedState = viewModel.uiState.first()

            assertFalse(failedState.isLoading)
            assertEquals(R.string.account_load_failed, failedState.errorMessageRes)
            assertEquals(1, repository.observeCount.get())

            repository.observeFailure = null
            viewModel.retryLoad()

            val loadedState = viewModel.uiState.first()

            assertFalse(loadedState.isLoading)
            assertEquals(null, loadedState.errorMessageRes)
            assertEquals(listOf(account.id), loadedState.accounts.map { it.id })
            assertEquals(2, repository.observeCount.get())
        }

    private class FakeAccountRepository(
        private val accounts: List<Account>,
    ) : AccountRepository {
        val observeCount = AtomicInteger()
        val generateCodeCount = AtomicInteger()
        val generationStarted = CompletableDeferred<Unit>()
        var generationGate: CompletableDeferred<Unit>? = null
        var observeFailure: Throwable? = null
        var failure: Throwable? = null

        override fun observeAccounts(): Flow<List<Account>> = flow {
            observeCount.incrementAndGet()
            observeFailure?.let { throw it }
            emit(accounts)
        }

        override fun getAllAccounts(): List<Account> = accounts

        override suspend fun addAccount(
            issuer: String,
            accountName: String,
            secretBase32: String,
            algorithm: HmacAlgorithm,
            digits: Int,
            period: Int,
        ): Account = error("不支持的测试操作")

        override suspend fun generateCode(account: Account): String {
            val callNumber = generateCodeCount.incrementAndGet()
            if (callNumber == 1) {
                generationStarted.complete(Unit)
                generationGate?.await()
            }
            failure?.let { throw it }
            return "123456"
        }

        override suspend fun deleteAccount(id: AccountId): Boolean = false

        override suspend fun reorderAccounts(orderedIds: List<AccountId>) = Unit

        override suspend fun updateAccount(account: Account): Boolean = false
    }

    private class FakeTimeProvider(
        var currentTimeMillis: Long,
    ) : TimeProvider {
        override fun currentTimeMillis(): Long = currentTimeMillis

        override fun elapsedRealtimeMillis(): Long = currentTimeMillis

        override fun epochSecond(): Long = currentTimeMillis / 1_000L

        override fun now(): Instant =
            Instant.fromEpochMilliseconds(currentTimeMillis)
    }
}
