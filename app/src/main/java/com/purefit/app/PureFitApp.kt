package com.purefit.app

import android.app.Application
import android.os.Build
import coil.Coil
import coil.ImageLoader
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class PureFitApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Coil.setImageLoader(
            ImageLoader.Builder(this)
                .components {
                    if (Build.VERSION.SDK_INT >= 28) {
                        add(ImageDecoderDecoder.Factory())
                    } else {
                        add(GifDecoder.Factory())
                    }
                }
                // Memory cache: up to 25% of available memory
                .memoryCache {
                    MemoryCache.Builder(this@PureFitApp)
                        .maxSizePercent(0.25)
                        .build()
                }
                // Disk cache: 150 MB for exercise gifs
                .diskCache {
                    DiskCache.Builder()
                        .directory(cacheDir.resolve("image_cache"))
                        .maxSizeBytes(150L * 1024 * 1024)
                        .build()
                }
                .okHttpClient {
                    OkHttpClient.Builder()
                        .connectTimeout(15, TimeUnit.SECONDS)
                        .readTimeout(30, TimeUnit.SECONDS)
                        // Allow stale cached images when offline
                        .build()
                }
                // Don't respect server cache-control headers that disable caching
                .respectCacheHeaders(false)
                .crossfade(true)
                .build()
        )
    }
}
