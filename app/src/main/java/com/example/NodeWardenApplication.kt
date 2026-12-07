package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import android.graphics.Bitmap
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.local.SessionPreferences
import com.example.data.local.VaultDatabase
import com.example.data.repository.VaultRepository
import com.example.network.NetworkMonitor
import com.example.network.NodeWardenClientFactory
import java.io.File

private const val RUNNING_LOW_MEMORY_TRIM_LEVEL = 10

class NodeWardenApplication : Application(), ImageLoaderFactory {

    /**
     * Repositorio del vault con alcance de aplicación: lo comparten la UI
     * (MainViewModel) y los servicios de autocompletado/passkeys, que corren
     * sin Activity. Las claves solo viven en memoria mientras está desbloqueado.
     */
    val networkMonitor: NetworkMonitor by lazy { NetworkMonitor(this) }

    val vaultRepository: VaultRepository by lazy {
        VaultRepository(
            vaultDao = VaultDatabase.getInstance(this).vaultDao(),
            sessionPreferences = SessionPreferences(this),
            attachmentsDir = File(filesDir, "attachments_enc"),
            networkMonitor = networkMonitor
        )
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient { NodeWardenClientFactory.okHttpClient }
            .bitmapConfig(Bitmap.Config.RGB_565)
            .allowRgb565(true)
            .respectCacheHeaders(true)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.12)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "favicon_cache"))
                    .maxSizeBytes(12L * 1024L * 1024L)
                    .build()
            }
            .build()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= RUNNING_LOW_MEMORY_TRIM_LEVEL ||
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
        ) {
            runCatching {
                coil.Coil.imageLoader(this).memoryCache?.clear()
            }
        }
    }
}
