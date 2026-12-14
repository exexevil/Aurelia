package com.example.model

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import kotlin.math.pow

enum class TrackSourceType {
    MEDIA_STORE,
    DOCUMENT_TREE,
}

enum class FolderSourceType {
    MEDIA_STORE,
    DOCUMENT_TREE,
    BOTH,
}

@Immutable
data class AudioTrack(
    val id: Long,
    val contentUri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val albumArtUri: Uri,
    val durationMs: Long,
    val mimeType: String,
    val folderName: String,
    val relativePath: String,
    val dateAddedSeconds: Long,
    val dateModifiedSeconds: Long,
    val sizeBytes: Long,
    val folderKey: String = relativePath.trim('/').lowercase().let {
        if (it.isEmpty()) "primary:" else "primary:$it"
    },
    val displayName: String = title,
    val fileFingerprint: String = "",
    val sourceType: TrackSourceType = TrackSourceType.MEDIA_STORE,
    val treeUri: String? = null,
) {
    val formatBadge: String
        get() = when {
            mimeType.contains("flac", ignoreCase = true) -> "FLAC"
            mimeType.contains("wav", ignoreCase = true) || mimeType.contains("x-wav", ignoreCase = true) -> "WAV"
            mimeType.contains("aac", ignoreCase = true) -> "AAC"
            mimeType.contains("mp4", ignoreCase = true) || mimeType.contains("m4a", ignoreCase = true) -> "M4A"
            mimeType.contains("ogg", ignoreCase = true) || mimeType.contains("opus", ignoreCase = true) -> "OGG"
            mimeType.contains("mpeg", ignoreCase = true) -> "MP3"
            else -> mimeType.substringAfter('/').uppercase().take(4).ifEmpty { "AUDIO" }
        }

    fun toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(albumArtUri)
            .build()

        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(contentUri)
            .setMediaMetadata(metadata)
            .build()
    }
}

@Immutable
data class ManagedFolder(
    val folderKey: String,
    val displayName: String,
    val locationLabel: String,
    val treeUri: String? = null,
    val rootDocumentId: String? = null,
    val sourceType: FolderSourceType = FolderSourceType.MEDIA_STORE,
    val isEnabled: Boolean = true,
    val hasValidPermission: Boolean = true,
    val trackCount: Int = 0,
    val addedAtMs: Long = 0L,
    val lastScannedAtMs: Long = 0L,
)

@Immutable
data class HiddenTrackInfo(
    val trackId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val folderName: String,
    val folderKey: String,
    val durationMs: Long,
    val contentUri: String,
    val albumArtUri: String,
    val albumId: Long,
    val hiddenAtMs: Long,
) {
    fun toPreviewAudioTrack(): AudioTrack = AudioTrack(
        id = trackId,
        contentUri = Uri.parse(contentUri),
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        albumArtUri = Uri.parse(albumArtUri),
        durationMs = durationMs,
        mimeType = "audio/mpeg",
        folderName = folderName,
        relativePath = folderKey.substringAfter(':', folderName),
        folderKey = folderKey,
        dateAddedSeconds = 0L,
        dateModifiedSeconds = 0L,
        sizeBytes = 0L,
    )
}

@Immutable
data class AlbumGroup(
    val albumId: Long,
    val name: String,
    val artist: String,
    val albumArtUri: Uri,
    val sampleTrackUri: Uri,
    val tracks: List<AudioTrack>,
)

@Immutable
data class ArtistGroup(
    val name: String,
    val albumCount: Int,
    val tracks: List<AudioTrack>,
)

@Immutable
data class FolderGroup(
    val path: String,
    val name: String,
    val tracks: List<AudioTrack>,
)

@Immutable
data class UserPlaylist(
    val id: String,
    val name: String,
    val trackIds: List<Long>,
    val createdAtMs: Long = System.currentTimeMillis(),
)

enum class SeekbarStyle(val displayName: String) {
    STANDARD("Standard"),
    WAVEFORM("Waveform"),
    CAPSULE("Capsule"),
    GLOW("Liquid Glow"),
}

@Immutable
data class AudioSettings(
    val speed: Float = 1.0f,
    val pitchSemitones: Float = 0.0f,
    val preservePitch: Boolean = true,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val seekbarStyle: SeekbarStyle = SeekbarStyle.GLOW,
    val keepScreenOn: Boolean = false,
    val gaplessPlayback: Boolean = true,
) {
    val pitchMultiplier: Float
        get() = 2.0.pow((pitchSemitones / 12.0)).toFloat().coerceIn(0.5f, 2.0f)

    val effectivePitch: Float
        get() = if (preservePitch) {
            pitchMultiplier
        } else {
            (pitchMultiplier * speed).coerceIn(0.25f, 4.0f)
        }

    val hasNonDefaultTuning: Boolean
        get() = kotlin.math.abs(speed - 1.0f) > 0.01f ||
            kotlin.math.abs(pitchSemitones) > 0.05f ||
            !preservePitch

    companion object {
        val SPEED_PRESETS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
        const val MIN_SPEED = 0.5f
        const val MAX_SPEED = 2.0f
        const val MIN_PITCH_SEMITONES = -12.0f
        const val MAX_PITCH_SEMITONES = 12.0f
    }
}
