package cn.yingyya.android.toki.core.ui

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.delete

val Base32InputTransformation = InputTransformation {
    val text = asCharSequence().toString()

    if (text != asCharSequence().toString()) {
        replace(0, length, text)
    }

    // 删除非法字符
    val content = asCharSequence()
    for (index in content.length - 1 downTo 0) {
        if (content[index] !in 'A'..'Z' && content[index] !in '2'..'7') {
            delete(index, index + 1)
        }
    }
}

val StripBlankTransformation = InputTransformation {
    val filtered = asCharSequence().filterNot { it.isWhitespace() }
    if (filtered.length != asCharSequence().length) {
        replace(0, asCharSequence().length, filtered)
    }
}

val LetterInputTransformation = InputTransformation {
    val text = asCharSequence()
    for (i in text.length - 1 downTo 0) {
        if (!text[i].isLetter()) {
            delete(i, i + 1)
        }
    }
}

