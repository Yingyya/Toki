/**
 * 验证 Android Keystore 密钥封装、账号绑定与篡改检测行为。
 */
package cn.yingyya.android.toki.core.crypto

import android.content.Context
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import android.security.keystore.UserNotAuthenticatedException
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.util.UUID
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory

@RunWith(AndroidJUnit4::class)
class SecretCipherTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val namespace = "secret-cipher-test-${UUID.randomUUID()}"
    private val cipher = SecretCipher(context, namespace)

    @Test
    fun `encrypt and decrypt round trip preserves secret`() {
        val accountId = newAccountId()
        val secret = "12345678901234567890".encodeToByteArray()

        val encrypted = cipher.encrypt(accountId, secret)
        val decrypted = cipher.decrypt(accountId, encrypted)

        assertArrayEquals(secret, decrypted)
        assertFalse(secret.contentEquals(encrypted.cipherText))
        assertTrue(encrypted.iv.isNotEmpty())
    }

    @Test
    fun `encrypting the same secret twice uses a fresh iv and ciphertext`() {
        val accountId = newAccountId()
        val secret = byteArrayOf(1, 2, 3, 4, 5)

        val first = cipher.encrypt(accountId, secret)
        val second = cipher.encrypt(accountId, secret)

        assertFalse(first.iv.contentEquals(second.iv))
        assertFalse(first.cipherText.contentEquals(second.cipherText))
        assertArrayEquals(secret, cipher.decrypt(accountId, first))
        assertArrayEquals(secret, cipher.decrypt(accountId, second))
    }

    @Test
    fun `encrypt and decrypt support an empty secret`() {
        val accountId = newAccountId()

        val encrypted = cipher.encrypt(accountId, ByteArray(0))

        assertArrayEquals(
            ByteArray(0),
            cipher.decrypt(accountId, encrypted),
        )
    }

    @Test
    fun `decrypt rejects a different account id`() {
        val encrypted = cipher.encrypt(newAccountId(), byteArrayOf(1, 2, 3))

        assertThrows(GeneralSecurityException::class.java) {
            cipher.decrypt(newAccountId(), encrypted)
        }
    }

    @Test
    fun `decrypt rejects tampered ciphertext`() {
        val accountId = newAccountId()
        val encrypted = cipher.encrypt(accountId, byteArrayOf(1, 2, 3, 4))
        val tampered = encrypted.copy(
            cipherText = encrypted.cipherText.copyOf().also { bytes ->
                bytes[bytes.lastIndex] =
                    (bytes.last().toInt() xor 0x01).toByte()
            },
        )

        assertThrows(GeneralSecurityException::class.java) {
            cipher.decrypt(accountId, tampered)
        }
    }

    @Test
    fun `decrypt rejects tampered iv`() {
        val accountId = newAccountId()
        val encrypted = cipher.encrypt(accountId, byteArrayOf(1, 2, 3, 4))
        val tampered = encrypted.copy(
            iv = encrypted.iv.copyOf().also { bytes ->
                bytes[0] = (bytes[0].toInt() xor 0x01).toByte()
            },
        )
        assertThrows(GeneralSecurityException::class.java) {
            cipher.decrypt(accountId, tampered)
        }
    }

    @Test
    fun `authentication wrapping key requires per use strong authentication`() {
        cipher.prepareAuthentication()
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val key = keyStore.getKey("${namespace}_auth_wrap_v2", null) as SecretKey
        val keyInfo = SecretKeyFactory.getInstance(
            key.algorithm,
            "AndroidKeyStore",
        ).getKeySpec(key, KeyInfo::class.java) as KeyInfo

        assertTrue(keyInfo.isUserAuthenticationRequired)
        assertEquals(0, keyInfo.userAuthenticationValidityDurationSeconds)
        assertEquals(
            KeyProperties.AUTH_BIOMETRIC_STRONG or
                KeyProperties.AUTH_DEVICE_CREDENTIAL,
            keyInfo.userAuthenticationType,
        )
        assertFalse(keyInfo.isInvalidatedByBiometricEnrollment)
    }

    @Test
    fun `enabling lock clears the unauthenticated session key`() {
        cipher.encrypt(newAccountId(), byteArrayOf(1, 2, 3))
        assertTrue(cipher.sessionUnlocked.value)

        cipher.setLockEnabled(true)

        assertFalse(cipher.sessionUnlocked.value)
        assertThrows(UserNotAuthenticatedException::class.java) {
            cipher.encrypt(newAccountId(), byteArrayOf(1, 2, 3))
        }
    }

    @Test
    fun `a new instance restores the device wrapped data key when lock is disabled`() {
        val accountId = newAccountId()
        val secret = byteArrayOf(1, 2, 3, 4, 5)
        val encrypted = cipher.encrypt(accountId, secret)

        val reloaded = SecretCipher(context, namespace)
        val decrypted = reloaded.decrypt(accountId, encrypted)

        assertArrayEquals(secret, decrypted)
        assertTrue(reloaded.sessionUnlocked.value)
        val secondAccountId = newAccountId()
        val secondEncrypted = reloaded.encrypt(secondAccountId, byteArrayOf(6, 7, 8))
        assertArrayEquals(
            byteArrayOf(6, 7, 8),
            cipher.decrypt(secondAccountId, secondEncrypted),
        )
    }

    @Test
    fun `lock protection survives recreation and blocks unauthenticated access`() {
        val accountId = newAccountId()
        val encrypted = cipher.encrypt(accountId, byteArrayOf(1, 2, 3))
        cipher.setLockEnabled(true)

        val reloaded = SecretCipher(context, namespace)
        val authenticationRequest = reloaded.prepareAuthentication()

        assertFalse(reloaded.sessionUnlocked.value)
        assertFalse(authenticationRequest.decrypting)
        assertThrows(UserNotAuthenticatedException::class.java) {
            reloaded.decrypt(accountId, encrypted)
        }
        assertThrows(UserNotAuthenticatedException::class.java) {
            reloaded.encrypt(newAccountId(), byteArrayOf(4, 5, 6))
        }
        assertThrows(java.security.GeneralSecurityException::class.java) {
            authenticationRequest.cipher.doFinal(ByteArray(32))
        }
    }

    @Test
    fun `disabling lock before first authentication restores device access`() {
        val accountId = newAccountId()
        val secret = byteArrayOf(1, 2, 3, 4)
        val encrypted = cipher.encrypt(accountId, secret)
        cipher.setLockEnabled(true)
        assertFalse(cipher.sessionUnlocked.value)

        cipher.setLockEnabled(false)

        assertTrue(cipher.sessionUnlocked.value)
        assertArrayEquals(secret, cipher.decrypt(accountId, encrypted))
    }

    @Test
    fun `preparing to enable lock keeps current session usable until authentication succeeds`() {
        val accountId = newAccountId()
        val secret = byteArrayOf(1, 2, 3, 4)
        val encrypted = cipher.encrypt(accountId, secret)

        val request = cipher.prepareAuthentication(enableLock = true)

        assertTrue(request.enableLock)
        assertTrue(cipher.sessionUnlocked.value)
        assertArrayEquals(secret, cipher.decrypt(accountId, encrypted))
        assertThrows(java.security.GeneralSecurityException::class.java) {
            request.cipher.doFinal(secret)
        }
    }

    @Test
    fun `corrupted wrapped key enters a recoverable state without crashing construction`() {
        val namespace = "secret-cipher-recovery-${UUID.randomUUID()}"
        val initial = SecretCipher(context, namespace)
        initial.encrypt(newAccountId(), byteArrayOf(1, 2, 3))
        initial.setLockEnabled(true)
        val preferences = context.getSharedPreferences(
            "${namespace}_secret_cipher",
            Context.MODE_PRIVATE,
        )
        assertTrue(
            preferences.edit()
                .putInt("data_key_protection_mode", -1)
                .putString("authenticated_wrapped_data_key_cipher", "not-base64")
                .commit(),
        )

        val reloaded = SecretCipher(context, namespace)

        assertTrue(reloaded.requiresKeyReset)
        assertThrows(SecretKeyRecoveryRequiredException::class.java) {
            reloaded.prepareAuthentication()
        }
        reloaded.setLockEnabled(true)
        assertFalse(reloaded.sessionUnlocked.value)
    }

    @Test
    fun `wiping key material invalidates existing ciphertext and restores device mode`() {
        val namespace = "secret-cipher-wipe-${UUID.randomUUID()}"
        val initial = SecretCipher(context, namespace)
        val oldAccountId = newAccountId()
        val oldEncrypted = initial.encrypt(oldAccountId, byteArrayOf(1, 2, 3, 4))
        initial.setLockEnabled(true)

        initial.wipeAllKeyMaterial()

        assertFalse(initial.requiresKeyReset)
        val preferences = context.getSharedPreferences(
            "${namespace}_secret_cipher",
            Context.MODE_PRIVATE,
        )
        assertTrue(preferences.all.isEmpty())
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        assertFalse(keyStore.containsAlias("${namespace}_legacy_data_v1"))
        assertFalse(keyStore.containsAlias("${namespace}_device_wrap_v1"))
        assertFalse(keyStore.containsAlias("${namespace}_auth_wrap_v2"))

        val reloaded = SecretCipher(context, namespace)
        assertThrows(GeneralSecurityException::class.java) {
            reloaded.decrypt(oldAccountId, oldEncrypted)
        }

        val newAccountId = newAccountId()
        val newSecret = byteArrayOf(5, 6, 7, 8)
        val newEncrypted = reloaded.encrypt(newAccountId, newSecret)
        assertArrayEquals(newSecret, reloaded.decrypt(newAccountId, newEncrypted))
    }

    private fun newAccountId(): String =
        "test-${UUID.randomUUID()}"
}
