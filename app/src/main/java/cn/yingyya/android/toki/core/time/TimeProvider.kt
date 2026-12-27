package cn.yingyya.android.toki.core.time

import kotlin.time.Instant

interface TimeProvider {
    fun currentTimeMillis(): Long

    fun elapsedRealtimeMillis(): Long

    fun epochSecond(): Long

    fun now(): Instant
}
