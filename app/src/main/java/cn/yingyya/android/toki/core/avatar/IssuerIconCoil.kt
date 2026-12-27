package cn.yingyya.android.toki.core.avatar

import android.content.Context
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.request.Options
import okio.Buffer

class IssuerIconFetcher(private val data: IssuerIcon, private val options: Options) : Fetcher {
    private companion object {
        @Volatile
        private var preparedIssuers: Set<String>? = null

        @Synchronized
        private fun loadIssuerNames(context: Context): Set<String> {
            preparedIssuers?.let { return it }
            val names = context.assets.list("issuers")
                ?.filter { it.endsWith(".svg", ignoreCase = true) }
                ?.map { it.substringBeforeLast('.').lowercase() }
                ?.toSet()
                ?: emptySet()
            preparedIssuers = names
            return names
        }
    }


    override suspend fun fetch(): FetchResult? {
        val context = options.context
        val (key) = data

        if (key !in loadIssuerNames(context)) {
            // 不加载，返回错误
            return null
        }

        val bytes = runCatching {
            context.assets.open("issuers/${key}.svg").use { it.readBytes() }
        }.getOrNull() ?: return null

        return SourceFetchResult(
            source = ImageSource(
                Buffer().apply { write(bytes) },
                fileSystem = options.fileSystem
            ),
            mimeType = null,
            dataSource = DataSource.DISK
        )
    }
}

class IssuerIconFactory : Fetcher.Factory<IssuerIcon> {
    override fun create(
        data: IssuerIcon,
        options: Options,
        imageLoader: ImageLoader
    ): Fetcher {
        return IssuerIconFetcher(data, options)
    }
}

class IssuerIconKeyer : Keyer<IssuerIcon> {
    override fun key(
        data: IssuerIcon,
        options: Options
    ): String {
        return "toki:issuer:${data.name}"
    }
}
