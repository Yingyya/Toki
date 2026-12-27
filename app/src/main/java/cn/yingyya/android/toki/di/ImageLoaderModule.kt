package cn.yingyya.android.toki.di

import android.content.Context
import cn.yingyya.android.toki.core.avatar.IssuerIconFactory
import cn.yingyya.android.toki.core.avatar.IssuerIconKeyer
import coil3.ImageLoader
import coil3.svg.SvgDecoder
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
class ImageLoaderModule {

    @Provides
    @Singleton
    fun provideImageLoader(@ApplicationContext context: Context): ImageLoader {
        return ImageLoader.Builder(context).components {
            add(IssuerIconFactory())
            add(IssuerIconKeyer())
            add(SvgDecoder.Factory())
        }.build()
    }
}