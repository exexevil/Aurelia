package com.example.data

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.example.model.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@OptIn(FlowPreview::class)
class MusicLibraryRepository(context: Context) {

    private val appContext = context.applicationContext
    private val contentResolver: ContentResolver = appContext.contentResolver
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val scanMutex = Mutex()

    private val _tracks = MutableStateFlow<List<AudioTrack>>(emptyList())
    val tracks: StateFlow<List<AudioTrack>> = _tracks.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val syncRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var isObserverRegistered = false
    @Volatile
    private var isDirty = true
    @Volatile
    private var lastSyncTimeMs = 0L

    private val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

    private val mediaObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            onChange(selfChange, null)
        }

        override fun onChange(selfChange: Boolean, uri: Uri?) {
            isDirty = true
            syncRequests.tryEmit(Unit)
        }
    }

    init {
        scope.launch {
            syncRequests
                .debounce(500L)
                .collect {
                    if (hasAudioPermission()) {
                        performSync(force = false)
                    }
                }
        }
    }

    fun hasAudioPermission(): Boolean {
        val permission = requiredAudioPermission()
        return ContextCompat.checkSelfPermission(appContext, permission) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun startObserving() {
        if (!isObserverRegistered && hasAudioPermission()) {
            try {
                contentResolver.registerContentObserver(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    true,
                    mediaObserver
                )
                isObserverRegistered = true
            } catch (_: SecurityException) {
                isObserverRegistered = false
            }
        }
    }

    fun stopObserving() {
        if (isObserverRegistered) {
            contentResolver.unregisterContentObserver(mediaObserver)
            isObserverRegistered = false
        }
    }

    suspend fun refreshOnStartOrResume(force: Boolean = false) {
        if (!hasAudioPermission()) {
            _tracks.value = emptyList()
            return
        }
        startObserving()
        val now = System.currentTimeMillis()
        val stale = (now - lastSyncTimeMs) > 45_000L
        if (force || isDirty || stale || _tracks.value.isEmpty()) {
            performSync(force = force)
        }
    }

    suspend fun refreshManual() {
        if (!hasAudioPermission()) return
        AudioArtworkCache.clearNegativeCache()
        startObserving()
        performSync(force = true)
    }

    private suspend fun performSync(force: Boolean) {
        scanMutex.withLock {
            if (!force && !isDirty && _tracks.value.isNotEmpty() &&
                (System.currentTimeMillis() - lastSyncTimeMs) < 1_500L
            ) {
                return
            }
            _isScanning.value = true
            try {
                val emitInitialBatch = _tracks.value.isEmpty()
                val queried = queryMediaStoreAudio(emitInitialBatch = emitInitialBatch)
                isDirty = false
                lastSyncTimeMs = System.currentTimeMillis()
                if (queried != _tracks.value) {
                    _tracks.value = queried
                }
            } finally {
                _isScanning.value = false
            }
        }
    }

    private suspend fun queryMediaStoreAudio(emitInitialBatch: Boolean): List<AudioTrack> =
        withContext(Dispatchers.IO) {
            val result = ArrayList<AudioTrack>(256)
            val seenIds = HashSet<Long>(256)
            val seenFingerprints = HashSet<String>(256)
            var publishedInitialBatch = false

            val projection = buildList {
                add(MediaStore.Audio.Media._ID)
                add(MediaStore.Audio.Media.TITLE)
                add(MediaStore.Audio.Media.DISPLAY_NAME)
                add(MediaStore.Audio.Media.ARTIST)
                add(MediaStore.Audio.Media.ALBUM)
                add(MediaStore.Audio.Media.ALBUM_ID)
                add(MediaStore.Audio.Media.DURATION)
                add(MediaStore.Audio.Media.MIME_TYPE)
                add(MediaStore.Audio.Media.DATE_ADDED)
                add(MediaStore.Audio.Media.DATE_MODIFIED)
                add(MediaStore.Audio.Media.SIZE)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(MediaStore.Audio.Media.RELATIVE_PATH)
                    add(MediaStore.Audio.Media.IS_PENDING)
                } else {
                    @Suppress("DEPRECATION")
                    add(MediaStore.Audio.Media.DATA)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    add(MediaStore.Audio.Media.IS_TRASHED)
                }
            }.toTypedArray()

            val selectionBuilder = StringBuilder()
            selectionBuilder.append(
                "(${MediaStore.Audio.Media.IS_MUSIC} != 0 OR " +
                    "${MediaStore.Audio.Media.MIME_TYPE} IN (" +
                    "'audio/mpeg','audio/flac','audio/x-flac','audio/wav','audio/x-wav'," +
                    "'audio/aac','audio/mp4','audio/x-m4a','audio/ogg','application/ogg','audio/opus'" +
                    ")) AND ${MediaStore.Audio.Media.DURATION} >= 1000"
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                selectionBuilder.append(" AND ${MediaStore.Audio.Media.IS_PENDING} = 0")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                selectionBuilder.append(" AND ${MediaStore.Audio.Media.IS_TRASHED} = 0")
            }

            val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

            try {
                contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    selectionBuilder.toString(),
                    null,
                    sortOrder
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val displayNameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                    val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                    val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                    val addedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                    val modifiedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
                    val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                    val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                    } else -1
                    @Suppress("DEPRECATION")
                    val dataCol = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                    } else -1

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        if (!seenIds.add(id)) continue

                        val sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                        if (sizeBytes <= 0L) continue

                        val displayName = if (displayNameCol >= 0) cursor.getString(displayNameCol) else null
                        val rawTitle = cursor.getString(titleCol)?.trim().orEmpty()
                        val title = rawTitle.ifEmpty {
                            displayName?.substringBeforeLast('.')?.trim().orEmpty().ifEmpty { "Untitled Track" }
                        }

                        val rawArtist = cursor.getString(artistCol)?.trim().orEmpty()
                        val artist = if (rawArtist.isEmpty() || rawArtist.equals("<unknown>", ignoreCase = true)) {
                            "Unknown Artist"
                        } else rawArtist

                        val rawAlbum = cursor.getString(albumCol)?.trim().orEmpty()
                        val album = if (rawAlbum.isEmpty() || rawAlbum.equals("<unknown>", ignoreCase = true)) {
                            "Unknown Album"
                        } else rawAlbum

                        val albumId = cursor.getLong(albumIdCol)
                        val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
                        val mimeType = (if (mimeCol >= 0) cursor.getString(mimeCol) else null).orEmpty()
                        val dateAdded = if (addedCol >= 0) cursor.getLong(addedCol) else 0L
                        val dateModified = if (modifiedCol >= 0) cursor.getLong(modifiedCol) else 0L

                        val relPath = when {
                            relPathCol >= 0 -> cursor.getString(relPathCol).orEmpty().trimEnd('/')
                            dataCol >= 0 -> cursor.getString(dataCol).orEmpty().substringBeforeLast('/', "")
                            else -> ""
                        }.ifEmpty { "Music" }

                        val folderName = relPath.substringAfterLast('/').ifEmpty { "Music" }
                        val fileKey = "${relPath.lowercase()}/${(displayName ?: title).lowercase()}/$sizeBytes"
                        if (!seenFingerprints.add(fileKey)) continue

                        val contentUri = ContentUris.withAppendedId(
                            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                            id
                        )
                        val albumArtUri = ContentUris.withAppendedId(albumArtBaseUri, albumId)

                        result.add(
                            AudioTrack(
                                id = id,
                                contentUri = contentUri,
                                title = title,
                                artist = artist,
                                album = album,
                                albumId = albumId,
                                albumArtUri = albumArtUri,
                                durationMs = durationMs,
                                mimeType = mimeType,
                                folderName = folderName,
                                relativePath = relPath,
                                dateAddedSeconds = dateAdded,
                                dateModifiedSeconds = dateModified,
                                sizeBytes = sizeBytes,
                            )
                        )

                        // Progressive cold-start rendering: show first 80 songs immediately on large libraries
                        if (emitInitialBatch && !publishedInitialBatch && result.size == 80) {
                            _tracks.value = result.toList()
                            publishedInitialBatch = true
                        }
                    }
                }
            } catch (_: SecurityException) {
                return@withContext emptyList()
            } catch (_: Exception) {
                return@withContext _tracks.value
            }

            result
        }

    fun release() {
        stopObserving()
        scope.cancel()
    }

    companion object {
        fun requiredAudioPermission(): String {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
        }
    }
}
