package cn.yingyya.android.toki.core.crypto

import kotlin.text.iterator

/**
 * 提供 RFC 4648 Base32 编解码能力，用于转换 OTP 密钥文本。
 */
object Base32 {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    private val DECODE_TABLE = IntArray(128) { -1 }.apply {
        ALPHABET.forEachIndexed { index, char ->
            this[char.code] = index
            this[char.lowercaseChar().code] = index
        }
    }

    fun decode(encoded: String): ByteArray {
        val input = encoded.filterNot {
            it.isWhitespace() || it == '-' || it == '='
        }

        require(input.isNotEmpty()) {
            "Base32 input is empty"
        }

        val output = ByteArray(input.length * 5 / 8)

        require(output.isNotEmpty()) {
            "Base32 input is too short"
        }

        var buffer = 0
        var bits = 0
        var index = 0

        for (char in input) {
            val value = char.code
                .takeIf { it < DECODE_TABLE.size }
                ?.let { DECODE_TABLE[it] }
                ?: -1

            require(value >= 0) {
                "Invalid Base32 character: $char"
            }

            buffer = (buffer shl 5) or value
            bits += 5

            if (bits >= 8) {
                bits -= 8
                output[index++] = (buffer shr bits).toByte()
            }
            buffer = buffer and ((1 shl bits) - 1)
        }

        require(bits == 0 || buffer == 0) {
            "Invalid Base32 padding bits"
        }

        require(index == output.size) {
            "Invalid Base32 data length"
        }

        return output
    }

    fun encode(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""

        val output = StringBuilder((bytes.size * 8 + 4) / 5)
        var buffer = 0
        var bits = 0

        for (byte in bytes) {
            buffer = (buffer shl 8) or (byte.toInt() and 0xFF)
            bits += 8
            while (bits >= 5) {
                bits -= 5
                output.append(ALPHABET[(buffer shr bits) and 0x1F])
            }
            buffer = buffer and ((1 shl bits) - 1)
        }
        if (bits > 0) {
            output.append(ALPHABET[(buffer shl (5 - bits)) and 0x1F])
        }
        return output.toString()
    }

    fun String.decodeToBase32(): ByteArray {
        return decode(this)
    }

    fun ByteArray.encodeToBase32(): String {
        return encode(this)
    }
}
