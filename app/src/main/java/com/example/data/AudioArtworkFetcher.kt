package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.disk.DiskCache
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.key.Keyer
import coil.memory.MemoryCache
import coil.request.Options
import coil.size.Dimension
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class AudioArtRequest(
    val trackId: Long,
    val albumId: Long,
    val trackUri: Uri,
    val albumArtUri: Uri,
)

object AudioArtworkCache {
    private val missingAlbumArtCache = LruCache<Long, Boolean>(512)
    private val inFlightLocks = ConcurrentHashMap<String, Any>()

    fun isKnownMissing(albumId: Long, trackId: Long): Boolean {
        val key = if (albumId > 0L) albumId else -trackId
        return synchronized(missingAlbumArtCache) {
            missingAlbumArtCache.get(key) == true
        }
    }

    fun markMissing(albumId: Long, trackId: Long) {
        val key = if (albumId > 0L) albumId else -trackId
        synchronized(missingAlbumArtCache) {
            missingAlbumArtCache.put(key, true)
        }
    }

    fun clearNegativeCache() {
        synchronized(missingAlbumArtCache) {
            missingAlbumArtCache.evictAll()
        }
    }

    internal fun lockFor(key: String): Any = inFlightLocks.computeIfAbsent(key) { Any() }
    internal fun releaseLock(key: String) {
        inFlightLocks.remove(key)
    }

    @Volatile
    private var sharedImageLoader: ImageLoader? = null

    fun getImageLoader(context: Context): ImageLoader {
        return sharedImageLoader ?: synchronized(this) {
            sharedImageLoader ?: buildImageLoader(context.applicationContext).also {
                sharedImageLoader = it
            }
        }
    }

    private fun buildImageLoader(appContext: Context): ImageLoader {
        return ImageLoader.Builder(appContext)
            .components {
                add(AudioArtRequestKeyer())
                add(AudioArtworkFetcher.Factory(appContext))
            }
            .memoryCache {
                MemoryCache.Builder(appContext)
                    .maxSizePercent(0.15)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(appContext.cacheDir, "aurelia_artwork_cache"))
                    .maxSizeBytes(50L * 1024L * 1024L)
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(160)
            .build()
    }

    internal fun calculateInSampleSize(
        rawWidth: Int,
        rawHeight: Int,
        reqWidth: Int,
        reqHeight: Int,
    ): Int {
        var inSampleSize = 1
        if (rawHeight > reqHeight || rawWidth > reqWidth) {
            val halfHeight = rawHeight / 2
            val halfWidth = rawWidth / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}

private class AudioArtRequestKeyer : Keyer<AudioArtRequest> {
    override fun key(data: AudioArtRequest, options: Options): String {
        val bucket = targetSizeBucket(options)
        return if (data.albumId > 0L) {
            "album_${data.albumId}_$bucket"
        } else {
            "track_${data.trackId}_$bucket"
        }
    }
}

private fun targetSizeBucket(options: Options): Int {
    val w = (options.size.width as? Dimension.Pixels)?.px ?: 256
    val h = (options.size.height as? Dimension.Pixels)?.px ?: 256
    val maxDim = maxOf(w, h)
    return when {
        maxDim <= 200 -> 192
        maxDim <= 400 -> 384
        else -> 640
    }
}

class AudioArtworkFetcher(
    private val context: Context,
    private val data: AudioArtRequest,
    private val options: Options,
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        if (AudioArtworkCache.isKnownMissing(data.albumId, data.trackId)) {
            return null
        }

        val targetPx = targetSizeBucket(options)
        val lockKey = "${data.albumId}_${data.trackId}"
        val lock = AudioArtworkCache.lockFor(lockKey)
        val bitmap = try {
            synchronized(lock) {
                if (AudioArtworkCache.isKnownMissing(data.albumId, data.trackId)) {
                    null
                } else {
                    loadDownsampledBitmap(targetPx)
                }
            }
        } finally {
            AudioArtworkCache.releaseLock(lockKey)
        }

        if (bitmap == null) {
            AudioArtworkCache.markMissing(data.albumId, data.trackId)
            return null
        }

        return DrawableResult(
            drawable = BitmapDrawable(context.resources, bitmap),
            isSampled = true,
            dataSource = DataSource.DISK
        )
    }

    private fun loadDownsampledBitmap(targetPx: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                return context.contentResolver.loadThumbnail(
                    data.trackUri,
                    Size(targetPx, targetPx),
                    null
                )
            } catch (_: Exception) {
                // Fall back to MediaStore albumart URI and embedded picture
            }
        }

        if (data.albumId > 0L) {
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(data.albumArtUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = AudioArtworkCache.calculateInSampleSize(bounds.outWidth, bounds.outHeight, targetPx, targetPx)
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    context.contentResolver.openInputStream(data.albumArtUri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, opts)?.let { return it }
                    }
                }
            } catch (_: Exception) {
            }
        }

        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, data.trackUri)
            val embedded = retriever.embeddedPicture
            if (embedded != null && embedded.isNotEmpty()) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(embedded, 0, embedded.size, bounds)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = AudioArtworkCache.calculateInSampleSize(bounds.outWidth, bounds.outHeight, targetPx, targetPx)
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeByteArray(embedded, 0, embedded.size, opts)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    class Factory(private val context: Context) : Fetcher.Factory<AudioArtRequest> {
        override fun create(
            data: AudioArtRequest,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher {
            return AudioArtworkFetcher(context.applicationContext, data, options)
        }
    }
}

fun createLuminaImageLoader(context: Context): ImageLoader =
    AudioArtworkCache.getImageLoader(context)
