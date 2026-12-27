package cn.yingyya.android.toki.di

import cn.yingyya.android.toki.data.accounts.AccountRepository
import cn.yingyya.android.toki.data.accounts.DefaultAccountRepository
import cn.yingyya.android.toki.data.settings.DefaultSettingsRepository
import cn.yingyya.android.toki.data.settings.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAccountRepository(impl: DefaultAccountRepository): AccountRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: DefaultSettingsRepository): SettingsRepository
}
