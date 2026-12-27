package cn.yingyya.android.toki.data.accounts

import java.util.UUID

@JvmInline
value class AccountId(val value: String) {
    fun toEntityId(): String {
        return value
    }

    companion object {
        fun random(): AccountId {
            return AccountId(UUID.randomUUID().toString())
        }
    }
}
