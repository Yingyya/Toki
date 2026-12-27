package cn.yingyya.android.toki.core.backup

import cn.yingyya.android.toki.core.otp.HmacAlgorithm
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest
import javax.inject.Inject
import kotlin.time.Instant

class BackupBinaryDecoder @Inject constructor() {
    /**
     * 解码已认证的 ACCOUNT 负载
     */
    fun decodeAccount(bytes: ByteArray): BackupAccount {
        var decodedSecret: ByteArray? = null
        try {
            val reader = PayloadReader(bytes, BackupErrorCode.INVALID_ACCOUNT_DATA)
            val version = reader.readUnsignedByte()
            if (version != BackupFormat.PAYLOAD_VERSION.toInt()) {
                throw BackupException(
                    BackupErrorCode.UNSUPPORTED_VERSION,
                    "Unsupported account payload version: $version",
                )
            }

            val issuer = reader.readString(BackupFormat.MAX_ISSUER_BYTES)
            val accountName = reader.readString(BackupFormat.MAX_ACCOUNT_NAME_BYTES)
            val secret = reader.readBytes(BackupFormat.MAX_SECRET_BYTES)
            if (secret.isEmpty()) {
                throw BackupException(
                    BackupErrorCode.INVALID_ACCOUNT_DATA,
                    "Account secret cannot be empty",
                )
            }
            decodedSecret = secret

            val algorithm = when (reader.readUnsignedByte()) {
                1 -> HmacAlgorithm.SHA1
                2 -> HmacAlgorithm.SHA256
                3 -> HmacAlgorithm.SHA512
                else -> throw BackupException(
                    BackupErrorCode.INVALID_ACCOUNT_DATA,
                    "Unknown account algorithm identifier",
                )
            }
            val digits = reader.readUnsignedByte()
            if (digits !in 6..8) {
                throw BackupException(
                    BackupErrorCode.INVALID_ACCOUNT_DATA,
                    "Account digit count is outside the supported range",
                )
            }
            val period = reader.readInt()
            if (period !in 1..3_600) {
                throw BackupException(
                    BackupErrorCode.INVALID_ACCOUNT_DATA,
                    "Account period is outside the supported range",
                )
            }
            val createdAtMillis = reader.readLong()
            val updatedAtMillis = reader.readLong()
            if (createdAtMillis !in 0..updatedAtMillis) {
                throw BackupException(
                    BackupErrorCode.INVALID_ACCOUNT_DATA,
                    "Account timestamps are invalid",
                )
            }
            val sortOrder = reader.readInt()
            reader.skipExtensionBlock()
            reader.requireFullyConsumed()

            val account = BackupAccount(
                issuer = issuer,
                accountName = accountName,
                fingerprint = fingerprint(secret),
                plainSecret = secret,
                algorithm = algorithm,
                digits = digits,
                period = period,
                createdAt = Instant.fromEpochMilliseconds(createdAtMillis),
                updatedAt = Instant.fromEpochMilliseconds(updatedAtMillis),
                sortOrder = sortOrder,
            )
            decodedSecret = null
            return account
        } catch (error: BackupException) {
            decodedSecret?.fill(0)
            throw error
        } catch (error: RuntimeException) {
            decodedSecret?.fill(0)
            throw BackupException(
                BackupErrorCode.INVALID_ACCOUNT_DATA,
                "Malformed account payload",
                error,
            )
        }
    }

    private fun fingerprint(secret: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(secret)
            .joinToString(separator = "") { byte ->
                (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
            }

    private class PayloadReader(
        bytes: ByteArray,
        private val invalidCode: BackupErrorCode,
    ) {
        private val buffer = ByteBuffer.wrap(bytes)

        fun readUnsignedByte(): Int {
            requireRemaining(1)
            return buffer.get().toInt() and 0xFF
        }

        fun readInt(): Int {
            requireRemaining(Int.SIZE_BYTES)
            return buffer.int
        }

        fun readLong(): Long {
            requireRemaining(Long.SIZE_BYTES)
            return buffer.long
        }

        fun readBytes(maxBytes: Int): ByteArray {
            val length = readNonNegativeLength()
            if (length > maxBytes) {
                fail("Length-prefixed field exceeds its maximum size")
            }
            requireRemaining(length)
            return ByteArray(length).also(buffer::get)
        }

        fun readString(maxBytes: Int): String {
            val encoded = readBytes(maxBytes)
            return try {
                Charsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(encoded))
                    .toString()
            } catch (error: CharacterCodingException) {
                throw BackupException(invalidCode, "Backup string is not valid UTF-8", error)
            }
        }

        fun skipExtensionBlock() {
            val length = readNonNegativeLength()
            if (length > buffer.remaining()) {
                fail("Extension block is truncated")
            }
            buffer.position(buffer.position() + length)
        }

        fun requireFullyConsumed() {
            if (buffer.hasRemaining()) {
                fail("Payload contains trailing bytes")
            }
        }

        private fun readNonNegativeLength(): Int {
            val length = readInt()
            if (length < 0) {
                fail("Negative length prefix")
            }
            return length
        }

        private fun requireRemaining(length: Int) {
            if (length < 0 || length > buffer.remaining()) {
                fail("Payload is truncated")
            }
        }

        private fun fail(message: String): Nothing {
            throw BackupException(invalidCode, message)
        }
    }

}
