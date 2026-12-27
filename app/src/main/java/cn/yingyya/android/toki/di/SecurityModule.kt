package cn.yingyya.android.toki.di

import cn.yingyya.android.toki.core.security.AppLockController
import cn.yingyya.android.toki.core.security.AppLockManager
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * 将应用锁管理器绑定为设置界面使用的控制接口。
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class SecurityModule {

    /**
     * 复用同一个应用锁管理器实例
     */
    @Binds
    @Singleton
    abstract fun bindAppLockController(
        impl: AppLockManager,
    ): AppLockController
}
