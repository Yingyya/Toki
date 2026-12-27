package cn.yingyya.android.toki.feature.add

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import cn.yingyya.android.toki.R
import cn.yingyya.android.toki.core.otp.HmacAlgorithm
import cn.yingyya.android.toki.core.otp.InvalidOTPAuthException
import cn.yingyya.android.toki.core.otp.OTPAuthErrorCode
import cn.yingyya.android.toki.data.accounts.Account
import cn.yingyya.android.toki.data.accounts.AccountId
import cn.yingyya.android.toki.data.accounts.AccountRepository
import cn.yingyya.android.toki.data.accounts.DuplicateAccountException
import cn.yingyya.android.toki.testing.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddAccountViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeAccountRepository()
    private val viewModel = AddAccountViewModel(repository)

    @Test
    fun `manual form requires issuer account name and enough secret characters`() {
        assertFalse(viewModel.canSubmit)

        fillManualForm(secret = "ABCDEFGHIJKLMNO-----====")

        assertFalse(viewModel.canSubmit)

        viewModel.secret.setTextAndPlaceCursorAtEnd("ABCDEFGHIJKLMNOP====-")

        assertTrue(viewModel.canSubmit)
    }

    @Test
    fun `successful manual add uses selected options and resets the form`() =
        runTest(mainDispatcherRule.testDispatcher) {
            fillManualForm()
            viewModel.selectedAlgorithmIndex = 1
            viewModel.digits = 8
            viewModel.selectedPeriodIndex = 4

            viewModel.addManualAccount()
            advanceUntilIdle()

            assertEquals(
                AddRequest(
                    issuer = "GitHub",
                    accountName = "alice@example.com",
                    secretBase32 = "JBSWY3DPEHPK3PXP",
                    algorithm = HmacAlgorithm.SHA256,
                    digits = 8,
                    period = 60,
                ),
                repository.requests.single(),
            )
            assertEquals(
                AddAccountEvent.ShowToast(R.string.add_account_success),
                viewModel.events.first(),
            )
            assertTrue(viewModel.serviceName.text.isEmpty())
            assertTrue(viewModel.accountName.text.isEmpty())
            assertTrue(viewModel.secret.text.isEmpty())
            assertEquals(0, viewModel.selectedAlgorithmIndex)
            assertEquals(6, viewModel.digits)
            assertEquals(AddAccountViewModel.DefaultPeriodIndex, viewModel.selectedPeriodIndex)
        }

    @Test
    fun `manual add preserves service name spaces and trims surrounding whitespace`() =
        runTest(mainDispatcherRule.testDispatcher) {
            viewModel.serviceName.setTextAndPlaceCursorAtEnd("  Google  Cloud  ")
            viewModel.accountName.setTextAndPlaceCursorAtEnd("  alice@example.com  ")
            viewModel.secret.setTextAndPlaceCursorAtEnd("JBSWY3DPEHPK3PXP")

            viewModel.addManualAccount()
            advanceUntilIdle()

            assertEquals(
                AddRequest(
                    issuer = "Google  Cloud",
                    accountName = "alice@example.com",
                    secretBase32 = "JBSWY3DPEHPK3PXP",
                    algorithm = HmacAlgorithm.SHA1,
                    digits = 6,
                    period = 30,
                ),
                repository.requests.single(),
            )
        }

    @Test
    fun `duplicate manual account reports an error and preserves the form`() =
        runTest(mainDispatcherRule.testDispatcher) {
            fillManualForm()
            repository.failure = DuplicateAccountException()

            viewModel.addManualAccount()
            advanceUntilIdle()

            assertEquals(
                AddAccountEvent.ShowToast(R.string.account_already_exists),
                viewModel.events.first(),
            )
            assertEquals("GitHub", viewModel.serviceName.text.toString())
            assertEquals("alice@example.com", viewModel.accountName.text.toString())
            assertEquals("JBSWY3DPEHPK3PXP", viewModel.secret.text.toString())
        }

    @Test
    fun `invalid OTP data and unexpected repository errors show distinct messages`() {
        runTest(mainDispatcherRule.testDispatcher) {
            fillManualForm()
            repository.failure = InvalidOTPAuthException(
                OTPAuthErrorCode.INVALID_SECRET,
            )

            viewModel.addManualAccount()
            advanceUntilIdle()

            assertEquals(
                AddAccountEvent.ShowToast(R.string.add_account_invalid_otp),
                viewModel.events.first(),
            )

            repository.failure = IllegalStateException("disk full")
            viewModel.addManualAccount()
            advanceUntilIdle()

            assertEquals(
                AddAccountEvent.ShowToast(R.string.add_account_failed),
                viewModel.events.first(),
            )
        }
    }

    @Test
    fun `valid QR uri adds the parsed account and finishes`() =
        runTest(mainDispatcherRule.testDispatcher) {
            var result: QRCodeAddResult? = null
            viewModel.addQRCodeAccount(
                "otpauth://totp/Example%3Aalice" +
                    "?secret=MZXW6YTBOI======" +
                    "&algorithm=SHA256&digits=8&period=45",
            ) {
                result = it
            }
            advanceUntilIdle()

            assertEquals(
                AddRequest(
                    issuer = "Example",
                    accountName = "alice",
                    secretBase32 = "MZXW6YTBOI",
                    algorithm = HmacAlgorithm.SHA256,
                    digits = 8,
                    period = 45,
                ),
                repository.requests.single(),
            )
            assertEquals(
                AddAccountEvent.ShowToast(R.string.add_account_success),
                viewModel.events.first(),
            )
            assertEquals(AddAccountEvent.Finish, viewModel.events.first())
            assertEquals(QRCodeAddResult.Added, result)
        }

    @Test
    fun `valid external otpauth uri requires confirmation before adding`() =
        runTest(mainDispatcherRule.testDispatcher) {
            viewModel.prepareExternalOtpAuthUri(
                "otpauth://totp/Example%3Aalice" +
                    "?secret=MZXW6YTBOI======" +
                    "&issuer=External&algorithm=SHA512&digits=8&period=60",
            )

            assertEquals(
                ExternalOtpAuthPreview(
                    issuer = "External",
                    accountName = "alice",
                    algorithm = HmacAlgorithm.SHA512,
                    digits = 8,
                    period = 60,
                ),
                viewModel.externalOtpAuthPreview.value,
            )
            assertTrue(repository.requests.isEmpty())

            viewModel.confirmExternalOtpAuth()
            advanceUntilIdle()

            assertEquals(
                AddRequest(
                    issuer = "External",
                    accountName = "alice",
                    secretBase32 = "MZXW6YTBOI",
                    algorithm = HmacAlgorithm.SHA512,
                    digits = 8,
                    period = 60,
                ),
                repository.requests.single(),
            )
            assertEquals(
                AddAccountEvent.ShowToast(R.string.add_account_success),
                viewModel.events.first(),
            )
            assertEquals(AddAccountEvent.Finish, viewModel.events.first())
            assertNull(viewModel.externalOtpAuthPreview.value)
        }

    @Test
    fun `canceling an external preview clears it without adding`() =
        runTest(mainDispatcherRule.testDispatcher) {
            viewModel.prepareExternalOtpAuthUri(
                "otpauth://totp/Example%3Aalice" +
                    "?secret=MZXW6YTBOI======",
            )
            assertNotNull(viewModel.externalOtpAuthPreview.value)

            viewModel.cancelExternalOtpAuth()
            advanceUntilIdle()

            assertNull(viewModel.externalOtpAuthPreview.value)
            assertTrue(repository.requests.isEmpty())
        }

    @Test
    fun `duplicate external account keeps its toast feedback after confirmation`() =
        runTest(mainDispatcherRule.testDispatcher) {
            viewModel.prepareExternalOtpAuthUri(
                "otpauth://totp/Example%3Aalice" +
                    "?secret=MZXW6YTBOI======",
            )
            repository.failure = DuplicateAccountException()
            val events = mutableListOf<AddAccountEvent>()
            val collectJob = collectEvents(events)

            viewModel.confirmExternalOtpAuth()
            advanceUntilIdle()

            assertEquals(
                listOf(AddAccountEvent.ShowToast(R.string.account_already_exists)),
                events,
            )
            assertNull(viewModel.externalOtpAuthPreview.value)
            collectJob.cancel()
        }

    @Test
    fun `invalid QR uri reports an invalid code without calling the repository`() =
        runTest(mainDispatcherRule.testDispatcher) {
            var result: QRCodeAddResult? = null
            viewModel.addQRCodeAccount("https://example.com/not-otp") {
                result = it
            }
            advanceUntilIdle()

            assertEquals(
                AddAccountEvent.ShowToast(R.string.add_account_invalid_qr_content),
                viewModel.events.first(),
            )
            assertTrue(repository.requests.isEmpty())
            assertEquals(QRCodeAddResult.Failed, result)
        }

    @Test
    fun `unsupported external otpauth uri reports an invalid link without a preview`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val events = mutableListOf<AddAccountEvent>()
            val collectJob = collectEvents(events)

            viewModel.prepareExternalOtpAuthUri(
                "otpauth://hotp/Example%3Aalice?secret=MZXW6YTBOI&counter=0",
            )
            advanceUntilIdle()

            assertEquals(
                listOf(AddAccountEvent.ShowToast(R.string.add_account_invalid_link)),
                events,
            )
            assertNull(viewModel.externalOtpAuthPreview.value)
            assertTrue(repository.requests.isEmpty())
            collectJob.cancel()
        }

    @Test
    fun `duplicate QR account returns duplicate without toast or finishing`() =
        runTest(mainDispatcherRule.testDispatcher) {
            repository.failure = DuplicateAccountException()
            var result: QRCodeAddResult? = null
            val events = mutableListOf<AddAccountEvent>()
            val collectJob = collectEvents(events)

            viewModel.addQRCodeAccount(
                "otpauth://totp/Example%3Aalice" +
                    "?secret=MZXW6YTBOI======",
            ) {
                result = it
            }
            advanceUntilIdle()

            assertEquals(QRCodeAddResult.Duplicate, result)
            assertTrue(events.isEmpty())
            assertEquals(1, repository.requests.size)
            collectJob.cancel()
        }

    @Test
    fun `failed QR add returns failed with feedback so another scan can retry`() =
        runTest(mainDispatcherRule.testDispatcher) {
            repository.failure = IllegalStateException("disk full")
            var result: QRCodeAddResult? = null
            val events = mutableListOf<AddAccountEvent>()
            val collectJob = collectEvents(events)

            viewModel.addQRCodeAccount(
                "otpauth://totp/Example%3Aalice" +
                    "?secret=MZXW6YTBOI======",
            ) {
                result = it
            }
            advanceUntilIdle()

            assertEquals(QRCodeAddResult.Failed, result)
            assertEquals(
                listOf(AddAccountEvent.ShowToast(R.string.add_account_failed)),
                events,
            )
            collectJob.cancel()
        }

    private fun fillManualForm(
        secret: String = "JBSWY3DPEHPK3PXP",
    ) {
        viewModel.serviceName.setTextAndPlaceCursorAtEnd("GitHub")
        viewModel.accountName.setTextAndPlaceCursorAtEnd("alice@example.com")
        viewModel.secret.setTextAndPlaceCursorAtEnd(secret)
    }

    private fun TestScope.collectEvents(
        events: MutableList<AddAccountEvent>,
    ): Job = backgroundScope.launch(
        UnconfinedTestDispatcher(testScheduler),
    ) {
        viewModel.events.collect { event ->
            events += event
        }
    }

    private data class AddRequest(
        val issuer: String,
        val accountName: String,
        val secretBase32: String,
        val algorithm: HmacAlgorithm,
        val digits: Int,
        val period: Int,
    )

    private class FakeAccountRepository : AccountRepository {
        val requests = mutableListOf<AddRequest>()
        var failure: Throwable? = null

        override fun observeAccounts(): Flow<List<Account>> = flowOf(emptyList())

        override fun getAllAccounts(): List<Account> = emptyList()

        override suspend fun addAccount(
            issuer: String,
            accountName: String,
            secretBase32: String,
            algorithm: HmacAlgorithm,
            digits: Int,
            period: Int,
        ): Account {
            val request = AddRequest(
                issuer = issuer,
                accountName = accountName,
                secretBase32 = secretBase32,
                algorithm = algorithm,
                digits = digits,
                period = period,
            )
            requests += request
            failure?.let { throw it }
            return Account(
                id = AccountId("id"),
                issuer = issuer,
                accountName = accountName,
                fingerprint = "fingerprint",
                secretCipher = byteArrayOf(1),
                secretIv = byteArrayOf(2),
                algorithm = algorithm,
                digits = digits,
                period = period,
                createdAt = kotlin.time.Instant.fromEpochMilliseconds(0),
                updatedAt = kotlin.time.Instant.fromEpochMilliseconds(0),
            )
        }

        override suspend fun generateCode(account: Account): String =
            error("不支持的测试操作")

        override suspend fun deleteAccount(id: AccountId): Boolean = false

        override suspend fun reorderAccounts(orderedIds: List<AccountId>) = Unit

        override suspend fun updateAccount(account: Account): Boolean = false
    }
}
