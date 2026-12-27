package cn.yingyya.android.toki.di

import android.content.Context
import androidx.room.Room
import cn.yingyya.android.toki.BuildConfig
import cn.yingyya.android.toki.data.database.AccountDao
import cn.yingyya.android.toki.data.database.TokiDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * 创建单例的 Room 数据库
 */
@Module
@InstallIn(SingletonComponent::class)
class DatabaseModule {
    @Provides
    @Singleton
    fun databaseProvider(@ApplicationContext context: Context): TokiDatabase {
        return Room.databaseBuilder(
            context = context,
            klass = TokiDatabase::class.java,
            name = "toki-database"
        )
            .fallbackToDestructiveMigration(BuildConfig.DEBUG)
            .build()
    }

    @Provides
    @Singleton
    fun accountDao(database: TokiDatabase): AccountDao {
        return database.accountDao()
    }
}
