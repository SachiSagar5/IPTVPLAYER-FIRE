package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.network.AppHttpClient

class StreamFlixApplication : Application(), ImageLoaderFactory {

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient { AppHttpClient.imageClient }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.22)
                    .weakReferencesEnabled(true)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("streamflix_image_cache"))
                    .maxSizeBytes(64L * 1024L * 1024L)
                    .build()
            }
            // Use RGB_565 for opaque artwork when possible (50% lower bitmap RAM on Fire TV Sticks)
            .allowRgb565(true)
            .respectCacheHeaders(false)
            .crossfade(120)
            .build()
    }
}
