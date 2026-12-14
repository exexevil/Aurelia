package com.example.data.db

import android.content.Context
import android.net.Uri
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import com.example.model.AudioTrack
import com.example.model.FolderSourceType
import com.example.model.HiddenTrackInfo
import com.example.model.ManagedFolder
import com.example.model.TrackSourceType
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "managed_folders")
data class ManagedFolderEntity(
    @PrimaryKey val folderKey: String,
    val displayName: String,
    val locationLabel: String,
    val treeUri: String?,
    val rootDocumentId: String?,
    val sourceType: String,
    val enabled: Boolean,
    val hasValidPermission: Boolean,
    val trackCount: Int,
    val addedAtMs: Long,
    val lastScannedAtMs: Long,
) {
    fun toDomain(computedTrackCount: Int = trackCount): ManagedFolder = ManagedFolder(
        folderKey = folderKey,
        displayName = displayName,
        locationLabel = locationLabel,
        treeUri = treeUri,
        rootDocumentId = rootDocumentId,
        sourceType = runCatching { FolderSourceType.valueOf(sourceType) }.getOrDefault(FolderSourceType.MEDIA_STORE),
        isEnabled = enabled,
        hasValidPermission = hasValidPermission,
        trackCount = computedTrackCount,
        addedAtMs = addedAtMs,
        lastScannedAtMs = lastScannedAtMs,
    )
}

@Entity(
    tableName = "cached_tracks",
    indices = [
        Index(value = ["folderKey"]),
        Index(value = ["sourceType"]),
        Index(value = ["treeUri"]),
        Index(value = ["fileFingerprint"]),
    ]
)
data class CachedTrackEntity(
    @PrimaryKey val id: Long,
    val contentUri: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val albumArtUri: String,
    val durationMs: Long,
    val mimeType: String,
    val folderName: String,
    val relativePath: String,
    val folderKey: String,
    val displayName: String,
    val fileFingerprint: String,
    val sourceType: String,
    val treeUri: String?,
    val dateAddedSeconds: Long,
    val dateModifiedSeconds: Long,
    val sizeBytes: Long,
) {
    fun toDomain(): AudioTrack = AudioTrack(
        id = id,
        contentUri = Uri.parse(contentUri),
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        albumArtUri = Uri.parse(albumArtUri),
        durationMs = durationMs,
        mimeType = mimeType,
        folderName = folderName,
        relativePath = relativePath,
        folderKey = folderKey,
        displayName = displayName,
        fileFingerprint = fileFingerprint,
        sourceType = runCatching { TrackSourceType.valueOf(sourceType) }.getOrDefault(TrackSourceType.MEDIA_STORE),
        treeUri = treeUri,
        dateAddedSeconds = dateAddedSeconds,
        dateModifiedSeconds = dateModifiedSeconds,
        sizeBytes = sizeBytes,
    )

    companion object {
        fun fromDomain(track: AudioTrack): CachedTrackEntity = CachedTrackEntity(
            id = track.id,
            contentUri = track.contentUri.toString(),
            title = track.title,
            artist = track.artist,
            album = track.album,
            albumId = track.albumId,
            albumArtUri = track.albumArtUri.toString(),
            durationMs = track.durationMs,
            mimeType = track.mimeType,
            folderName = track.folderName,
            relativePath = track.relativePath,
            folderKey = track.folderKey,
            displayName = track.displayName,
            fileFingerprint = track.fileFingerprint,
            sourceType = track.sourceType.name,
            treeUri = track.treeUri,
            dateAddedSeconds = track.dateAddedSeconds,
            dateModifiedSeconds = track.dateModifiedSeconds,
            sizeBytes = track.sizeBytes,
        )
    }
}

@Entity(tableName = "hidden_tracks")
data class HiddenTrackEntity(
    @PrimaryKey val trackId: Long,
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
    fun toDomain(): HiddenTrackInfo = HiddenTrackInfo(
        trackId = trackId,
        title = title,
        artist = artist,
        album = album,
        folderName = folderName,
        folderKey = folderKey,
        durationMs = durationMs,
        contentUri = contentUri,
        albumArtUri = albumArtUri,
        albumId = albumId,
        hiddenAtMs = hiddenAtMs,
    )
}

@Entity(tableName = "excluded_mediastore_folders")
data class ExcludedMediaStoreFolderEntity(
    @PrimaryKey val folderKey: String,
    val removedAtMs: Long,
)

@Dao
interface LibraryDao {

    // ---- Cached Tracks ----

    @Query("SELECT * FROM cached_tracks ORDER BY title COLLATE NOCASE ASC")
    fun observeAllTracks(): Flow<List<CachedTrackEntity>>

    @Query("SELECT * FROM cached_tracks")
    suspend fun getAllTracksOnce(): List<CachedTrackEntity>

    @Query("SELECT COUNT(*) FROM cached_tracks")
    suspend fun getTrackCountOnce(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTracks(tracks: List<CachedTrackEntity>)

    @Query("DELETE FROM cached_tracks WHERE sourceType = :sourceType")
    suspend fun deleteTracksBySource(sourceType: String)

    @Query("DELETE FROM cached_tracks WHERE treeUri = :treeUri")
    suspend fun deleteTracksByTreeUri(treeUri: String)

    @Query("DELETE FROM cached_tracks WHERE sourceType = :sourceType AND folderKey = :folderKey")
    suspend fun deleteMediaStoreTracksInFolder(sourceType: String, folderKey: String)

    @Transaction
    suspend fun replaceMediaStoreTracks(tracks: List<CachedTrackEntity>) {
        deleteTracksBySource(TrackSourceType.MEDIA_STORE.name)
        if (tracks.isNotEmpty()) {
            upsertTracks(tracks)
        }
    }

    @Transaction
    suspend fun replaceTreeTracks(treeUri: String, tracks: List<CachedTrackEntity>) {
        deleteTracksByTreeUri(treeUri)
        if (tracks.isNotEmpty()) {
            upsertTracks(tracks)
        }
    }

    // ---- Managed Folders ----

    @Query("SELECT * FROM managed_folders ORDER BY displayName COLLATE NOCASE ASC")
    fun observeManagedFolders(): Flow<List<ManagedFolderEntity>>

    @Query("SELECT * FROM managed_folders")
    suspend fun getManagedFoldersOnce(): List<ManagedFolderEntity>

    @Query("SELECT * FROM managed_folders WHERE folderKey = :folderKey LIMIT 1")
    suspend fun getManagedFolderByKey(folderKey: String): ManagedFolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertManagedFolder(folder: ManagedFolderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertManagedFolders(folders: List<ManagedFolderEntity>)

    @Query("UPDATE managed_folders SET enabled = :enabled WHERE folderKey = :folderKey")
    suspend fun setFolderEnabled(folderKey: String, enabled: Boolean)

    @Query("UPDATE managed_folders SET enabled = :enabled")
    suspend fun setAllFoldersEnabled(enabled: Boolean)

    @Query("UPDATE managed_folders SET hasValidPermission = :valid WHERE folderKey = :folderKey")
    suspend fun updateFolderPermissionValid(folderKey: String, valid: Boolean)

    @Query("UPDATE managed_folders SET trackCount = :count, lastScannedAtMs = :scannedAtMs WHERE folderKey = :folderKey")
    suspend fun updateFolderScanStats(folderKey: String, count: Int, scannedAtMs: Long)

    @Query("DELETE FROM managed_folders WHERE folderKey = :folderKey")
    suspend fun deleteManagedFolder(folderKey: String)

    // ---- Excluded MediaStore Folders (when explicitly removed from management) ----

    @Query("SELECT * FROM excluded_mediastore_folders")
    fun observeExcludedMediaStoreFolders(): Flow<List<ExcludedMediaStoreFolderEntity>>

    @Query("SELECT folderKey FROM excluded_mediastore_folders")
    suspend fun getExcludedMediaStoreKeysOnce(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addExcludedMediaStoreFolder(entity: ExcludedMediaStoreFolderEntity)

    @Query("DELETE FROM excluded_mediastore_folders WHERE folderKey = :folderKey")
    suspend fun removeExcludedMediaStoreFolder(folderKey: String)

    // ---- Hidden Songs ----

    @Query("SELECT * FROM hidden_tracks ORDER BY hiddenAtMs DESC")
    fun observeHiddenTracks(): Flow<List<HiddenTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun hideTrack(entity: HiddenTrackEntity)

    @Query("DELETE FROM hidden_tracks WHERE trackId = :trackId")
    suspend fun unhideTrack(trackId: Long)

    @Query("DELETE FROM hidden_tracks")
    suspend fun unhideAllTracks()
}

@Database(
    entities = [
        ManagedFolderEntity::class,
        CachedTrackEntity::class,
        HiddenTrackEntity::class,
        ExcludedMediaStoreFolderEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AureliaDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao

    companion object {
        @Volatile
        private var INSTANCE: AureliaDatabase? = null

        fun getInstance(context: Context): AureliaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AureliaDatabase::class.java,
                    "aurelia_music_library.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
