package cn.yingyya.android.toki.di

import cn.yingyya.android.toki.core.time.SystemTimeProvider
import cn.yingyya.android.toki.core.time.TimeProvider
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * 将系统时间实现绑定为应用统一使用的时间来源。
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class TimeModule {

    @Binds
    @Singleton
    abstract fun bindTimeProvider(impl: SystemTimeProvider): TimeProvider
}