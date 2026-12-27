package cn.yingyya.android.toki.di

import cn.yingyya.android.toki.core.backup.BackupRandom
import cn.yingyya.android.toki.core.backup.BackupSecretCodec
import cn.yingyya.android.toki.core.backup.SecureBackupRandom
import cn.yingyya.android.toki.data.backup.AndroidBackupSecretCodec
import cn.yingyya.android.toki.data.backup.BackupFileImporter
import cn.yingyya.android.toki.data.backup.BackupRepository
import cn.yingyya.android.toki.data.backup.DefaultBackupRepository
import cn.yingyya.android.toki.data.backup.UriBackupFileImporter
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * 绑定无状态备份辅助组件，不延长其实例生命周期。
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class BackupModule {
    @Binds
    abstract fun bindBackupRandom(impl: SecureBackupRandom): BackupRandom

    @Binds
    abstract fun bindBackupSecretCodec(
        impl: AndroidBackupSecretCodec,
    ): BackupSecretCodec

    @Binds
    abstract fun bindBackupRepository(
        impl: DefaultBackupRepository,
    ): BackupRepository

    @Binds
    abstract fun bindBackupFileImporter(
        impl: UriBackupFileImporter,
    ): BackupFileImporter
}
