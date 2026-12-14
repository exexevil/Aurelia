package com.example.data

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.example.data.db.AureliaDatabase
import com.example.data.db.CachedTrackEntity
import com.example.data.db.ExcludedMediaStoreFolderEntity
import com.example.data.db.HiddenTrackEntity
import com.example.data.db.ManagedFolderEntity
import com.example.model.AudioTrack
import com.example.model.FolderSourceType
import com.example.model.HiddenTrackInfo
import com.example.model.ManagedFolder
import com.example.model.TrackSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Pure session-scoped guard ensuring automatic initial library indexing occurs at most once
 * per application process/session when the local cache is empty.
 */
internal class SessionRefreshGuard {
    private val lock = Any()
    @Volatile
    private var initialRefreshConsumed = false

    fun tryConsumeInitialRefresh(): Boolean {
        if (initialRefreshConsumed) return false
        return synchronized(lock) {
            if (initialRefreshConsumed) {
                false
            } else {
                initialRefreshConsumed = true
                true
            }
        }
    }

    fun hasConsumedInitialRefresh(): Boolean = initialRefreshConsumed
}

data class AddFolderResult(
    val folderName: String,
    val detectedTracks: Int,
    val alreadyManaged: Boolean,
    val permissionGranted: Boolean,
)

class MusicLibraryRepository(context: Context) {

    private val appContext = context.applicationContext
    private val contentResolver: ContentResolver = appContext.contentResolver
    private val database = AureliaDatabase.getInstance(appContext)
    private val dao = database.libraryDao()
    private val scanMutex = Mutex()
    private val sessionGuard = SessionRefreshGuard()

    /**
     * Immediate persistent cache streams backed by Room.
     * UI renders instantly on launch with zero blank loading screens or repeated full scans.
     */
    val cachedTracksFlow: Flow<List<AudioTrack>> = dao.observeAllTracks().map { list ->
        list.map { it.toDomain() }
    }

    val managedFoldersFlow: Flow<List<ManagedFolder>> = dao.observeManagedFolders().map { list ->
        list.map { it.toDomain() }
    }

    val hiddenTracksFlow: Flow<List<HiddenTrackInfo>> = dao.observeHiddenTracks().map { list ->
        list.map { it.toDomain() }
    }

    val excludedMediaStoreKeysFlow: Flow<Set<String>> = dao.observeExcludedMediaStoreFolders().map { list ->
        list.mapTo(HashSet(list.size)) { it.folderKey }
    }

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

    fun hasAudioPermission(): Boolean {
        val permission = requiredAudioPermission()
        return ContextCompat.checkSelfPermission(appContext, permission) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun hasAnyPersistedSafFolders(): Boolean {
        return runCatching { contentResolver.persistedUriPermissions.any { it.isReadPermission } }
            .getOrDefault(false)
    }

    /**
     * On app startup, loads cached music immediately from Room and avoids redundant full scans.
     * Performs an initial MediaStore scan ONLY if the persistent cache is empty and audio permission
     * is granted, and validates persisted SAF URI permissions cleanly.
     */
    suspend fun refreshOncePerSession() {
        refreshSafPermissionsInternal()
        if (!hasAudioPermission()) return
        if (!sessionGuard.tryConsumeInitialRefresh()) return

        val cachedCount = withContext(Dispatchers.IO) { dao.getTrackCountOnce() }
        if (cachedCount == 0) {
            performFullManualSync(includeSafTrees = false)
        }
    }

    /**
     * Explicit user-initiated rescan (header button, pull-to-refresh, or settings action).
     * Never resets folder ON/OFF states and never reintroduces disabled folders or hidden songs.
     */
    suspend fun refreshManual() {
        AudioArtworkCache.clearNegativeCache()
        performFullManualSync(includeSafTrees = true)
    }

    private suspend fun performFullManualSync(includeSafTrees: Boolean) {
        if (scanMutex.isLocked) {
            scanMutex.withLock { return }
        }
        scanMutex.withLock {
            _isScanning.value = true
            try {
                withContext(Dispatchers.IO) {
                    val now = System.currentTimeMillis()
                    if (hasAudioPermission()) {
                        val mediaTracks = queryMediaStoreAudio()
                        dao.replaceMediaStoreTracks(mediaTracks.map { CachedTrackEntity.fromDomain(it) })
                        syncDiscoveredMediaStoreFolders(mediaTracks, now)
                    }

                    if (includeSafTrees) {
                        val persistedUris = persistedReadUriSet()
                        val managed = dao.getManagedFoldersOnce()
                        val existingTracks = dao.getAllTracksOnce().map { it.toDomain() }
                        val mediaStoreMap = existingTracks
                            .filter { it.sourceType == TrackSourceType.MEDIA_STORE }
                            .associateBy { it.fileFingerprint }

                        for (folder in managed) {
                            val rawUri = folder.treeUri ?: continue
                            val parsed = Uri.parse(rawUri)
                            val valid = persistedUris.contains(parsed)
                            dao.updateFolderPermissionValid(folder.folderKey, valid)
                            if (valid) {
                                val treeTracks = scanDocumentTreeAudio(
                                    treeUri = parsed,
                                    rootFolderKey = folder.folderKey,
                                    mediaStoreLookup = mediaStoreMap
                                )
                                dao.replaceTreeTracks(rawUri, treeTracks.map { CachedTrackEntity.fromDomain(it) })
                            }
                        }
                    }

                    recomputeAndStoreFolderCounts(now)
                }
            } finally {
                _isScanning.value = false
            }
        }
    }

    /**
     * Registers a user-picked SAF folder (`ACTION_OPEN_DOCUMENT_TREE`), persists read permission,
     * enables it by default, and scans ONLY that selected folder without scanning the entire device.
     */
    suspend fun addSafFolder(treeUri: Uri): AddFolderResult = scanMutex.withLock {
        _isScanning.value = true
        try {
            withContext(Dispatchers.IO) {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                val permissionPersisted = try {
                    contentResolver.takePersistableUriPermission(treeUri, flags)
                    true
                } catch (_: SecurityException) {
                    persistedReadUriSet().contains(treeUri)
                }

                val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }
                    .getOrElse { treeUri.lastPathSegment ?: treeUri.toString() }
                val folderKey = FolderPathNormalizer.canonicalKeyFromDocumentId(treeUri.authority, rootDocId)
                val displayName = FolderPathNormalizer.displayNameFromPath(rootDocId)
                val locationLabel = FolderPathNormalizer.locationLabelFromKey(folderKey, rootDocId.substringAfter(':', ""))
                val now = System.currentTimeMillis()

                // Clear any previous MediaStore-exclusion if user explicitly picked this folder again
                dao.removeExcludedMediaStoreFolder(folderKey)

                val existing = dao.getManagedFolderByKey(folderKey)
                val existingMediaTracks = dao.getAllTracksOnce()
                    .asSequence()
                    .map { it.toDomain() }
                    .filter { it.sourceType == TrackSourceType.MEDIA_STORE }
                    .associateBy { it.fileFingerprint }

                val scannedTracks = if (permissionPersisted) {
                    scanDocumentTreeAudio(
                        treeUri = treeUri,
                        rootFolderKey = folderKey,
                        mediaStoreLookup = existingMediaTracks
                    )
                } else {
                    emptyList()
                }

                val treeUriString = treeUri.toString()
                // Clean up previous treeUri tracks if folder had an older treeUri pointing to same canonical path
                if (existing?.treeUri != null && existing.treeUri != treeUriString) {
                    dao.deleteTracksByTreeUri(existing.treeUri)
                }
                dao.replaceTreeTracks(treeUriString, scannedTracks.map { CachedTrackEntity.fromDomain(it) })

                val nextSourceType = when (existing?.sourceType) {
                    FolderSourceType.MEDIA_STORE.name, FolderSourceType.BOTH.name -> FolderSourceType.BOTH.name
                    else -> FolderSourceType.DOCUMENT_TREE.name
                }

                val entity = ManagedFolderEntity(
                    folderKey = folderKey,
                    displayName = displayName,
                    locationLabel = locationLabel,
                    treeUri = treeUriString,
                    rootDocumentId = rootDocId,
                    sourceType = nextSourceType,
                    enabled = true, // Enabled by default when added
                    hasValidPermission = permissionPersisted,
                    trackCount = scannedTracks.size,
                    addedAtMs = existing?.addedAtMs ?: now,
                    lastScannedAtMs = now,
                )
                dao.upsertManagedFolder(entity)
                recomputeAndStoreFolderCounts(now)

                val totalDetected = dao.getManagedFolderByKey(folderKey)?.trackCount ?: scannedTracks.size
                AddFolderResult(
                    folderName = displayName,
                    detectedTracks = totalDetected,
                    alreadyManaged = existing != null,
                    permissionGranted = permissionPersisted,
                )
            }
        } finally {
            _isScanning.value = false
        }
    }

    /**
     * Rescans ONLY the selected managed folder (SAF tree or MediaStore path) without rescanning
     * unrelated folders across the entire device.
     */
    suspend fun rescanSingleFolder(folderKey: String): Int = scanMutex.withLock {
        _isScanning.value = true
        try {
            withContext(Dispatchers.IO) {
                val folder = dao.getManagedFolderByKey(folderKey) ?: return@withContext 0
                val now = System.currentTimeMillis()
                var detected = 0

                if (folder.treeUri != null) {
                    val uri = Uri.parse(folder.treeUri)
                    val valid = persistedReadUriSet().contains(uri)
                    dao.updateFolderPermissionValid(folderKey, valid)
                    if (valid) {
                        val mediaLookup = dao.getAllTracksOnce()
                            .asSequence()
                            .map { it.toDomain() }
                            .filter { it.sourceType == TrackSourceType.MEDIA_STORE }
                            .associateBy { it.fileFingerprint }
                        val treeTracks = scanDocumentTreeAudio(uri, folderKey, mediaLookup)
                        dao.replaceTreeTracks(folder.treeUri, treeTracks.map { CachedTrackEntity.fromDomain(it) })
                        detected = treeTracks.size
                    }
                } else if (hasAudioPermission()) {
                    // Refresh only MediaStore entries matching this folder subtree
                    val refreshedMedia = queryMediaStoreAudio()
                        .filter { FolderPathNormalizer.isSameOrDescendant(folderKey, it.folderKey) }
                    val existingNonMatching = dao.getAllTracksOnce()
                        .filter {
                            it.sourceType != TrackSourceType.MEDIA_STORE.name ||
                                !FolderPathNormalizer.isSameOrDescendant(folderKey, it.folderKey)
                        }
                    dao.deleteTracksBySource(TrackSourceType.MEDIA_STORE.name)
                    val mediaOnlyRest = existingNonMatching.filter { it.sourceType == TrackSourceType.MEDIA_STORE.name }
                    val treeTracks = existingNonMatching.filter { it.sourceType == TrackSourceType.DOCUMENT_TREE.name }
                    dao.upsertTracks(mediaOnlyRest + treeTracks + refreshedMedia.map { CachedTrackEntity.fromDomain(it) })
                    detected = refreshedMedia.size
                }

                recomputeAndStoreFolderCounts(now)
                dao.getManagedFolderByKey(folderKey)?.trackCount ?: detected
            }
        } finally {
            _isScanning.value = false
        }
    }

    suspend fun setFolderEnabled(folderKey: String, enabled: Boolean) {
        withContext(Dispatchers.IO) {
            dao.setFolderEnabled(folderKey, enabled)
        }
    }

    suspend fun setAllFoldersEnabled(enabled: Boolean) {
        withContext(Dispatchers.IO) {
            dao.setAllFoldersEnabled(enabled)
        }
    }

    /**
     * Removes a folder from Aurelia's management DB without touching or deleting any actual
     * files on device storage. Releases SAF persistable URI permission if applicable.
     */
    suspend fun removeManagedFolder(folderKey: String) {
        withContext(Dispatchers.IO) {
            val folder = dao.getManagedFolderByKey(folderKey) ?: return@withContext
            folder.treeUri?.let { rawUri ->
                dao.deleteTracksByTreeUri(rawUri)
                runCatching {
                    contentResolver.releasePersistableUriPermission(
                        Uri.parse(rawUri),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            if (folder.sourceType == FolderSourceType.MEDIA_STORE.name ||
                folder.sourceType == FolderSourceType.BOTH.name
            ) {
                dao.addExcludedMediaStoreFolder(
                    ExcludedMediaStoreFolderEntity(
                        folderKey = folderKey,
                        removedAtMs = System.currentTimeMillis()
                    )
                )
            }
            dao.deleteManagedFolder(folderKey)
            recomputeAndStoreFolderCounts(System.currentTimeMillis())
        }
    }

    suspend fun refreshFolderPermissions() {
        withContext(Dispatchers.IO) {
            refreshSafPermissionsInternal()
        }
    }

    suspend fun hideTrack(track: AudioTrack) {
        withContext(Dispatchers.IO) {
            dao.hideTrack(
                HiddenTrackEntity(
                    trackId = track.id,
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    folderName = track.folderName,
                    folderKey = track.folderKey,
                    durationMs = track.durationMs,
                    contentUri = track.contentUri.toString(),
                    albumArtUri = track.albumArtUri.toString(),
                    albumId = track.albumId,
                    hiddenAtMs = System.currentTimeMillis(),
                )
            )
        }
    }

    suspend fun unhideTrack(trackId: Long) {
        withContext(Dispatchers.IO) {
            dao.unhideTrack(trackId)
        }
    }

    suspend fun unhideAllTracks() {
        withContext(Dispatchers.IO) {
            dao.unhideAllTracks()
        }
    }

    private suspend fun refreshSafPermissionsInternal() {
        withContext(Dispatchers.IO) {
            val persisted = persistedReadUriSet()
            val folders = dao.getManagedFoldersOnce()
            val audioPerm = hasAudioPermission()
            for (folder in folders) {
                val valid = if (folder.treeUri != null) {
                    persisted.contains(Uri.parse(folder.treeUri)) ||
                        (folder.sourceType == FolderSourceType.BOTH.name && audioPerm)
                } else {
                    audioPerm
                }
                if (folder.hasValidPermission != valid) {
                    dao.updateFolderPermissionValid(folder.folderKey, valid)
                }
            }
        }
    }

    private suspend fun syncDiscoveredMediaStoreFolders(mediaTracks: List<AudioTrack>, now: Long) {
        val existing = dao.getManagedFoldersOnce().associateBy { it.folderKey }
        val excluded = dao.getExcludedMediaStoreKeysOnce().toHashSet()
        val groupedByKey = mediaTracks.groupBy { it.folderKey }
        val toUpsert = ArrayList<ManagedFolderEntity>()

        for ((folderKey, folderTracks) in groupedByKey) {
            val isExcluded = excluded.any { ex ->
                FolderPathNormalizer.isSameOrDescendant(ex, folderKey)
            }
            if (isExcluded) continue

            val prev = existing[folderKey]
            if (prev == null) {
                // Only auto-register if no managed ancestor already covers this folder
                val coveredByRegisteredAncestor = existing.keys.any { regKey ->
                    FolderPathNormalizer.isSameOrDescendant(regKey, folderKey)
                }
                if (!coveredByRegisteredAncestor) {
                    val sample = folderTracks.first()
                    toUpsert.add(
                        ManagedFolderEntity(
                            folderKey = folderKey,
                            displayName = sample.folderName,
                            locationLabel = FolderPathNormalizer.locationLabelFromKey(folderKey, sample.relativePath),
                            treeUri = null,
                            rootDocumentId = null,
                            sourceType = FolderSourceType.MEDIA_STORE.name,
                            enabled = true,
                            hasValidPermission = true,
                            trackCount = folderTracks.size,
                            addedAtMs = now,
                            lastScannedAtMs = now,
                        )
                    )
                }
            } else {
                // Preserve user's ON/OFF toggle state permanently!
                toUpsert.add(
                    prev.copy(
                        hasValidPermission = true,
                        lastScannedAtMs = now
                    )
                )
            }
        }

        if (toUpsert.isNotEmpty()) {
            dao.upsertManagedFolders(toUpsert)
        }
    }

    private suspend fun recomputeAndStoreFolderCounts(now: Long) {
        val folders = dao.getManagedFoldersOnce().map { it.toDomain() }
        if (folders.isEmpty()) return
        val allTracks = dao.getAllTracksOnce().map { it.toDomain() }
        val counts = FolderVisibilityEngine.computeFolderTrackCounts(allTracks, folders)
        for (folder in folders) {
            val count = counts[folder.folderKey] ?: 0
            dao.updateFolderScanStats(folder.folderKey, count, now)
        }
    }

    private fun persistedReadUriSet(): Set<Uri> {
        return runCatching {
            contentResolver.persistedUriPermissions
                .filter { it.isReadPermission }
                .map { it.uri }
                .toHashSet()
        }.getOrDefault(emptySet())
    }

    private fun queryMediaStoreAudio(): List<AudioTrack> {
        val result = ArrayList<AudioTrack>(256)
        val seenIds = HashSet<Long>(256)
        val seenFingerprints = HashSet<String>(256)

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
                add(MediaStore.Audio.Media.VOLUME_NAME)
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
                val volumeCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.VOLUME_NAME)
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

                    val displayName = (if (displayNameCol >= 0) cursor.getString(displayNameCol) else null)
                        ?.trim()
                        .orEmpty()
                    val rawTitle = cursor.getString(titleCol)?.trim().orEmpty()
                    val title = rawTitle.ifEmpty {
                        displayName.substringBeforeLast('.').trim().ifEmpty { "Untitled Track" }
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

                    val volumeName = if (volumeCol >= 0) cursor.getString(volumeCol) else null
                    val rawRelPath = if (relPathCol >= 0) cursor.getString(relPathCol)?.trimEnd('/') else null
                    val legacyDir = if (dataCol >= 0) cursor.getString(dataCol)?.substringBeforeLast('/', "") else null

                    val folderKey = FolderPathNormalizer.canonicalKeyFromMediaStore(
                        volumeName = volumeName,
                        relativePath = rawRelPath,
                        legacyDataDir = legacyDir
                    )
                    val relPath = (rawRelPath ?: legacyDir?.substringAfter("/0/", "") ?: "Music").ifEmpty { "Music" }
                    val folderName = FolderPathNormalizer.displayNameFromPath(folderKey)

                    val fingerprint = FolderPathNormalizer.buildFileFingerprint(
                        folderKey = folderKey,
                        fileNameOrTitle = displayName.ifEmpty { title },
                        sizeBytes = sizeBytes
                    )
                    if (!seenFingerprints.add(fingerprint)) continue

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
                            folderKey = folderKey,
                            displayName = displayName.ifEmpty { title },
                            fileFingerprint = fingerprint,
                            sourceType = TrackSourceType.MEDIA_STORE,
                            treeUri = null,
                            dateAddedSeconds = dateAdded,
                            dateModifiedSeconds = dateModified,
                            sizeBytes = sizeBytes,
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            return emptyList()
        } catch (_: Exception) {
            return emptyList()
        }

        return result
    }

    /**
     * High-speed recursive SAF folder scanner using batched DocumentsContract child queries
     * (avoids the multi-IPC bottleneck of DocumentFile.listFiles()).
     */
    private fun scanDocumentTreeAudio(
        treeUri: Uri,
        rootFolderKey: String,
        mediaStoreLookup: Map<String, AudioTrack>,
    ): List<AudioTrack> {
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return emptyList()
        val authority = treeUri.authority
        val treeUriString = treeUri.toString()

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )

        val results = ArrayList<AudioTrack>(64)
        val queue = ArrayDeque<String>()
        val visitedDirs = HashSet<String>()
        queue.add(rootDocId)

        while (queue.isNotEmpty()) {
            val parentDocId = queue.removeFirst()
            if (!visitedDirs.add(parentDocId)) continue

            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val currentFolderKey = FolderPathNormalizer.canonicalKeyFromDocumentId(authority, parentDocId)
            val currentRelPath = parentDocId.substringAfter(':', parentDocId).trim('/').ifEmpty {
                FolderPathNormalizer.displayNameFromPath(rootFolderKey)
            }
            val currentFolderName = FolderPathNormalizer.displayNameFromPath(currentFolderKey)

            try {
                contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val modCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    while (cursor.moveToNext()) {
                        val docId = if (idCol >= 0) cursor.getString(idCol) else null
                        if (docId.isNullOrBlank()) continue
                        val displayName = (if (nameCol >= 0) cursor.getString(nameCol) else null).orEmpty()
                        val mimeType = (if (mimeCol >= 0) cursor.getString(mimeCol) else null).orEmpty()

                        if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                            // Skip hidden OS metadata folders like .thumbnails or .Trash
                            if (!displayName.startsWith(".")) {
                                queue.addLast(docId)
                            }
                            continue
                        }

                        if (!isSupportedAudioDocument(displayName, mimeType)) continue
                        val sizeBytes = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
                        if (sizeBytes <= 0L) continue

                        val lastModSeconds = if (modCol >= 0 && !cursor.isNull(modCol)) {
                            (cursor.getLong(modCol) / 1000L).coerceAtLeast(0L)
                        } else 0L

                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        val cleanName = displayName.ifBlank { docId.substringAfterLast('/') }
                        val fingerprint = FolderPathNormalizer.buildFileFingerprint(
                            folderKey = currentFolderKey,
                            fileNameOrTitle = cleanName,
                            sizeBytes = sizeBytes
                        )

                        // Fast path: reuse MediaStore metadata if physical file is already indexed there
                        val mediaMatch = mediaStoreLookup[fingerprint]
                        if (mediaMatch != null) {
                            results.add(
                                mediaMatch.copy(
                                    id = FolderPathNormalizer.deterministicSafTrackId(docUri, fingerprint),
                                    contentUri = docUri,
                                    sourceType = TrackSourceType.DOCUMENT_TREE,
                                    treeUri = treeUriString,
                                    folderKey = currentFolderKey,
                                    relativePath = currentRelPath,
                                    folderName = currentFolderName,
                                    fileFingerprint = fingerprint,
                                )
                            )
                            continue
                        }

                        val meta = extractSafMetadata(docUri, cleanName)
                        val durationMs = meta.durationMs
                        // Filter tiny notification sound effects if duration is confidently < 1s
                        if (durationMs in 1L..999L) continue

                        results.add(
                            AudioTrack(
                                id = FolderPathNormalizer.deterministicSafTrackId(docUri, fingerprint),
                                contentUri = docUri,
                                title = meta.title,
                                artist = meta.artist,
                                album = meta.album,
                                albumId = 0L,
                                albumArtUri = Uri.EMPTY,
                                durationMs = durationMs,
                                mimeType = mimeType.ifBlank { inferAudioMimeType(cleanName) },
                                folderName = currentFolderName,
                                relativePath = currentRelPath,
                                folderKey = currentFolderKey,
                                displayName = cleanName,
                                fileFingerprint = fingerprint,
                                sourceType = TrackSourceType.DOCUMENT_TREE,
                                treeUri = treeUriString,
                                dateAddedSeconds = lastModSeconds,
                                dateModifiedSeconds = lastModSeconds,
                                sizeBytes = sizeBytes,
                            )
                        )
                    }
                }
            } catch (_: SecurityException) {
                // Folder access revoked mid-scan
                break
            } catch (_: Exception) {
                // Skip unreadable subfolder cleanly
            }
        }

        return results
    }

    private data class ExtractedAudioMeta(
        val title: String,
        val artist: String,
        val album: String,
        val durationMs: Long,
    )

    private fun extractSafMetadata(docUri: Uri, fileName: String): ExtractedAudioMeta {
        val fallbackTitle = fileName.substringBeforeLast('.').trim().ifEmpty { "Untitled Track" }
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(appContext, docUri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: fallbackTitle
            val rawArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.trim()
                .orEmpty()
            val artist = if (rawArtist.isEmpty() || rawArtist.equals("<unknown>", ignoreCase = true)) {
                "Unknown Artist"
            } else rawArtist
            val rawAlbum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.trim()
                .orEmpty()
            val album = if (rawAlbum.isEmpty() || rawAlbum.equals("<unknown>", ignoreCase = true)) {
                "Unknown Album"
            } else rawAlbum
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: 0L
            ExtractedAudioMeta(title, artist, album, durationMs)
        } catch (_: Exception) {
            ExtractedAudioMeta(fallbackTitle, "Unknown Artist", "Unknown Album", 0L)
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun isSupportedAudioDocument(displayName: String, mimeType: String): Boolean {
        if (mimeType.startsWith("audio/", ignoreCase = true)) return true
        if (mimeType.equals("application/ogg", ignoreCase = true)) return true
        val ext = displayName.substringAfterLast('.', "").lowercase()
        return ext in SUPPORTED_AUDIO_EXTENSIONS
    }

    private fun inferAudioMimeType(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "mp3" -> "audio/mpeg"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "aac" -> "audio/aac"
            "m4a", "mp4" -> "audio/mp4"
            "ogg", "opus" -> "audio/ogg"
            else -> "audio/*"
        }
    }

    companion object {
        private val SUPPORTED_AUDIO_EXTENSIONS = setOf(
            "mp3", "flac", "wav", "aac", "m4a", "ogg", "opus", "alac", "wma", "amr", "3gp", "mid", "midi"
        )

        fun requiredAudioPermission(): String {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
        }
    }
}
