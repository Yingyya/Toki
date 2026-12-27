package cn.yingyya.android.toki.core.otp

import java.io.ByteArrayOutputStream
import java.net.URI
import java.net.URISyntaxException
import java.nio.charset.StandardCharsets
import java.util.Locale

object OTPParser {
    private const val MAX_URI_LENGTH = 4096
    private const val MAX_LABEL_LENGTH = 128
    private const val MAX_SECRET_LENGTH = 512

    fun parse(raw: String): OTPAuthUri {
        val value = raw.trim()
        if (value.isEmpty()) {
            invalid(OTPAuthErrorCode.EMPTY)
        }

        if (value.length > MAX_URI_LENGTH) {
            invalid(OTPAuthErrorCode.URI_TOO_LONG)
        }

        if (value.startsWith("otpauth-migration://", ignoreCase = true)) {
            invalid(OTPAuthErrorCode.UNSUPPORTED_MIGRATION)
        }

        val uri = try {
            URI(value)
        } catch (_: URISyntaxException) {
            invalid(OTPAuthErrorCode.NOT_OTP_AUTH)
        }

        validateUri(uri)

        val label = decodeComponent(
            uri.rawPath.orEmpty().removePrefix("/")
        ).trim()

        if (label.isEmpty()) {
            invalid(OTPAuthErrorCode.MISSING_LABEL)
        }

        if (label.length > MAX_LABEL_LENGTH) {
            invalid(OTPAuthErrorCode.INVALID_LABEL)
        }

        val params = parseQuery(uri.rawQuery)

        val (labelIssuer, accountName) = parseLabel(label)

        val issuer = params["issuer"]
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: labelIssuer.orEmpty()

        if (issuer.length > MAX_LABEL_LENGTH) {
            invalid(OTPAuthErrorCode.INVALID_LABEL)
        }

        val secret = normalizeSecret(params["secret"].orEmpty())

        if (secret.isEmpty()) {
            invalid(OTPAuthErrorCode.MISSING_SECRET)
        }

        return OTPAuthUri(
            issuer = issuer,
            accountName = accountName,
            secret = secret,
            algorithm = parseAlgorithm(params["algorithm"]),
            digits = parseInt(
                params["digits"],
                default = 6,
                min = 6,
                max = 8,
                error = OTPAuthErrorCode.INVALID_DIGITS,
            ),
            period = parseInt(
                params["period"],
                default = 30,
                min = 1,
                max = 3600,
                error = OTPAuthErrorCode.INVALID_PERIOD,
            ),
        )
    }

    private fun validateUri(uri: URI) {
        if (!uri.scheme.equals("otpauth", ignoreCase = true)) {
            invalid(OTPAuthErrorCode.NOT_OTP_AUTH)
        }

        if (!uri.rawAuthority.equals("totp", ignoreCase = true)) {
            invalid(OTPAuthErrorCode.UNSUPPORTED_TYPE)
        }

        if (uri.rawQuery == null ||
            uri.rawPath.isNullOrEmpty() ||
            uri.rawFragment != null
        ) {
            invalid(OTPAuthErrorCode.NOT_OTP_AUTH)
        }
    }

    private fun parseLabel(label: String): Pair<String?, String> {
        val separator = label.indexOf(':')

        if (separator == -1) {
            return null to label
        }

        val issuer = label.substring(0, separator).trim()
        val accountName = label.substring(separator + 1).trim()

        if (accountName.isEmpty()) {
            invalid(OTPAuthErrorCode.MISSING_LABEL)
        }

        return issuer.takeIf { it.isNotEmpty() } to accountName
    }

    private fun normalizeSecret(raw: String): String {
        if (raw.length > MAX_SECRET_LENGTH) {
            invalid(OTPAuthErrorCode.INVALID_SECRET)
        }

        val secret = buildString(raw.length) {
            for (char in raw) {
                when {
                    char.isWhitespace() || char == '-' || char == '=' -> Unit
                    else -> append(char.uppercaseChar())
                }
            }
        }

        if (secret.isEmpty()) return ""

        if (secret.any { it !in 'A'..'Z' && it !in '2'..'7' }) {
            invalid(OTPAuthErrorCode.INVALID_SECRET)
        }

        return secret
    }

    private fun parseAlgorithm(raw: String?): HmacAlgorithm {
        return when (raw?.trim()?.uppercase(Locale.ROOT)) {
            null, "", "SHA1" -> HmacAlgorithm.SHA1
            "SHA256" -> HmacAlgorithm.SHA256
            "SHA512" -> HmacAlgorithm.SHA512
            else -> invalid(OTPAuthErrorCode.INVALID_ALGORITHM)
        }
    }

    private fun parseInt(
        raw: String?,
        default: Int,
        min: Int,
        max: Int,
        error: OTPAuthErrorCode,
    ): Int {
        if (raw == null) return default

        val value = raw.toIntOrNull()
            ?: invalid(error)

        if (value !in min..max) {
            invalid(error)
        }

        return value
    }

    private fun parseQuery(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrEmpty()) {
            return emptyMap()
        }

        val params = HashMap<String, String>()

        var start = 0

        while (start <= rawQuery.length) {
            val end = rawQuery.indexOf('&', start)
                .let { if (it == -1) rawQuery.length else it }

            if (end > start) {
                val separator = rawQuery.indexOf('=', start)
                    .takeIf { it in start until end }
                    ?: end

                val key = decodeComponent(
                    rawQuery.substring(start, separator)
                ).lowercase(Locale.ROOT)

                val value = decodeComponent(
                    rawQuery.substring(
                        if (separator < end) separator + 1 else end,
                        end,
                    )
                )

                if (key.isNotEmpty()) {
                    if (params.containsKey(key)) {
                        invalid(OTPAuthErrorCode.NOT_OTP_AUTH)
                    }

                    params[key] = value
                }
            }

            if (end == rawQuery.length) break

            start = end + 1
        }

        return params
    }

    private fun decodeComponent(value: String): String {
        if ('%' !in value) return value

        val output = ByteArrayOutputStream(value.length)
        var index = 0

        while (index < value.length) {
            val char = value[index]

            if (char == '%') {
                if (index + 2 >= value.length) {
                    invalid(OTPAuthErrorCode.NOT_OTP_AUTH)
                }

                val high = value[index + 1].digitToIntOrNull(16)
                    ?: invalid(OTPAuthErrorCode.NOT_OTP_AUTH)

                val low = value[index + 2].digitToIntOrNull(16)
                    ?: invalid(OTPAuthErrorCode.NOT_OTP_AUTH)

                output.write((high shl 4) or low)
                index += 3
            } else {
                val codePoint = value.codePointAt(index)

                val bytes = String(
                    Character.toChars(codePoint)
                ).toByteArray(StandardCharsets.UTF_8)

                output.write(bytes)
                index += Character.charCount(codePoint)
            }
        }

        return try {
            StandardCharsets.UTF_8.newDecoder()
                .decode(
                    java.nio.ByteBuffer.wrap(output.toByteArray())
                )
                .toString()
        } catch (_: Exception) {
            invalid(OTPAuthErrorCode.NOT_OTP_AUTH)
        }
    }

    private fun invalid(code: OTPAuthErrorCode): Nothing {
        throw InvalidOTPAuthException(code)
    }
}