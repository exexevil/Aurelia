package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.request.Options

data class AudioArtRequest(
    val trackUri: Uri,
    val albumArtUri: Uri,
)

class AudioArtworkFetcher(
    private val context: Context,
    private val data: AudioArtRequest,
    private val options: Options,
) : Fetcher {

    override suspend fun fetch(): FetchResult? {
        val bitmap = loadEmbeddedOrAlbumBitmap() ?: return null
        return DrawableResult(
            drawable = BitmapDrawable(context.resources, bitmap),
            isSampled = true,
            dataSource = DataSource.DISK
        )
    }

    private fun loadEmbeddedOrAlbumBitmap(): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                return context.contentResolver.loadThumbnail(
                    data.trackUri,
                    Size(512, 512),
                    null
                )
            } catch (_: Exception) {
                // Fall back to MediaStore albumart URI and MediaMetadataRetriever
            }
        }

        try {
            context.contentResolver.openInputStream(data.albumArtUri)?.use { stream ->
                BitmapFactory.decodeStream(stream)?.let { return it }
            }
        } catch (_: Exception) {
            // Fall back to embedded metadata picture
        }

        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, data.trackUri)
            val embedded = retriever.embeddedPicture
            if (embedded != null && embedded.isNotEmpty()) {
                BitmapFactory.decodeByteArray(embedded, 0, embedded.size)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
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

fun createLuminaImageLoader(context: Context): ImageLoader {
    return ImageLoader.Builder(context.applicationContext)
        .components {
            add(AudioArtworkFetcher.Factory(context))
        }
        .crossfade(true)
        .build()
}
