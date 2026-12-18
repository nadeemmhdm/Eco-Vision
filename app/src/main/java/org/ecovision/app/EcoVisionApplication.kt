package org.ecovision.app

import android.app.Application
import android.util.Base64
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.request.Options
import okio.Buffer

class EcoVisionApplication : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(Base64DataUriFetcher.Factory())
            }
            .crossfade(true)
            .build()
    }

    companion object {
        lateinit var instance: EcoVisionApplication
            private set
    }
}

private class Base64DataUriFetcher(
    private val dataUri: String,
    private val options: Options
) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val commaIdx = dataUri.indexOf("base64,")
        val b64 = if (commaIdx != -1) dataUri.substring(commaIdx + 7) else ""
        val bytes = Base64.decode(b64, Base64.DEFAULT)
        val mime = dataUri.substringAfter("data:", "image/jpeg").substringBefore(";").ifBlank { "image/jpeg" }
        val buffer = Buffer().write(bytes)
        return SourceResult(
            source = ImageSource(source = buffer, context = options.context),
            mimeType = mime,
            dataSource = DataSource.MEMORY
        )
    }

    class Factory : Fetcher.Factory<String> {
        override fun create(data: String, options: Options, imageLoader: ImageLoader): Fetcher? {
            return if (data.startsWith("data:image/") && data.contains("base64,")) {
                Base64DataUriFetcher(data, options)
            } else null
        }
    }
}
