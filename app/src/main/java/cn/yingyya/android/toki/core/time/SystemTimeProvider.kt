package cn.yingyya.android.toki.core.time

import android.os.SystemClock
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * 使用 Android 系统时钟实现应用所需的时间来源。
 */
@Singleton
class SystemTimeProvider @Inject constructor() : TimeProvider {
    override fun currentTimeMillis(): Long {
        return System.currentTimeMillis()
    }

    override fun elapsedRealtimeMillis(): Long {
        return SystemClock.elapsedRealtime()
    }

    override fun epochSecond(): Long {
        return currentTimeMillis() / 1_000L
    }

    override fun now(): Instant {
        return Clock.System.now()
    }
}
